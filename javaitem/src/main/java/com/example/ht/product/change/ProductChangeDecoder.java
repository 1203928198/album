package com.example.ht.product.change;

import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import java.util.*;

/** Decode committed row changes, independently of the product ES and statistics pipelines. */
public final class ProductChangeDecoder {
    private ProductChangeDecoder() { }
    private static final Set<String> PRODUCT_FIELDS = new HashSet<>(Arrays.asList(
            "status", "deleted", "name", "description", "price", "price1", "price2", "price3", "price4",
            "barcode", "product_code", "category_list", "category_id", "inventory", "weight", "spec_list",
            "spec_detail_list", "image_list", "image_doc_ids", "detail_list", "detail_doc_ids", "main_image",
            "main_image_doc_id", "price_type", "price_users", "price1_type", "price1_users", "price2_type",
            "price2_users", "price3_type", "price3_users", "price4_type", "price4_users"));
    public static List<ProductChangeEvent> decode(Message message, String schema) {
        List<ProductChangeEvent> out = new ArrayList<>();
        List<CanalEntry.Entry> entries = new ArrayList<>(message.getEntries());
        try {
            if (message.isRaw()) for (com.google.protobuf.ByteString raw : message.getRawEntries()) entries.add(CanalEntry.Entry.parseFrom(raw));
            Map<Long,ProductChangeEvent> transaction = null;
            for (CanalEntry.Entry entry : entries) {
                if (entry.getEntryType() == CanalEntry.EntryType.TRANSACTIONBEGIN) {
                    if (transaction != null) out.addAll(transaction.values());
                    transaction = new LinkedHashMap<>(); continue;
                }
                if (entry.getEntryType() == CanalEntry.EntryType.TRANSACTIONEND) {
                    if (transaction != null) out.addAll(transaction.values());
                    transaction = null; continue;
                }
                CanalEntry.Header h = entry.getHeader();
                if (entry.getEntryType() != CanalEntry.EntryType.ROWDATA || !schema.equals(h.getSchemaName())) continue;
                boolean product = "sys_product".equals(h.getTableName());
                if (!product && !"product_spec".equals(h.getTableName())) continue;
                CanalEntry.RowChange change = CanalEntry.RowChange.parseFrom(entry.getStoreValue());
                if (change.getIsDdl()) throw new IllegalStateException("商品事件订阅表发生DDL，核对后恢复位点");
                int rowIndex = 0;
                for (CanalEntry.RowData row : change.getRowDatasList()) {
                    Map<String,String> before = columns(row.getBeforeColumnsList()), after = columns(row.getAfterColumnsList());
                    int index = rowIndex++;
                    if (change.getEventType() == CanalEntry.EventType.UPDATE && !changed(before, after, product)) continue;
                    Map<String,String> identity = after.isEmpty() ? before : after;
                    ProductChangeEvent e = new ProductChangeEvent();
                    String file = h.getLogfileName(); int dot = file.lastIndexOf('.');
                    long sequence = Long.parseLong(file.substring(dot + 1));
                    e.setVersion(String.format(java.util.Locale.ROOT, "%020d:%020d:%010d", sequence, h.getLogfileOffset(), index));
                    e.setEventId(schema + ":" + h.getTableName() + ":" + file + ":" + h.getLogfileOffset() + ":" + index);
                    e.setProductId(requiredLong(identity, product ? "id" : "product_id"));
                    if (product) {
                        e.setShopId(requiredLong(identity, "create_user_id"));
                        e.setSourceList(identity.get("source_list")); e.setName(identity.get("name"));
                        e.setDescription(identity.get("description")); e.setMainImage(identity.get("main_image"));
                        if (identity.get("main_image_doc_id") != null) e.setMainImageDocId(Long.valueOf(identity.get("main_image_doc_id")));
                    }
                    if (!product) e.setAction("UPDATE");
                    else if (change.getEventType() == CanalEntry.EventType.DELETE || "1".equals(after.get("deleted"))) e.setAction("DELETE");
                    else if (!"1".equals(after.get("status"))) e.setAction("UNPUBLISH");
                    else if (change.getEventType() == CanalEntry.EventType.INSERT || !"1".equals(before.get("status"))) e.setAction("CREATE");
                    else e.setAction("UPDATE");
                    if (transaction == null) out.add(e);
                    else {
                        ProductChangeEvent previous = transaction.get(e.getProductId());
                        if (previous != null && "UPDATE".equals(e.getAction())
                                && ("CREATE".equals(previous.getAction()) || "DELETE".equals(previous.getAction()) || "UNPUBLISH".equals(previous.getAction()))) e.setAction(previous.getAction());
                        if (previous != null && e.getShopId() == null) {
                            e.setShopId(previous.getShopId()); e.setSourceList(previous.getSourceList());
                            e.setName(previous.getName()); e.setDescription(previous.getDescription());
                            e.setMainImage(previous.getMainImage()); e.setMainImageDocId(previous.getMainImageDocId());
                        }
                        transaction.put(e.getProductId(), e);
                    }
                }
            }
            // Canal can split large committed transactions into batches. Published identities remain replayable;
            // workers re-read the committed current product instead of applying intermediate row snapshots.
            if (transaction != null) out.addAll(transaction.values());
            // Group boundaries can change on reconnect; a row interpreted as a different business action
            // must not collide with a previously registered item of another type.
            for (ProductChangeEvent event : out) event.setEventId(event.getEventId() + ":" + event.getAction());
            return out;
        } catch (Exception error) { throw new IllegalStateException("商品事件解析失败，保留Canal位点", error); }
    }
    private static boolean changed(Map<String,String> before, Map<String,String> after, boolean product) {
        Set<String> keys = new HashSet<>(before.keySet()); keys.addAll(after.keySet());
        for (String key : keys) {
            if (product ? !PRODUCT_FIELDS.contains(key) : Arrays.asList("id", "product_id", "create_time", "update_time").contains(key)) continue;
            if (!Objects.equals(before.get(key), after.get(key))) return true;
        }
        return false;
    }
    private static Long requiredLong(Map<String,String> values, String key) {
        if (values.get(key) == null) throw new IllegalStateException("binlog_row_image=FULL required; missing " + key);
        return Long.valueOf(values.get(key));
    }
    private static Map<String,String> columns(List<CanalEntry.Column> values) {
        Map<String,String> out = new HashMap<>();
        for (CanalEntry.Column c : values) out.put(c.getName(), c.getIsNull() ? null : c.getValue());
        return out;
    }
}
