#!/usr/bin/env bash
set -euo pipefail

# 监控告警系统配置脚本
# 配置Prometheus + Grafana + AlertManager监控告警

source /root/00-vars.sh

echo "=========================================="
echo "监控告警系统配置"
echo "=========================================="

# 1. 安装Docker（如果未安装）
echo "[STEP 1] 检查并安装Docker"

if ! command -v docker >/dev/null 2>&1; then
    echo "安装Docker..."
    if command -v yum >/dev/null 2>&1; then
        yum install -y yum-utils
        yum-config-manager --add-repo https://download.docker.com/linux/centos/docker-ce.repo
        yum install -y docker-ce docker-ce-cli containerd.io
    elif command -v apt >/dev/null 2>&1; then
        apt update
        apt install -y apt-transport-https ca-certificates curl gnupg lsb-release
        curl -fsSL https://download.docker.com/linux/ubuntu/gpg | gpg --dearmor -o /usr/share/keyrings/docker-archive-keyring.gpg
        echo "deb [arch=amd64 signed-by=/usr/share/keyrings/docker-archive-keyring.gpg] https://download.docker.com/linux/ubuntu $(lsb_release -cs) stable" | tee /etc/apt/sources.list.d/docker.list > /dev/null
        apt update
        apt install -y docker-ce docker-ce-cli containerd.io
    fi
    
    systemctl enable docker
    systemctl start docker
else
    echo "Docker已安装"
fi

# 安装docker-compose
if ! command -v docker-compose >/dev/null 2>&1; then
    echo "安装Docker Compose..."
    curl -L "https://github.com/docker/compose/releases/download/1.29.2/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
    chmod +x /usr/local/bin/docker-compose
fi

# 2. 创建监控目录结构
echo "[STEP 2] 创建监控目录结构"

MONITOR_DIR="/opt/monitoring"
mkdir -p $MONITOR_DIR/{prometheus,grafana,alertmanager}
mkdir -p $MONITOR_DIR/prometheus/{data,config}
mkdir -p $MONITOR_DIR/grafana/{data,dashboards,provisioning/{datasources,dashboards}}
mkdir -p $MONITOR_DIR/alertmanager/{data,config}

# 3. 配置Prometheus
echo "[STEP 3] 配置Prometheus"

cat > $MONITOR_DIR/prometheus/config/prometheus.yml << 'EOF'
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  - "alert_rules.yml"

alerting:
  alertmanagers:
    - static_configs:
        - targets:
          - alertmanager:9093

scrape_configs:
  - job_name: 'prometheus'
    static_configs:
      - targets: ['localhost:9090']

  - job_name: 'ht-backend'
    static_configs:
      - targets: ['host.docker.internal:9999']
    metrics_path: '/api/actuator/prometheus'
    scrape_interval: 10s

  - job_name: 'node-exporter'
    static_configs:
      - targets: ['node-exporter:9100']

  - job_name: 'redis-exporter'
    static_configs:
      - targets: ['redis-exporter:9121']

  - job_name: 'mysql-exporter'
    static_configs:
      - targets: ['mysql-exporter:9104']
EOF

# Prometheus告警规则
cat > $MONITOR_DIR/prometheus/config/alert_rules.yml << 'EOF'
groups:
  - name: ht-backend-alerts
    rules:
      - alert: HighResponseTime
        expr: http_server_requests_seconds{quantile="0.95"} > 1
        for: 2m
        labels:
          severity: warning
        annotations:
          summary: "API响应时间过高"
          description: "95%的请求响应时间超过1秒，当前值: {{ $value }}秒"

      - alert: HighErrorRate
        expr: rate(http_server_requests_total{status=~"5.."}[5m]) > 0.05
        for: 1m
        labels:
          severity: critical
        annotations:
          summary: "API错误率过高"
          description: "5xx错误率超过5%，当前值: {{ $value }}"

      - alert: HighMemoryUsage
        expr: (jvm_memory_used_bytes / jvm_memory_max_bytes) > 0.8
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "JVM内存使用率过高"
          description: "JVM内存使用率超过80%，当前值: {{ $value }}"

      - alert: ServiceDown
        expr: up{job="ht-backend"} == 0
        for: 1m
        labels:
          severity: critical
        annotations:
          summary: "HT后端服务宕机"
          description: "HT后端服务无法访问"

  - name: system-alerts
    rules:
      - alert: HighCPUUsage
        expr: 100 - (avg by(instance) (irate(node_cpu_seconds_total{mode="idle"}[5m])) * 100) > 80
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "CPU使用率过高"
          description: "CPU使用率超过80%，当前值: {{ $value }}%"

      - alert: HighMemoryUsage
        expr: (node_memory_MemTotal_bytes - node_memory_MemAvailable_bytes) / node_memory_MemTotal_bytes > 0.8
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "系统内存使用率过高"
          description: "系统内存使用率超过80%，当前值: {{ $value }}"

      - alert: HighDiskUsage
        expr: (node_filesystem_size_bytes - node_filesystem_avail_bytes) / node_filesystem_size_bytes > 0.8
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "磁盘使用率过高"
          description: "磁盘使用率超过80%，当前值: {{ $value }}"

  - name: redis-alerts
    rules:
      - alert: RedisDown
        expr: redis_up == 0
        for: 1m
        labels:
          severity: critical
        annotations:
          summary: "Redis服务宕机"
          description: "Redis服务无法访问"

      - alert: RedisHighMemoryUsage
        expr: redis_memory_used_bytes / redis_memory_max_bytes > 0.8
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "Redis内存使用率过高"
          description: "Redis内存使用率超过80%"
EOF

# 4. 配置AlertManager
echo "[STEP 4] 配置AlertManager"

cat > $MONITOR_DIR/alertmanager/config/alertmanager.yml << 'EOF'
global:
  smtp_smarthost: 'localhost:587'
  smtp_from: 'alertmanager@ht.com'

route:
  group_by: ['alertname']
  group_wait: 10s
  group_interval: 10s
  repeat_interval: 1h
  receiver: 'web.hook'

receivers:
  - name: 'web.hook'
    webhook_configs:
      - url: 'http://host.docker.internal:8080/webhook/alert'
        send_resolved: true

  - name: 'email'
    email_configs:
      - to: 'admin@ht.com'
        subject: 'HT商城告警: {{ .GroupLabels.alertname }}'
        body: |
          {{ range .Alerts }}
          告警: {{ .Annotations.summary }}
          描述: {{ .Annotations.description }}
          时间: {{ .StartsAt }}
          {{ end }}

inhibit_rules:
  - source_match:
      severity: 'critical'
    target_match:
      severity: 'warning'
    equal: ['alertname', 'dev', 'instance']
EOF

# 5. 配置Grafana数据源
echo "[STEP 5] 配置Grafana"

cat > $MONITOR_DIR/grafana/provisioning/datasources/prometheus.yml << 'EOF'
apiVersion: 1

datasources:
  - name: Prometheus
    type: prometheus
    access: proxy
    url: http://prometheus:9090
    isDefault: true
    editable: true
EOF

# Grafana仪表板配置
cat > $MONITOR_DIR/grafana/provisioning/dashboards/dashboard.yml << 'EOF'
apiVersion: 1

providers:
  - name: 'default'
    orgId: 1
    folder: ''
    type: file
    disableDeletion: false
    updateIntervalSeconds: 10
    allowUiUpdates: true
    options:
      path: /var/lib/grafana/dashboards
EOF

# 6. 创建Docker Compose配置
echo "[STEP 6] 创建Docker Compose配置"

cat > $MONITOR_DIR/docker-compose.yml << 'EOF'
version: '3.8'

services:
  prometheus:
    image: prom/prometheus:latest
    container_name: prometheus
    ports:
      - "9090:9090"
    volumes:
      - ./prometheus/config:/etc/prometheus
      - ./prometheus/data:/prometheus
    command:
      - '--config.file=/etc/prometheus/prometheus.yml'
      - '--storage.tsdb.path=/prometheus'
      - '--web.console.libraries=/etc/prometheus/console_libraries'
      - '--web.console.templates=/etc/prometheus/consoles'
      - '--storage.tsdb.retention.time=200h'
      - '--web.enable-lifecycle'
    restart: unless-stopped
    extra_hosts:
      - "host.docker.internal:host-gateway"

  grafana:
    image: grafana/grafana:latest
    container_name: grafana
    ports:
      - "3000:3000"
    volumes:
      - ./grafana/data:/var/lib/grafana
      - ./grafana/provisioning:/etc/grafana/provisioning
      - ./grafana/dashboards:/var/lib/grafana/dashboards
    environment:
      - GF_SECURITY_ADMIN_PASSWORD=admin123
      - GF_USERS_ALLOW_SIGN_UP=false
    restart: unless-stopped

  alertmanager:
    image: prom/alertmanager:latest
    container_name: alertmanager
    ports:
      - "9093:9093"
    volumes:
      - ./alertmanager/config:/etc/alertmanager
      - ./alertmanager/data:/alertmanager
    command:
      - '--config.file=/etc/alertmanager/alertmanager.yml'
      - '--storage.path=/alertmanager'
      - '--web.external-url=http://localhost:9093'
    restart: unless-stopped
    extra_hosts:
      - "host.docker.internal:host-gateway"

  node-exporter:
    image: prom/node-exporter:latest
    container_name: node-exporter
    ports:
      - "9100:9100"
    volumes:
      - /proc:/host/proc:ro
      - /sys:/host/sys:ro
      - /:/rootfs:ro
    command:
      - '--path.procfs=/host/proc'
      - '--path.rootfs=/rootfs'
      - '--path.sysfs=/host/sys'
      - '--collector.filesystem.mount-points-exclude=^/(sys|proc|dev|host|etc)($$|/)'
    restart: unless-stopped

  redis-exporter:
    image: oliver006/redis_exporter:latest
    container_name: redis-exporter
    ports:
      - "9121:9121"
    environment:
      - REDIS_ADDR=host.docker.internal:6379
    restart: unless-stopped
    extra_hosts:
      - "host.docker.internal:host-gateway"

  mysql-exporter:
    image: prom/mysqld-exporter:latest
    container_name: mysql-exporter
    ports:
      - "9104:9104"
    environment:
      - DATA_SOURCE_NAME=wwyxc:RjihZTfkx5sDxjdp@(host.docker.internal:3306)/ht_db
    restart: unless-stopped
    extra_hosts:
      - "host.docker.internal:host-gateway"
EOF

# 7. 设置权限
echo "[STEP 7] 设置权限"

chown -R 472:472 $MONITOR_DIR/grafana/data
chown -R 65534:65534 $MONITOR_DIR/prometheus/data
chown -R 65534:65534 $MONITOR_DIR/alertmanager/data

# 8. 创建管理脚本
echo "[STEP 8] 创建管理脚本"

cat > /root/monitoring-control.sh << 'EOF'
#!/bin/bash

MONITOR_DIR="/opt/monitoring"

case "$1" in
    start)
        echo "启动监控服务..."
        cd $MONITOR_DIR
        docker-compose up -d
        echo "监控服务已启动"
        echo "Prometheus: http://localhost:9090"
        echo "Grafana: http://localhost:3000 (admin/admin123)"
        echo "AlertManager: http://localhost:9093"
        ;;
    stop)
        echo "停止监控服务..."
        cd $MONITOR_DIR
        docker-compose down
        echo "监控服务已停止"
        ;;
    restart)
        echo "重启监控服务..."
        cd $MONITOR_DIR
        docker-compose restart
        echo "监控服务已重启"
        ;;
    status)
        echo "监控服务状态:"
        cd $MONITOR_DIR
        docker-compose ps
        ;;
    logs)
        echo "查看监控服务日志:"
        cd $MONITOR_DIR
        docker-compose logs -f
        ;;
    update)
        echo "更新监控服务..."
        cd $MONITOR_DIR
        docker-compose pull
        docker-compose up -d
        echo "监控服务已更新"
        ;;
    *)
        echo "用法: $0 {start|stop|restart|status|logs|update}"
        exit 1
        ;;
esac
EOF

chmod +x /root/monitoring-control.sh

# 9. 启动监控服务
echo "[STEP 9] 启动监控服务"

cd $MONITOR_DIR
docker-compose up -d

# 等待服务启动
echo "等待服务启动..."
sleep 30

# 检查服务状态
echo "检查服务状态:"
docker-compose ps

# 10. 创建简单的健康检查脚本
echo "[STEP 10] 创建健康检查脚本"

cat > /root/monitoring-health-check.sh << 'EOF'
#!/bin/bash

echo "========== 监控系统健康检查 =========="

# 检查Docker服务
if systemctl is-active --quiet docker; then
    echo "✓ Docker服务运行正常"
else
    echo "✗ Docker服务异常"
fi

# 检查监控容器
echo -e "\n监控容器状态:"
cd /opt/monitoring
docker-compose ps

# 检查Prometheus
echo -e "\nPrometheus健康检查:"
if curl -s http://localhost:9090/-/healthy >/dev/null 2>&1; then
    echo "✓ Prometheus运行正常"
else
    echo "✗ Prometheus异常"
fi

# 检查Grafana
echo -e "\nGrafana健康检查:"
if curl -s http://localhost:3000/api/health >/dev/null 2>&1; then
    echo "✓ Grafana运行正常"
else
    echo "✗ Grafana异常"
fi

# 检查AlertManager
echo -e "\nAlertManager健康检查:"
if curl -s http://localhost:9093/-/healthy >/dev/null 2>&1; then
    echo "✓ AlertManager运行正常"
else
    echo "✗ AlertManager异常"
fi

# 检查Node Exporter
echo -e "\nNode Exporter健康检查:"
if curl -s http://localhost:9100/metrics >/dev/null 2>&1; then
    echo "✓ Node Exporter运行正常"
else
    echo "✗ Node Exporter异常"
fi

echo -e "\n访问地址:"
echo "Prometheus: http://$(hostname -I | awk '{print $1}'):9090"
echo "Grafana: http://$(hostname -I | awk '{print $1}'):3000"
echo "AlertManager: http://$(hostname -I | awk '{print $1}'):9093"
EOF

chmod +x /root/monitoring-health-check.sh

# 11. 显示配置完成信息
echo ""
echo "=========================================="
echo "监控告警系统配置完成"
echo "=========================================="
echo "监控目录: $MONITOR_DIR"
echo ""
echo "服务访问地址:"
echo "  Prometheus: http://$(hostname -I | awk '{print $1}'):9090"
echo "  Grafana: http://$(hostname -I | awk '{print $1}'):3000 (admin/admin123)"
echo "  AlertManager: http://$(hostname -I | awk '{print $1}'):9093"
echo ""
echo "管理命令:"
echo "  启动: ./monitoring-control.sh start"
echo "  停止: ./monitoring-control.sh stop"
echo "  重启: ./monitoring-control.sh restart"
echo "  状态: ./monitoring-control.sh status"
echo "  日志: ./monitoring-control.sh logs"
echo "  健康检查: ./monitoring-health-check.sh"
echo ""
echo "下一步:"
echo "1. 在Spring Boot应用中添加Actuator和Micrometer依赖"
echo "2. 配置应用的metrics端点"
echo "3. 在Grafana中导入仪表板"
echo "4. 配置告警通知渠道"

# 运行健康检查
echo ""
echo "运行初始健康检查..."
./monitoring-health-check.sh

echo ""
echo "监控告警系统配置完成！"
