package com.example.ht.syncstats;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import java.util.*;
public final class AutoSyncCanalDecoder {
 private AutoSyncCanalDecoder() {}
 public static Map<String,Set<Long>> decode(Message message,String schema) {
  Map<String,Set<Long>> result=new LinkedHashMap<>();List<CanalEntry.Entry> entries=new ArrayList<>(message.getEntries());
  try {
   if(message.isRaw())for(com.google.protobuf.ByteString raw:message.getRawEntries())entries.add(CanalEntry.Entry.parseFrom(raw));
   for(CanalEntry.Entry entry:entries) {
    String table=entry.getHeader().getTableName();
    if(entry.getEntryType()!=CanalEntry.EntryType.ROWDATA||!schema.equals(entry.getHeader().getSchemaName())||!AutoSyncEsClient.TABLES.containsKey(table))continue;
    CanalEntry.RowChange change=CanalEntry.RowChange.parseFrom(entry.getStoreValue());
    for(CanalEntry.RowData row:change.getRowDatasList()) {
     Map<String,String> before=columns(row.getBeforeColumnsList()),after=columns(row.getAfterColumnsList());
     String id=after.containsKey("id")?after.get("id"):before.get("id");
     if(id==null)throw new IllegalStateException("自动转存binlog缺少主键");
     result.computeIfAbsent(table,key->new LinkedHashSet<>()).add(Long.parseLong(id));
    }
   }return result;
  }catch(Exception e){throw new IllegalStateException("自动转存Canal解析失败，保留位点",e);}
 }
    private static Map<String,String> columns(List<CanalEntry.Column> columns){Map<String,String> out=new HashMap<>();for(CanalEntry.Column c:columns)out.put(c.getName(),c.getIsNull()?null:c.getValue());return out;}
}
