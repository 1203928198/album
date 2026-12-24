package com.example.ht.ocres;

import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import java.util.*;

/** OCR-only binlog decoding; no interception of the product Canal handler. */
public final class OcrTaskCanalDecoder {
    private OcrTaskCanalDecoder() {}
    public static List<OcrTaskPublisher.Event> decode(Message message, String schema) {
        List<OcrTaskPublisher.Event> events = new ArrayList<>();
        List<CanalEntry.Entry> entries = new ArrayList<>(message.getEntries());
        if (message.isRaw()) {
            try { for (com.google.protobuf.ByteString raw : message.getRawEntries()) entries.add(CanalEntry.Entry.parseFrom(raw)); }
            catch (Exception error) { throw new IllegalStateException("OCR Canal entry解析失败", error); }
        }
            for(CanalEntry.Entry entry:entries) {
                if(entry.getEntryType()!=CanalEntry.EntryType.ROWDATA||!schema.equals(entry.getHeader().getSchemaName())||!"ocr_task".equals(entry.getHeader().getTableName())){continue;}
                try {
                    CanalEntry.RowChange change=CanalEntry.RowChange.parseFrom(entry.getStoreValue());
                    if(change.getIsDdl())throw new IllegalStateException("OCR任务表发生DDL，需核对索引映射后恢复采集");
                    for(CanalEntry.RowData row:change.getRowDatasList()) {
                        Map<String,String> before=columns(row.getBeforeColumnsList()),after=columns(row.getAfterColumnsList());
                        String id=after.getOrDefault("id",before.get("id")),type=after.getOrDefault("product_type",before.get("product_type"));
                        if(!OcrTaskQueues.TYPES.contains(type)&&OcrTaskQueues.TYPES.contains(before.get("product_type")))type=before.get("product_type");
                        if(type==null&&!before.containsKey("product_type")&&!after.containsKey("product_type"))throw new IllegalStateException("OCR binlog缺少product_type，需使用FULL行镜像");
                        if(!OcrTaskQueues.TYPES.contains(type))continue;
                        events.add(new OcrTaskPublisher.Event(Long.parseLong(id),type));
                    }
                }catch(Exception e){throw new IllegalStateException("OCR Canal事件解析失败，禁止确认该批次",e);}
            }
        return events;
    }
    private static Map<String,String> columns(List<CanalEntry.Column> columns){Map<String,String> out=new HashMap<>();for(CanalEntry.Column c:columns)out.put(c.getName(),c.getIsNull()?null:c.getValue());return out;}
}
