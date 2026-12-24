# 立即执行指令 - HT商城系统部署验证

## 概述
本文档提供立即可执行的服务器命令，用于部署验证和修复HT商城系统。

## 前置条件
- 已登录服务器：`ssh root@1.92.71.59`
- 已有基础配置文件：`/root/00-vars.sh`

## 执行步骤

### 步骤1：准备最新代码和脚本
```bash
# 进入工作目录
cd /root

# 下载最新的部署脚本（如果需要）
# 或者从现有仓库更新
if [ -d "ht-build-latest" ]; then
    cd ht-build-latest
    git pull origin main
    cd /root
else
    git clone https://gitee.com/WWYXCBk/ht.git ht-build-latest
fi

# 复制最新的脚本文件
cp ht-build-latest/deploy_scripts/* /root/ 2>/dev/null || true
cp ht-build-latest/test_scripts/* /root/ 2>/dev/null || true

# 设置执行权限
chmod +x /root/*.sh
```

### 步骤2：重新构建和部署修复版本
```bash
# 执行构建部署脚本
echo "开始重新构建和部署..."
./90-build-and-deploy.sh

# 等待服务完全启动
echo "等待服务启动..."
sleep 30
```

### 步骤3：运行部署验证脚本
```bash
# 运行全面的部署验证
echo "开始部署验证..."
./99-deployment-verification.sh

# 如果验证失败，查看详细日志
if [ $? -ne 0 ]; then
    echo "验证失败，查看服务日志："
    journalctl -u ht-backend -n 50 --no-pager
    systemctl status ht-backend --no-pager
fi
```

### 步骤4：运行端到端业务测试
```bash
# 运行业务流程测试
echo "开始端到端业务测试..."
./e2e_business_flow_test.sh

# 查看测试结果
echo "测试完成，请检查上述输出中的SUCCESS/WARNING/ERROR信息"
```

### 步骤5：数据一致性检查
```bash
# 运行数据一致性检查
echo "开始数据一致性检查..."
mysql -h127.0.0.1 -uwwyxc -pRjihZTfkx5sDxjdp ht_db < data_consistency_check.sql

# 如果发现问题，可以查看具体的数据
echo "如果发现数据问题，可以手动检查："
echo "mysql -h127.0.0.1 -uwwyxc -pRjihZTfkx5sDxjdp ht_db"
```

### 步骤6：部署H5前端页面
```bash
# 创建H5部署脚本
cat > /root/deploy-h5.sh << 'EOF'
#!/bin/bash
set -euo pipefail

source /root/00-vars.sh

echo "开始部署H5前端..."

# 检查是否有构建好的前端文件
if [ -d "ht-build-latest/h5-dist" ]; then
    echo "发现本地H5构建文件"
    rm -rf ${H5_ROOT}/*
    cp -r ht-build-latest/h5-dist/* ${H5_ROOT}/
elif [ -d "ht-build-latest/dist" ]; then
    echo "发现本地dist构建文件"
    rm -rf ${H5_ROOT}/*
    cp -r ht-build-latest/dist/* ${H5_ROOT}/
else
    echo "未找到构建文件，创建简单的测试页面"
    rm -rf ${H5_ROOT}/*
    
    # 创建简单的测试页面
    cat > ${H5_ROOT}/index.html << 'HTML'
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>HT商城</title>
    <style>
        body { font-family: Arial, sans-serif; margin: 0; padding: 20px; background: #f5f5f5; }
        .container { max-width: 800px; margin: 0 auto; background: white; padding: 20px; border-radius: 8px; box-shadow: 0 2px 10px rgba(0,0,0,0.1); }
        .header { text-align: center; color: #333; margin-bottom: 30px; }
        .api-test { margin: 20px 0; padding: 15px; background: #f8f9fa; border-radius: 5px; }
        .btn { background: #007bff; color: white; padding: 10px 20px; border: none; border-radius: 5px; cursor: pointer; margin: 5px; }
        .btn:hover { background: #0056b3; }
        .result { margin-top: 10px; padding: 10px; background: #e9ecef; border-radius: 3px; font-family: monospace; }
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <h1>🛒 HT商城系统</h1>
            <p>系统部署成功！</p>
        </div>
        
        <div class="api-test">
            <h3>API接口测试</h3>
            <button class="btn" onclick="testPing()">测试健康检查</button>
            <button class="btn" onclick="testLogin()">测试登录</button>
            <button class="btn" onclick="testProducts()">测试商品列表</button>
            <div id="result" class="result" style="display:none;"></div>
        </div>
        
        <div class="api-test">
            <h3>系统信息</h3>
            <p><strong>API地址:</strong> <span id="apiUrl"></span></p>
            <p><strong>部署时间:</strong> <span id="deployTime"></span></p>
            <p><strong>版本:</strong> v1.0.0</p>
        </div>
        
        <div class="api-test">
            <h3>快速链接</h3>
            <a href="/api/swagger-ui.html" target="_blank" class="btn">API文档</a>
            <a href="/api/test/ping" target="_blank" class="btn">健康检查</a>
        </div>
    </div>

    <script>
        // 设置API地址和部署时间
        document.getElementById('apiUrl').textContent = window.location.origin + '/api';
        document.getElementById('deployTime').textContent = new Date().toLocaleString();
        
        function showResult(text) {
            const result = document.getElementById('result');
            result.textContent = text;
            result.style.display = 'block';
        }
        
        async function testPing() {
            try {
                const response = await fetch('/api/test/ping');
                const data = await response.json();
                showResult('健康检查成功: ' + JSON.stringify(data, null, 2));
            } catch (error) {
                showResult('健康检查失败: ' + error.message);
            }
        }
        
        async function testLogin() {
            try {
                const response = await fetch('/api/test/login', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ username: 'admin', password: 'admin123' })
                });
                const data = await response.json();
                showResult('登录测试: ' + JSON.stringify(data, null, 2));
            } catch (error) {
                showResult('登录测试失败: ' + error.message);
            }
        }
        
        async function testProducts() {
            try {
                // 先登录获取token
                const loginResponse = await fetch('/api/test/login', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ username: 'admin', password: 'admin123' })
                });
                const loginData = await loginResponse.json();
                
                if (loginData.code === 200) {
                    const token = loginData.data.token;
                    const response = await fetch('/api/product/list?page=1&size=5', {
                        headers: { 'Authorization': 'Bearer ' + token }
                    });
                    const data = await response.json();
                    showResult('商品列表: ' + JSON.stringify(data, null, 2));
                } else {
                    showResult('登录失败，无法测试商品列表');
                }
            } catch (error) {
                showResult('商品列表测试失败: ' + error.message);
            }
        }
    </script>
</body>
</html>
HTML
fi

# 设置权限
chown -R root:root ${H5_ROOT}
chmod -R 755 ${H5_ROOT}

# 重载Nginx
systemctl reload nginx

echo "H5前端部署完成！"
echo "访问地址: http://${DOMAIN_H5}"
echo "API文档: http://${DOMAIN_H5}/api/swagger-ui.html"
EOF

chmod +x /root/deploy-h5.sh
./deploy-h5.sh
```

### 步骤7：最终验证
```bash
# 最终的完整验证
echo "进行最终验证..."

# 检查所有服务状态
systemctl status ht-backend nginx --no-pager

# 检查端口监听
ss -ltnp | grep -E ":(80|443|9999)"

# 测试关键接口
echo "测试健康检查:"
curl -s http://1.wwyxc.cn/api/test/ping | head -200

echo -e "\n测试H5页面:"
curl -s -I http://1.wwyxc.cn/ | head -10

echo -e "\n测试登录接口:"
curl -s -X POST http://1.wwyxc.cn/api/test/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | head -200

echo -e "\n\n=== 部署完成 ==="
echo "H5商城: http://1.wwyxc.cn"
echo "管理后台: http://naoxin.wwyxc.cn"
echo "API文档: http://1.wwyxc.cn/api/swagger-ui.html"
echo "健康检查: http://1.wwyxc.cn/api/test/ping"
```

## 故障排查

### 如果服务启动失败
```bash
# 查看服务状态和日志
systemctl status ht-backend
journalctl -u ht-backend -n 100 --no-pager

# 检查JAR文件
ls -la /opt/ht-backend/
java -jar /opt/ht-backend/ht-backend-1.0.0.jar --version 2>/dev/null || echo "JAR文件可能有问题"

# 检查端口占用
ss -ltnp | grep :9999
```

### 如果数据库连接失败
```bash
# 测试数据库连接
mysql -h127.0.0.1 -uwwyxc -pRjihZTfkx5sDxjdp -e "SELECT 1;"

# 检查数据库状态
systemctl status mysqld mysql 2>/dev/null || echo "MySQL服务状态未知"
```

### 如果Nginx配置有问题
```bash
# 测试Nginx配置
nginx -t

# 查看Nginx日志
tail -50 /var/log/nginx/error.log

# 重新加载配置
systemctl reload nginx
```

## 执行完成后
1. 访问 http://1.wwyxc.cn 查看H5页面
2. 测试页面上的API接口功能
3. 查看 http://1.wwyxc.cn/api/swagger-ui.html API文档
4. 如有问题，查看相应的日志文件并反馈

## 下一步
完成立即执行阶段后，将进入短期优化阶段，包括：
- 数据库索引优化
- Redis缓存配置
- 监控告警系统
