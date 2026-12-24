package com.example.ht.wechat.mini;

import com.example.ht.product.entity.AdminTaskRecord;
import com.example.ht.product.mapper.AdminTaskRecordMapper;
import com.example.ht.push.service.PushNotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MoveMiniNotificationService {
    private final MoveMiniNotificationConfigService configs;
    private final AdminTaskRecordMapper tasks;
    private final PushNotificationService push;

    public void send(String taskId) {
        MoveMiniNotificationConfig config = configs.get();
        if (!config.isEnabled()) return;
        config.validate();
        AdminTaskRecord task = tasks.selectById(taskId);
        if (task == null || !"2".equals(task.getTaskStatus()) || task.getUserId() == null
                || task.getEndTime() == null || task.getProcessedCount() == null || task.getProcessedCount() < 0)
            throw new IllegalArgumentException("搬家任务未成功完成或缺少完成信息");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(config.getDateField(), task.getEndTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        data.put(config.getTextField(), "搬家完成，成功 " + task.getProcessedCount() + " 件");
        data.put("page", "pages/mailbox/mailbox");
        if (!push.sendSubscribeMessage(task.getUserId(), config.getTemplateId(), data))
            throw new IllegalStateException("微信未确认订阅消息发送成功，请检查授权及微信接口日志");
    }
}
