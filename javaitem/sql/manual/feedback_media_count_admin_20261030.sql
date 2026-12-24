-- 2026-10-30：仅补建第二批迁移的媒体统计函数，供数据库管理员手动执行。
-- 目标测试实例：210.16.181.197:3306，数据库：ht_db。
-- 执行前核对连接目标；本文件不代表允许在其他实例执行。
-- 第一批及第二批表结构已在该测试库完成，本文件不重复建表、加字段或建索引。
-- 本文件会删除并重建同名函数，保留第二批迁移的原始函数定义。
-- 需管理员具备当前二进制日志策略下的函数创建权限；库级 ALL PRIVILEGES 可能不足。
-- 请使用支持 DELIMITER 的 MySQL 客户端整体执行，并检查完整输出。
-- 示例：SOURCE /实际后端仓库路径/sql/manual/feedback_media_count_admin_20261030.sql;

USE `ht_db`;
DROP FUNCTION IF EXISTS feedback_media_count;
DELIMITER $$
CREATE FUNCTION feedback_media_count(media LONGTEXT,doc_ids LONGTEXT,want_video INT)
RETURNS INT READS SQL DATA SQL SECURITY INVOKER
BEGIN
 DECLARE items LONGTEXT;
 DECLARE docs LONGTEXT;
 DECLARE item LONGTEXT;
 DECLARE url TEXT;
 DECLARE kind VARCHAR(255);
 DECLARE docid VARCHAR(40);
 DECLARE i INT DEFAULT 0;
 DECLARE n INT DEFAULT 0;
 DECLARE amount INT DEFAULT 0;
 DECLARE video INT DEFAULT 0;
 SET items=IF(JSON_VALID(media),media,IF(media IS NULL OR TRIM(media)='', '[]',JSON_ARRAY(media)));
 IF JSON_TYPE(items)<>'ARRAY' THEN SET items=JSON_ARRAY(JSON_EXTRACT(items,'$')); END IF;
 SET docs=IF(JSON_VALID(doc_ids),doc_ids,'[]');
 IF JSON_TYPE(docs)<>'ARRAY' THEN SET docs='[]'; END IF;
 SET n=GREATEST(COALESCE(JSON_LENGTH(items),0),COALESCE(JSON_LENGTH(docs),0));
 WHILE i<n DO
  SET item=JSON_EXTRACT(items,CONCAT('$[',i,']'));
  SET url=''; SET kind='';
  IF JSON_TYPE(item)='STRING' THEN SET url=JSON_UNQUOTE(item);
  ELSEIF JSON_TYPE(item)='OBJECT' THEN
   SET url=COALESCE(JSON_UNQUOTE(JSON_EXTRACT(item,'$.fileUrl')),JSON_UNQUOTE(JSON_EXTRACT(item,'$.url')),JSON_UNQUOTE(JSON_EXTRACT(item,'$.path')),JSON_UNQUOTE(JSON_EXTRACT(item,'$.filePath')),'');
   SET kind=LOWER(COALESCE(JSON_UNQUOTE(JSON_EXTRACT(item,'$.fileType')),JSON_UNQUOTE(JSON_EXTRACT(item,'$.type')),JSON_UNQUOTE(JSON_EXTRACT(item,'$.mimeType')),''));
  END IF;
  SET docid=JSON_UNQUOTE(JSON_EXTRACT(docs,CONCAT('$[',i,']')));
  IF docid REGEXP '^[0-9]+$' THEN
   SELECT COALESCE(MAX(mime_type),kind) INTO kind FROM sys_doc WHERE id=CAST(docid AS UNSIGNED);
  END IF;
  IF (url IS NOT NULL AND TRIM(url)<>'' AND url<>'null') OR kind LIKE 'image/%' OR kind LIKE 'video/%' THEN
   SET video=IF(kind='video' OR kind LIKE 'video/%' OR LOWER(url) REGEXP '[.](mp4|mov|m4v|avi|mkv|3gp|webm)([?#]|$)',1,0);
   IF video=want_video THEN SET amount=amount+1; END IF;
  END IF;
  SET i=i+1;
 END WHILE;
 RETURN amount;
END$$
DELIMITER ;

-- 验收：应连接目标实例，函数为 FUNCTION / INVOKER，图片和视频数量均为 1。
SELECT DATABASE() AS current_database, @@hostname AS server_name, @@port AS server_port;
SELECT ROUTINE_NAME, ROUTINE_TYPE, SECURITY_TYPE
FROM information_schema.ROUTINES
WHERE ROUTINE_SCHEMA=DATABASE() AND ROUTINE_NAME='feedback_media_count';
SELECT feedback_media_count('["a.jpg","b.mp4"]', '[]', 0) AS image_count,
       feedback_media_count('["a.jpg","b.mp4"]', '[]', 1) AS video_count;
