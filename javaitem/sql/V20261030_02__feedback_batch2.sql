-- Apply after V20261030__feedback_batch1.sql, before the matching backend.
-- MySQL 5.7/8.x. Additive tables; no product table rewrite and no ES reindex.
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS sys_search_user_lock (
 user_id BIGINT NOT NULL PRIMARY KEY
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS sys_product_search_code (
 code CHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
 owner_id BIGINT NOT NULL,
 product_id BIGINT NULL,
 state TINYINT NOT NULL DEFAULT 0 COMMENT '0 reserved,1 bound,2 retired',
 reserved_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_search_code_product(product_id),
 KEY idx_search_code_reservation(owner_id,state,reserved_at)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS sys_user_search_history (
 user_id BIGINT NOT NULL,
 keyword VARCHAR(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
 updated_at DATETIME(6) NOT NULL,
 PRIMARY KEY(user_id,keyword),
 KEY idx_history_recent(user_id,updated_at)
) ENGINE=InnoDB;

-- Reads original media and document MIME metadata, including historical products.
-- Requires CREATE ROUTINE/ALTER ROUTINE and EXECUTE on this routine at deployment.
-- image_list is the gallery, so detail-editor/variant images are not double counted.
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
