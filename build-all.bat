@echo off
REM ============================================
REM 触觉音乐项目 - 一键全平台构建脚本 (Windows)
REM 使用前请确保已安装对应工具链
REM ============================================

setlocal enabledelayedexpansion

set "ROOT_DIR=%~dp0"
set "WATCH_DIR=%ROOT_DIR%watch-app"
set "PHONE_DIR=%ROOT_DIR%phone-app-android"
set "WEB_DIR=%ROOT_DIR%phone-web-sync"

echo ============================================
echo   触觉音乐 - 全平台构建 (Windows)
echo ============================================
echo.

REM ---------- 手表端构建 ----------
echo [INFO] 构建手表端快应用...
cd /d "%WATCH_DIR%"

where aiot >nul 2>&1
if %errorlevel% neq 0 (
    echo [WARN] 未找到 aiot 命令，请先运行: npm install -g aiot-toolkit
    echo [WARN] 跳过手表端构建
) else (
    if not exist node_modules (
        echo [INFO] 安装依赖...
        npm install
    )
    echo [INFO] 构建 Debug 包...
    aiot build
    if exist dist\*.debug.rpk (
        echo [OK] Debug 包已生成: dist\*.debug.rpk
    )

    if exist sign\private.pem if exist sign\certificate.pem (
        echo [INFO] 构建 Release 包...
        aiot release
        if exist dist\*.release.rpk (
            echo [OK] Release 包已生成: dist\*.release.rpk
        )
    ) else (
        echo [WARN] 未找到签名文件 sign\private.pem + sign\certificate.pem
        echo [WARN] 生成方法: openssl req -newkey rsa:2048 -nodes -keyout sign\private.pem -x509 -days 3650 -out sign\certificate.pem
    )
)

echo.

REM ---------- 手机端 APK 构建 ----------
echo [INFO] 构建手机端 APK...
cd /d "%PHONE_DIR%"

if not exist gradlew.bat (
    echo [WARN] 未找到 gradlew.bat，请在 Android Studio 中打开项目
    echo [WARN] 跳过 APK 构建
) else (
    if not exist local.properties (
        echo [ERR] 缺少 local.properties (SDK 路径)
        echo [WARN] 请复制 local.properties.example 并修改 sdk.dir
    ) else (
        echo [INFO] 构建 Debug APK...
        call gradlew.bat assembleDebug
        dir /b app\build\outputs\apk\debug\*.apk >nul 2>&1 && (
            echo [OK] Debug APK 已生成: app\build\outputs\apk\debug\app-debug.apk
        )

        if exist keystore.properties (
            echo [INFO] 构建 Release APK...
            call gradlew.bat assembleRelease
            dir /b app\build\outputs\apk\release\*.apk >nul 2>&1 && (
                echo [OK] Release APK 已生成: app\build\outputs\apk\release\app-release.apk
            )
            echo [INFO] 构建 App Bundle (AAB)...
            call gradlew.bat bundleRelease
            dir /b app\build\outputs\bundle\release\*.aab >nul 2>&1 && (
                echo [OK] AAB 已生成: app\build\outputs\bundle\release\app-release.aab
            )
        ) else (
            echo [WARN] 未找到 keystore.properties，跳过 Release/AAB 构建
        )
    )
)

echo.

REM ---------- 网页版 PWA ----------
echo [INFO] 准备网页版 PWA...
cd /d "%WEB_DIR%"

where node >nul 2>&1
if %errorlevel% equ 0 (
    echo [INFO] 生成 PWA 图标...
    if not exist node_modules\canvas (
        npm install canvas @xmldom/xmldom 2>nul || echo [WARN] canvas 安装失败
    )
    node generate-icons.js
) else (
    where magick >nul 2>&1
    if %errorlevel% equ 0 (
        bash generate-icons.sh
    ) else (
        echo [WARN] 无可用图标生成工具，请手动运行 generate-icons.sh
    )
)

for %%f in (index.html app.js sw.js manifest.json icon.svg) do (
    if exist %%f (
        echo [OK] 存在: %%f
    ) else (
        echo [ERR] 缺失: %%f
    )
)

echo.
echo ============================================
echo [OK] 构建完成！
echo ============================================
echo.
echo 产物位置:
if exist "%WATCH_DIR%\dist\*.debug.rpk" echo   手表 Debug: %WATCH_DIR%\dist\*.debug.rpk
if exist "%WATCH_DIR%\dist\*.release.rpk" echo   手表 Release: %WATCH_DIR%\dist\*.release.rpk
if exist "%PHONE_DIR%\app\build\outputs\apk\debug\app-debug.apk" echo   手机 Debug APK: %PHONE_DIR%\app\build\outputs\apk\debug\app-debug.apk
if exist "%PHONE_DIR%\app\build\outputs\apk\release\app-release.apk" echo   手机 Release APK: %PHONE_DIR%\app\build\outputs\apk\release\app-release.apk
if exist "%PHONE_DIR%\app\build\outputs\bundle\release\app-release.aab" echo   手机 AAB: %PHONE_DIR%\app\build\outputs\bundle\release\app-release.aab
echo   网页版: %WEB_DIR%\ (部署即可)
echo.

pause