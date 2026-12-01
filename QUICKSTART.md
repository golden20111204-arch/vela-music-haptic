# 🚀 快速测试指南（无需完整环境）

## 方案一：网页版 PWA - 立即可测试 ⚡

**无需安装任何工具**，只要有 Chrome/Edge 浏览器即可：

### 1. 启动本地服务器（任选其一）

```bash
# 方式 A: Python 3 (系统自带)
cd phone-web-sync
python3 -m http.server 8080

# 方式 B: Node.js npx
cd phone-web-sync
npx serve . -p 8080

# 方式 C: PHP
cd phone-web-sync
php -S localhost:8080
```

### 2. 打开浏览器访问

```
http://localhost:8080
```

### 3. 功能测试清单

| 功能 | 测试方法 | 预期结果 |
|------|---------|---------|
| **界面加载** | 打开页面 | 深色主题、顶部显示"触觉音乐同步"、状态栏显示"未连接" |
| **扫描按钮** | 点击"扫描手表" | 弹出蓝牙设备选择器，列出附近的 Xiaomi/Redmi/Mi Watch |
| **连接手表** | 选择设备点击连接 | 显示"连接中..." → "已连接 - 设备名"，同步区域显示 |
| **开始同步** | 点击"开始同步音乐" | 进度条 0%→100%，显示当前同步曲目，完成后显示曲目列表 |
| **断开重连** | 点击"断开连接" → 重新扫描 | 状态回到未连接，可再次连接 |
| **PWA 安装** | 地址栏点击安装图标 | 应用安装到桌面/主屏幕，离线可打开 |

> ⚠️ **注意**：Web Bluetooth 要求 **HTTPS** 或 **localhost**。手表端需运行"触觉音乐"快应用并停留在"同步"页面。

---

## 方案二：手表端模拟器测试 📱

如果已安装 **AIoT-IDE**：

```bash
cd watch-app
npm install
# AIoT-IDE 打开 watch-app 目录
# 点击工具栏 "模拟器" → 创建 "Xiaomi Watch S4" 模拟器
# 点击 "调试" → 在模拟器中运行
```

**模拟器验证点**：
- [ ] 主页显示"触觉音乐"、电池/蓝牙状态
- [ ] 点击播放 → 震动马达启动（模拟器控制台显示 vibrator.start 调用）
- [ ] 切换触觉模式 → 震动模式参数变化
- [ ] 进入播放器页 → 黑胶唱片旋转动画、波形可视化
- [ ] 同步页 → 显示"未连接"、配对指引步骤
- [ ] 设置页 → 所有开关、滑块可交互

---

## 方案三：APK 真机安装测试 📲

如果有 Android 手机 + 数据线：

### 1. 获取 Debug APK
- 让我帮你在有 Android SDK 的环境构建，或
- 使用 GitHub Actions 云端构建（见下方）

### 2. 安装测试
```bash
# 开启 USB 调试
adb install phone-app-android/app/build/outputs/apk/debug/app-debug.apk
```

### 3. 真机验证清单
- [ ] 首次打开申请蓝牙/位置权限
- [ ] 点击扫描 → 发现手表 S4
- [ ] 连接成功 → 显示手表电量、名称
- [ ] 同步音乐 → 进度通知栏显示
- [ ] 手表端收到曲目列表、可播放

---

## ☁️ 云端免费构建 APK (GitHub Actions)

**零本地环境**，推送代码自动产出 APK：

### 1. 创建 GitHub 仓库
```bash
git init
git add .
git commit -m "Initial commit"
# 在 GitHub 创建同名仓库并推送
```

### 2. 启用 Actions (`.github/workflows/build-apk.yml` 已包含在项目中)

### 3. 下载产物
- Actions 页面 → 最新运行 → Artifacts → `app-debug.apk` / `app-release.aab`

---

## 🔧 常见问题快速排查

| 现象 | 原因 | 解决 |
|------|------|------|
| 网页版"扫描"按钮无反应 | 浏览器不支持 Web Bluetooth | 用 Chrome/Edge 最新版，HTTPS 或 localhost |
| 扫描不到手表 | 手表未开启快应用/蓝牙 | 手表打开"触觉音乐"→同步页，确保蓝牙开启 |
| 连接后立即断开 | 手表端未监听 interconnect | 确保手表应用在前台运行，未息屏 |
| APK 安装后闪退 | 缺少权限/签名冲突 | 卸载旧版，重新安装 Debug 包 |
| 模拟器黑屏 | AIoT-IDE 版本过旧 | 更新到最新版 AIoT-IDE |

---

## 📞 需要我帮忙？

如果你有 **GitHub 仓库**，我可以：
1. 推送代码触发 Actions 自动构建 APK
2. 提供现成的 `.debug.rpk` 侧载包（需我有 AIoT-IDE 环境）

**当前最快路径**：直接运行 `python3 -m http.server 8080` 在 `phone-web-sync` 目录，用 Chrome 打开 `http://localhost:8080` 即可体验完整同步流程（除实际蓝牙连接外）。