# 触觉音乐 - 小米手表 S4 快应用

一个创新的音乐快应用，通过手表马达震动来"播放"音乐，让用户通过触觉感受音乐节奏。配套手机端同步工具（APK 原生应用 + 网页版 PWA 备选）。

## 🎯 项目特色

- **触觉音乐播放**：将音乐节奏/BPM 转换为马达震动模式，三种触觉模式：
  - 🎵 **节奏跟随**：每拍一次短震动，跟随音乐节奏
  - 🥁 **重音强调**：强拍长震动、弱拍短震动，突出音乐重音
  - 🎶 **旋律轮廓**：模拟旋律起伏的振动强度变化
- **多屏适配**：完美适配小米手表 S4 圆形屏幕（466×466，designWidth: 233）
- **手机同步**：支持蓝牙连接手表，同步音乐库、播放列表、触觉配置
- **双端同步方案**：
  - 📱 **原生 APK**：Android 原生应用，完整功能，后台同步
  - 🌐 **网页版 PWA**：基于 Web Bluetooth API，免安装，跨平台

## 📁 项目结构

```
vela-music-haptic/
├── watch-app/                    # 手表端快应用 (Vela OS)
│   ├── manifest.json             # 应用配置
│   └── src/
│       └── pages/
│           ├── index/            # 主页 - 播放控制、快捷操作
│           ├── player/           # 播放器 - 详细控制、波形可视化
│           ├── sync/             # 同步 - 手机连接、同步管理
│           └── settings/         # 设置 - 触觉、播放、同步配置
│
├── phone-app-android/            # 手机端原生 APK (Android/Kotlin)
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── java/com/xiaomi/vela/hapticmusic/
│   │   │   │   ├── model/        # 数据模型
│   │   │   │   ├── service/      # 蓝牙、同步服务
│   │   │   │   └── ui/           # Compose UI
│   │   │   └── res/              # 资源文件
│   │   └── build.gradle.kts
│   └── build.gradle.kts
│
├── phone-web-sync/               # 手机端网页版 PWA
│   ├── index.html                # 主页面
│   ├── app.js                    # 核心逻辑 (Web Bluetooth)
│   ├── sw.js                     # Service Worker
│   ├── manifest.json             # PWA 配置
│   ├── icon.svg                  # 图标源文件
│   └── generate-icons.sh         # 图标生成脚本
│
└── README.md                     # 本文档
```

## 🚀 快速开始

### 1. 手表端快应用开发

#### 环境准备
```bash
# 1. 下载并安装 AIoT-IDE
# 官网: https://iot.mi.com/vela/quickapp/zh/guide/start/use-ide.html

# 2. 安装 Node.js 18+ 和构建工具
npm install -g aiot-toolkit

# 3. 克隆/进入项目
cd watch-app
npm install
```

#### 开发调试
```bash
# 使用 AIoT-IDE 打开 watch-app 目录
# 点击"调试"按钮启动模拟器
# 或命令行:
npm run build    # 编译生成 .rpk (debug)
npm run release  # 生成签名 .rpk (release)
```

#### 真机安装
- **方式一**：使用小米穿戴设备调试工具（AstroBox）蓝牙侧载 `.debug.rpk`
- **方式二**：通过手机端同步应用推送安装

### 2. 手机端原生 APK 构建

#### 环境要求
- Android Studio Hedgehog (2023.1.1) 或更高
- JDK 17+
- Android SDK 34

#### 构建步骤
```bash
cd phone-app-android

# 使用 Android Studio 打开项目
# 或命令行构建:
./gradlew assembleDebug    # 调试版 APK
./gradlew assembleRelease  # 发布版 APK (需配置签名)

# 输出位置:
# app/build/outputs/apk/debug/app-debug.apk
# app/build/outputs/apk/release/app-release.apk
```

#### 权限配置
应用需要以下权限（首次运行会请求）：
- 蓝牙连接/扫描 (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`)
- 位置权限 (`ACCESS_FINE_LOCATION`) - 蓝牙扫描必需
- 文件读取 (`READ_MEDIA_AUDIO`) - 选择本地音乐
- 前台服务 (`FOREGROUND_SERVICE_CONNECTED_DEVICE`) - 后台同步

### 3. 手机端网页版 PWA 使用

#### 本地开发
```bash
cd phone-web-sync

# 生成 PWA 图标 (需要 ImageMagick 或 Inkscape)
chmod +x generate-icons.sh
./generate-icons.sh

# 使用任意静态服务器 (需 HTTPS 或 localhost)
npx serve . -p 8080
# 或
python3 -m http.server 8080
```

#### 部署到生产环境
- 部署到任意支持 HTTPS 的静态托管服务
- 推荐：GitHub Pages, Netlify, Vercel, Cloudflare Pages
- 确保配置正确的 `Content-Type` 和 `Service Worker` 作用域

#### 安装为 PWA
1. 在 Chrome/Edge 中打开页面
2. 点击地址栏的"安装"图标，或菜单"安装触觉音乐同步"
3. 桌面/手机主屏幕将出现应用图标，支持离线使用

## 🔧 核心技术实现

### 手表端 - 马达震动同步算法

```javascript
// 核心：根据 BPM 生成振动模式
generateHapticPattern() {
  const beatInterval = 60000 / bpm;  // 每拍毫秒数

  switch (mode) {
    case 'rhythm':   // 每拍震动
      return { duration: 50, interval: beatInterval, count: 999 };
    case 'beat':     // 强弱拍交替
      return { duration: 80, interval: beatInterval * 2, count: 999 };
    case 'melody':   // 旋律轮廓
      return { duration: 60, interval: beatInterval * 1.5, count: 999 };
  }
}

// 使用系统振动任务 API (S4 支持)
vibrator.start({ duration, interval, count, success, fail });
```

### 手表-手机通信协议

基于 `@system.interconnect` (手表) + Web Bluetooth / Wearable API (手机)

```javascript
// 消息类型
const MESSAGE_TYPES = {
  SYNC_REQUEST: 'sync_request',        // 请求同步
  TRACK_LIST: 'track_list',            // 曲目列表
  CURRENT_TRACK: 'current_track',      // 当前播放曲目
  PLAYBACK_CONTROL: 'playback_control',// 播放控制
  PLAYBACK_STATE: 'playback_state',    // 播放状态同步
  SYNC_PROGRESS: 'sync_progress'       // 同步进度
};
```

### 网页版 Web Bluetooth 实现

```javascript
// 连接手表
const device = await navigator.bluetooth.requestDevice({
  filters: [{ namePrefix: 'Xiaomi Watch' }, { namePrefix: 'Redmi Watch' }],
  optionalServices: ['0000ffe0-0000-1000-8000-00805f9b34fb']
});

const server = await device.gatt.connect();
const service = await server.getPrimaryService(SERVICE_UUID);
const writeChar = await service.getCharacteristic(WRITE_UUID);
const notifyChar = await service.getCharacteristic(NOTIFY_UUID);

await notifyChar.startNotifications();
notifyChar.addEventListener('characteristicvaluechanged', handleNotification);

// 发送数据
await writeChar.writeValue(new TextEncoder().encode(JSON.stringify(message)));
```

## 📱 支持设备

| 设备 | 屏幕 | 分辨率 | designWidth | vibrator.start() |
|------|------|--------|-------------|------------------|
| Xiaomi Watch S4 | 圆形 1.43" | 466×466 | 233 | ✅ 支持 |
| Xiaomi Watch S3 | 圆形 1.43" | 466×466 | 233 | ✅ 支持 |
| Redmi Watch 5 | 矩形 2.07" | 432×514 | 216 | ✅ 支持 |
| Xiaomi Watch S5 | 圆形 | - | - | ✅ 支持 |
| 小米手环 9/9 Pro | 胶囊/方形 | - | 192/336 | ❌ 不支持 start() |

> **注意**：`vibrator.start()` 仅在 Watch S3/S4/S5 等高端表款支持，手环系列仅支持 `vibrator.vibrate({mode: 'short/long'})`。本应用在不支持设备上会自动回退到简单振动模式。

## 🎨 触觉模式设计指南

| 模式 | 适用场景 | 震动特征 | BPM 范围 |
|------|----------|----------|----------|
| 节奏跟随 | 电子音乐、流行、嘻哈 | 每拍固定短震动 | 60-180 |
| 重音强调 | 摇滚、古典、爵士 | 强拍长震动(80ms) + 弱拍短震动 | 60-140 |
| 旋律轮廓 | 纯音乐、环境音乐 | 振动时长随音高变化 | 50-120 |

## 🔐 安全与隐私

- **本地优先**：所有音乐数据、同步记录仅存储在本地
- **无云端上传**：不收集用户播放习惯、音乐库信息
- **蓝牙通信**：仅在用户主动配对时建立连接
- **权限最小化**：仅申请必要的蓝牙、位置、文件权限

## 🛠️ 开发工具链

| 工具 | 用途 | 版本要求 |
|------|------|----------|
| AIoT-IDE | 手表快应用 IDE | 最新版 |
| aiot-toolkit | 命令行构建工具 | npm 包 |
| Android Studio | APK 开发 | Hedgehog+ |
| Chrome DevTools | 网页版调试 | - |
| ImageMagick/Inkscape | PWA 图标生成 | - |

## 📦 打包发布清单

### 手表端 (.rpk)
- [ ] 配置 `manifest.json` 版本号、图标、权限
- [ ] 生成签名证书 (`openssl req -newkey rsa:2048 ...`)
- [ ] 运行 `npm run release` 生成 `.release.rpk`
- [ ] 在 AIoT-IDE 中上传至小米快应用商店

### 手机端 APK
- [ ] 配置 `build.gradle.kts` 签名配置
- [ ] 运行 `./gradlew bundleRelease` 生成 `.aab`
- [ ] 上传至 Google Play Console / 小米应用商店

### 网页版 PWA
- [ ] 运行 `generate-icons.sh` 生成所有尺寸图标
- [ ] 验证 `manifest.json` 和 `sw.js` 路径正确
- [ ] 部署至 HTTPS 静态托管
- [ ] 使用 Lighthouse 审核 PWA 评分

## 🐛 常见问题

### Q: 手表端振动不工作？
A: 检查设备是否支持 `vibrator.start()`。S4 支持，手环 9/9 Pro 不支持。应用会自动回退到 `vibrator.vibrate()`。

### Q: 网页版无法连接手表？
A: 确保：
1. 使用 Chrome/Edge 桌面版或 Android Chrome
2. 页面通过 HTTPS 或 localhost 访问
3. 手表上已打开"触觉音乐"应用并处于同步页面
4. 已授权蓝牙权限和位置权限

### Q: APK 构建失败？
A: 检查：
1. JDK 17 已安装并配置 `JAVA_HOME`
2. Android SDK 34 已安装
3. `local.properties` 中 `sdk.dir` 路径正确
4. 签名配置 (`keystore.properties`) 存在

### Q: 同步速度很慢？
A: 蓝牙 LE 传输速度受限（~20 KB/s）。建议：
- 启用"仅 WiFi 同步"选项，大文件通过手机热点传输
- 分批同步，避免一次传输过多曲目

## 📄 许可证

MIT License - 详见 [LICENSE](LICENSE)

## 🙏 致谢

- [Xiaomi Vela 官方文档](https://iot.mi.com/vela/quickapp/zh/)
- [OpenVela 快应用示例](https://github.com/open-vela/packages_fe_examples)
- [小米手环开发指南](https://github.com/KaiTeeDreamChai/xiaomi-band-dev-guide)
- 社区开发者分享的避坑经验

## 📞 联系方式

- Issues: [GitHub Issues](https://github.com/your-repo/issues)
- Email: feedback@example.com

---

**享受指尖上的音乐律动！** 🎵📳