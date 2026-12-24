package com.example.ht.ocres;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
@Service
public class OcrSyncFailureStore {
    private final JdbcTemplate db;
    public OcrSyncFailureStore(JdbcTemplate db){this.db=db;}
    public void record(long id,String type){
        db.update("INSERT INTO ocr_es_sync_failure(task_id,product_type,retry_count,failed_at) VALUES(?,?,5,NOW()) ON DUPLICATE KEY UPDATE product_type=VALUES(product_type),retry_count=5,failed_at=NOW()",id,type);
    }
}
