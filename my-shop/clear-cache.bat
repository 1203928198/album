@echo off
echo 正在清理项目缓存...

REM 删除node_modules
if exist "node_modules" (
    echo 删除 node_modules...
    rmdir /s /q "node_modules"
)

REM 删除unpackage目录
if exist "unpackage" (
    echo 删除 unpackage...
    rmdir /s /q "unpackage"
)

REM 删除package-lock.json
if exist "package-lock.json" (
    echo 删除 package-lock.json...
    del "package-lock.json"
)

echo 缓存清理完成！
echo 请重新运行 npm install 和 npm run dev:mp-weixin
pause
