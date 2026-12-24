-- OCR统计优化：ht_db 共享表索引（MySQL 8.4，人工按需执行）。
-- moving-house 与 javaitem 使用同一数据库时只执行一次。
-- 2026-10-15 当前宝塔数据库已执行并验证；其他环境先核对同名索引与列定义，
-- 仅执行缺少的项。图片统计 FORCE INDEX 依赖 idx_ocr_record_stats_filter。
SHOW INDEX FROM ocr_task;
SHOW INDEX FROM ocr_record;
SET SESSION lock_wait_timeout = 5;
SET SESSION innodb_lock_wait_timeout = 5;

ALTER TABLE ocr_task
    ADD INDEX idx_ocr_task_stats_cover (product_type,user_id,ocr_status,ocr_type,update_time,create_time),
    ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE ocr_task
    ADD INDEX idx_ocr_task_recent (update_time,product_type),
    ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE ocr_record
    ADD INDEX idx_ocr_record_stats_filter (product_type,ocr_type,ocr_status,source_image_url(1)),
    ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE ocr_task
    ADD INDEX idx_ocr_task_type_created (product_type,create_time,ocr_status,ocr_type),
    ALGORITHM=INPLACE, LOCK=NONE;
