package com.example.ht.product.change;

import com.example.ht.product.entity.ShopSyncLog;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Confirmation results are written to their real item, never projected through historical logs. */
@Service
@RequiredArgsConstructor
public class ShopSyncConfirmationResult {
    private final JdbcTemplate db;
    public boolean locked(Long logId, java.util.function.Supplier<Boolean> action) {
        return db.execute((org.springframework.jdbc.core.ConnectionCallback<Boolean>) connection -> {
            String key = "auto-sync-confirm:" + logId;
            try (java.sql.PreparedStatement statement = connection.prepareStatement("SELECT GET_LOCK(?,10)")) {
                statement.setString(1,key);
                try (java.sql.ResultSet result = statement.executeQuery()) {
                    if (!result.next() || result.getInt(1) != 1) throw new IllegalStateException("同步确认正在处理，请重试");
                }
            }
            try { return action.get(); }
            finally {
                try (java.sql.PreparedStatement release = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
                    release.setString(1,key); release.executeQuery().close();
                }
            }
        });
    }

    /**
     * 该同步日志是否挂有 shop_sync_item 明细。
     *
     * <p>用来区分两条来源完全不同的同步链路：</p>
     * <ul>
     *   <li><b>确认同步</b>（新模型）：外部同步服务先落 shop_sync_item（status=4 待确认），
     *       用户确认后由 {@code confirmSyncOperation} 执行，结束后需要 {@link #complete} 回写明细；</li>
     *   <li><b>源店铺上新事件 / 批量检查</b>（本进程内的自动转存）：只建 shop_sync_log，
     *       从来没有 item，调用 {@link #complete} 的 UPDATE 会影响 0 行并抛异常，
     *       把已经创建成功的商品一起回滚掉。</li>
     * </ul>
     *
     * @param logId shop_sync_log.id；为空直接返回 false
     * @return 存在对应明细返回 true
     */
    public boolean hasItem(Long logId) {
        if (logId == null) {
            return false;
        }
        Integer count = db.queryForObject(
                "SELECT COUNT(*) FROM shop_sync_item WHERE sync_log_id=?", Integer.class, logId);
        return count != null && count > 0;
    }

    public void complete(ShopSyncLog result) {
        if (db.update("UPDATE shop_sync_item SET status=?,complete_time=?,error_msg=?,target_product_id=? WHERE sync_log_id=? AND status=4",
                result.getStatus(),result.getCompleteTime(),result.getErrorMsg(),result.getNewProductId(),result.getId()) != 1)
            throw new IllegalStateException("同步确认对应商品明细未保存");
        if (Integer.valueOf(2).equals(result.getStatus())) {
            if (db.update("UPDATE shop_sync_rule SET last_sync_time=CASE WHEN last_sync_time IS NULL OR last_sync_time<? THEN ? ELSE last_sync_time END WHERE id=?",
                    result.getCompleteTime(),result.getCompleteTime(),result.getRuleId()) != 1) throw new IllegalStateException("同步确认规则时间未保存");
        }
    }
}
