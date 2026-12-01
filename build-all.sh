#!/bin/bash
# ============================================
# 触觉音乐项目 - 一键全平台构建脚本
# 使用前请确保已安装对应工具链
# ============================================

set -e

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
WATCH_DIR="$ROOT_DIR/watch-app"
PHONE_DIR="$ROOT_DIR/phone-app-android"
WEB_DIR="$ROOT_DIR/phone-web-sync"

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

log_info()  { echo -e "${BLUE}[INFO]${NC} $1"; }
log_ok()    { echo -e "${GREEN}[OK]${NC} $1"; }
log_warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }
log_err()   { echo -e "${RED}[ERR]${NC} $1"; }

check_cmd() {
    if ! command -v "$1" &> /dev/null; then
        log_err "未找到命令: $1"
        echo "  安装建议: $2"
        return 1
    fi
    return 0
}

# ========== 手表端构建 ==========
build_watch() {
    log_info "=== 构建手表端快应用 ==="
    cd "$WATCH_DIR"

    if ! check_cmd "aiot" "npm install -g aiot-toolkit"; then
        log_warn "跳过手表端构建"
        return
    fi

    if [ ! -d "node_modules" ]; then
        log_info "安装依赖..."
        npm install
    fi

    log_info "构建 Debug 包 (侧载测试)..."
    aiot build
    if [ -f "dist/*.debug.rpk" ]; then
        log_ok "Debug 包: $(ls dist/*.debug.rpk)"
    fi

    # 检查签名配置
    if [ -f "sign/private.pem" ] && [ -f "sign/certificate.pem" ]; then
        log_info "构建 Release 包 (上架)..."
        aiot release
        if [ -f "dist/*.release.rpk" ]; then
            log_ok "Release 包: $(ls dist/*.release.rpk)"
        fi
    else
        log_warn "未找到签名文件 sign/private.pem + sign/certificate.pem"
        log_warn "生成方法: openssl req -newkey rsa:2048 -nodes -keyout sign/private.pem -x509 -days 3650 -out sign/certificate.pem"
    fi
}

# ========== 手机端 APK 构建 ==========
build_phone_apk() {
    log_info "=== 构建手机端 APK ==="
    cd "$PHONE_DIR"

    if ! check_cmd "./gradlew" "请在 Android Studio 中打开项目或安装 Gradle"; then
        log_warn "跳过 APK 构建"
        return
    fi

    # 检查 local.properties
    if [ ! -f "local.properties" ]; then
        log_err "缺少 local.properties (SDK 路径)"
        log_warn "请复制 local.properties.example 并修改 sdk.dir"
        return
    fi

    log_info "构建 Debug APK..."
    ./gradlew assembleDebug
    APK_DEBUG=$(find app/build/outputs/apk/debug -name "*.apk" 2>/dev/null | head -1)
    if [ -n "$APK_DEBUG" ]; then
        log_ok "Debug APK: $APK_DEBUG"
    fi

    # 检查签名配置
    if [ -f "keystore.properties" ]; then
        log_info "构建 Release APK..."
        ./gradlew assembleRelease
        APK_RELEASE=$(find app/build/outputs/apk/release -name "*.apk" 2>/dev/null | head -1)
        if [ -n "$APK_RELEASE" ]; then
            log_ok "Release APK: $APK_RELEASE"
        fi
    else
        log_warn "未找到 keystore.properties，跳过 Release 构建"
    fi

    # 构建 AAB (上架 Google Play)
    if [ -f "keystore.properties" ]; then
        log_info "构建 App Bundle (AAB)..."
        ./gradlew bundleRelease
        AAB=$(find app/build/outputs/bundle/release -name "*.aab" 2>/dev/null | head -1)
        if [ -n "$AAB" ]; then
            log_ok "AAB: $AAB"
        fi
    fi
}

# ========== 网页版 PWA 准备 ==========
build_web_pwa() {
    log_info "=== 准备网页版 PWA ==="
    cd "$WEB_DIR"

    # 生成图标
    if [ -f "generate-icons.js" ]; then
        if check_cmd "node" "安装 Node.js"; then
            log_info "生成 PWA 图标 (Node.js canvas)..."
            if [ ! -d "node_modules/canvas" ]; then
                npm install canvas @xmldom/xmldom 2>/dev/null || log_warn "canvas 安装失败，将生成占位符"
            fi
            node generate-icons.js
        elif check_cmd "magick" "brew install imagemagick / apt install imagemagick"; then
            log_info "生成 PWA 图标..."
            bash generate-icons.sh
        else
            log_warn "无可用图标生成工具，请手动运行 generate-icons.sh 或使用在线工具"
        fi
    fi

    # 验证关键文件
    for f in index.html app.js sw.js manifest.json icon.svg; do
        if [ -f "$f" ]; then
            log_ok "存在: $f"
        else
            log_err "缺失: $f"
        fi
    done

    log_ok "PWA 就绪，部署到任意 HTTPS 静态托管即可"
    echo "  推荐: npx serve . -p 8080 (本地测试)"
    echo "  部署: GitHub Pages / Netlify / Vercel / Cloudflare Pages"
}

# ========== 主流程 ==========
main() {
    echo "============================================"
    echo "  触觉音乐 - 全平台构建"
    echo "============================================"
    echo

    case "${1:-all}" in
        watch)
            build_watch
            ;;
        phone|apk)
            build_phone_apk
            ;;
        web|pwa)
            build_web_pwa
            ;;
        all)
            build_watch
            echo
            build_phone_apk
            echo
            build_web_pwa
            ;;
        *)
            echo "用法: $0 [watch|phone|web|all]"
            exit 1
            ;;
    esac

    echo
    echo "============================================"
    log_ok "构建完成！"
    echo "============================================"
    echo
    echo "产物位置:"
    [ -f "$WATCH_DIR/dist/*.debug.rpk" ] && echo "  手表 Debug: $WATCH_DIR/dist/*.debug.rpk"
    [ -f "$WATCH_DIR/dist/*.release.rpk" ] && echo "  手表 Release: $WATCH_DIR/dist/*.release.rpk"
    [ -f "$PHONE_DIR/app/build/outputs/apk/debug/app-debug.apk" ] && echo "  手机 Debug APK: $PHONE_DIR/app/build/outputs/apk/debug/app-debug.apk"
    [ -f "$PHONE_DIR/app/build/outputs/apk/release/app-release.apk" ] && echo "  手机 Release APK: $PHONE_DIR/app/build/outputs/apk/release/app-release.apk"
    [ -f "$PHONE_DIR/app/build/outputs/bundle/release/app-release.aab" ] && echo "  手机 AAB: $PHONE_DIR/app/build/outputs/bundle/release/app-release.aab"
    echo "  网页版: $WEB_DIR/ (部署即可)"
}

main "$@"