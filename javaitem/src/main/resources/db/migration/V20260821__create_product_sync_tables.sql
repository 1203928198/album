-- 产品同步管理相关表
-- 1. 产品同步服务配置表（类比 image_search_service_config）
CREATE TABLE IF NOT EXISTS product_sync_service (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    service_name VARCHAR(100) NOT NULL COMMENT '服务名称',
    service_code VARCHAR(50) NOT NULL COMMENT '服务编码',
    base_url VARCHAR(255) NOT NULL COMMENT '服务地址',
    sync_products_path VARCHAR(255) NOT NULL COMMENT '同步接口路径',
    timeout_ms INT NOT NULL DEFAULT 3000 COMMENT '请求超时（毫秒）',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0-否，1-是',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_code (service_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='产品同步服务配置';

-- 2. 产品同步明细表（记录每个产品的同步结果）
CREATE TABLE IF NOT EXISTS product_sync_record (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    service_id BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '同步服务ID，0表示默认',
    product_id BIGINT UNSIGNED NOT NULL COMMENT '产品ID',
    product_name VARCHAR(255) DEFAULT NULL COMMENT '产品名',
    shop_id BIGINT UNSIGNED DEFAULT NULL COMMENT '店铺（卖家用户）ID',
    shop_name VARCHAR(255) DEFAULT NULL COMMENT '店铺（卖家）名',
    sync_type VARCHAR(20) NOT NULL COMMENT '同步类型：create-新增，update-更新，remove-下架',
    sync_status VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT '同步状态：pending-待同步，success-成功，failed-失败',
    sync_time DATETIME DEFAULT NULL COMMENT '同步时间',
    error_type VARCHAR(50) DEFAULT NULL COMMENT '失败类型',
    error_message VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_service_time (service_id, sync_time),
    KEY idx_product_id (product_id),
    KEY idx_sync_status (sync_status),
    KEY idx_sync_type (sync_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='产品同步明细';

-- 3. 产品同步任务（批次）表（记录一次全量/批量同步任务）
CREATE TABLE IF NOT EXISTS product_sync_batch (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    service_id BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '同步服务ID，0表示默认',
    batch_type VARCHAR(20) NOT NULL COMMENT '任务类型：create-新增，update-更新，remove-下架',
    batch_status VARCHAR(20) NOT NULL DEFAULT 'pending' COMMENT '任务状态：pending-等待中，running-运行中，completed-已完成，failed-失败',
    total_count INT NOT NULL DEFAULT 0 COMMENT '总数',
    success_count INT NOT NULL DEFAULT 0 COMMENT '成功数',
    failed_count INT NOT NULL DEFAULT 0 COMMENT '失败数',
    start_time DATETIME DEFAULT NULL COMMENT '开始时间',
    end_time DATETIME DEFAULT NULL COMMENT '结束时间',
    error_message VARCHAR(1000) DEFAULT NULL COMMENT '失败原因',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_service_start (service_id, start_time),
    KEY idx_batch_status (batch_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='产品同步任务（批次）';
