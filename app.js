/**
 * 触觉音乐同步 - 网页版
 * 基于 Web Bluetooth API 与小米手表 S4 快应用通信
 * 支持 PWA 离线使用
 */

// ============ 常量定义 ============
const UUIDS = {
    SERVICE: '0000ffe0-0000-1000-8000-00805f9b34fb',
    WRITE: '0000ffe1-0000-1000-8000-00805f9b34fb',
    NOTIFY: '0000ffe2-0000-1000-8000-00805f9b34fb'
};

const MESSAGE_TYPES = {
    SYNC_REQUEST: 'sync_request',
    TRACK_LIST: 'track_list',
    CURRENT_TRACK: 'current_track',
    PLAYBACK_CONTROL: 'playback_control',
    PLAYBACK_STATE: 'playback_state',
    SYNC_REQUEST_FROM_WATCH: 'sync_request',
    REQUEST_TRACK_LIST: 'request_track_list',
    PAIRING_CODE: 'pairing_code',
    ERROR: 'error',
    SYNC_PROGRESS: 'sync_progress'
};

const WATCH_NAME_PREFIXES = ['Xiaomi Watch', 'Redmi Watch', 'Mi Watch'];

// ============ 状态管理 ============
const state = {
    bluetoothDevice: null,
    gattServer: null,
    writeCharacteristic: null,
    notifyCharacteristic: null,
    isConnected: false,
    isConnecting: false,
    isScanning: false,
    discoveredDevices: [],
    selectedDevice: null,
    syncState: 'idle', // idle, syncing, completed, error
    syncProgress: 0,
    syncedTracks: [],
    currentSyncTrack: null
};

// ============ DOM 元素缓存 ============
const elements = {};

// ============ 工具函数 ============
const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => document.querySelectorAll(selector);

function showToast(message, type = 'info') {
    const container = $('#toastContainer');
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.textContent = message;
    container.appendChild(toast);

    // 触发重排以启用动画
    toast.offsetHeight;
    toast.classList.add('show');

    setTimeout(() => {
        toast.classList.remove('show');
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

function setSectionVisible(sectionId, visible) {
    const el = $(`#${sectionId}`);
    if (el) {
        el.classList.toggle('visible', visible);
    }
}

function updateConnectionUI() {
    const dot = $('#statusDot');
    const text = $('#statusText');
    const scanBtn = $('#scanBtn');
    const syncBtn = $('#syncBtn');
    const refreshBtn = $('#refreshBtn');
    const disconnectBtn = $('#disconnectBtn');

    if (state.isConnected) {
        dot.className = 'status-dot connected';
        text.textContent = `已连接 - ${state.selectedDevice?.name || '手表'}`;
        scanBtn.disabled = true;
        $('#scanBtnText').textContent = '已连接';
        syncBtn.disabled = false;
        refreshBtn.disabled = false;
        disconnectBtn.style.display = 'flex';
        setSectionVisible('guideSection', false);
        setSectionVisible('scanSection', false);
        setSectionVisible('syncSection', true);
        setSectionVisible('tracksSection', true);
        loadSyncedTracks();
    } else if (state.isConnecting) {
        dot.className = 'status-dot connecting';
        text.textContent = '连接中...';
        scanBtn.disabled = true;
        syncBtn.disabled = true;
        refreshBtn.disabled = true;
    } else {
        dot.className = 'status-dot';
        text.textContent = '未连接';
        scanBtn.disabled = false;
        $('#scanBtnText').textContent = '扫描手表';
        syncBtn.disabled = true;
        refreshBtn.disabled = true;
        disconnectBtn.style.display = 'none';
        setSectionVisible('guideSection', true);
        setSectionVisible('scanSection', true);
        setSectionVisible('syncSection', false);
        setSectionVisible('tracksSection', false);
    }
}

function updateSyncUI() {
    const icon = $('#syncIcon');
    const title = $('#syncTitle');
    const subtitle = $('#syncSubtitle');
    const progressContainer = $('#progressContainer');
    const progressFill = $('#progressFill');
    const progressText = $('#progressText');
    const currentTrack = $('#currentTrack');
    const syncBtn = $('#syncBtn');
    const trackCover = $('#trackCover');
    const trackName = $('#trackName');
    const trackArtist = $('#trackArtist');

    switch (state.syncState) {
        case 'idle':
            icon.className = 'sync-icon';
            icon.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="28" height="28"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0114.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0020.49 15"/></svg>`;
            title.textContent = '准备同步';
            subtitle.textContent = '连接手表后点击开始同步音乐';
            progressContainer.classList.remove('visible');
            currentTrack.style.display = 'none';
            syncBtn.disabled = false;
            syncBtn.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0114.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0020.49 15"/></svg><span>开始同步音乐</span>`;
            break;

        case 'syncing':
            icon.className = 'sync-icon syncing';
            icon.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="28" height="28"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0114.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0020.49 15"/></svg>`;
            title.textContent = '同步中...';
            subtitle.textContent = state.currentSyncTrack ? `正在同步: ${state.currentSyncTrack.title}` : '正在传输数据...';
            progressContainer.classList.add('visible');
            progressFill.style.width = `${state.syncProgress}%`;
            progressText.textContent = `${state.syncProgress}%`;
            syncBtn.disabled = true;
            syncBtn.innerHTML = `<span class="spinner"></span><span>同步中 ${state.syncProgress}%</span>`;
            if (state.currentSyncTrack) {
                currentTrack.style.display = 'flex';
                trackCover.src = state.currentSyncTrack.cover || 'icon.svg';
                trackName.textContent = state.currentSyncTrack.title;
                trackArtist.textContent = state.currentSyncTrack.artist;
            }
            break;

        case 'completed':
            icon.className = 'sync-icon success';
            icon.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="28" height="28"><polyline points="20 6 9 17 4 12"/></svg>`;
            title.textContent = '同步完成';
            subtitle.textContent = `成功同步 ${state.syncedTracks.length} 首曲目`;
            progressContainer.classList.remove('visible');
            currentTrack.style.display = 'none';
            syncBtn.disabled = false;
            syncBtn.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0114.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0020.49 15"/></svg><span>再次同步</span>`;
            showToast('同步完成！', 'success');
            loadSyncedTracks();
            break;

        case 'error':
            icon.className = 'sync-icon error';
            icon.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="28" height="28"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>`;
            title.textContent = '同步失败';
            subtitle.textContent = state.syncError || '请重试';
            progressContainer.classList.remove('visible');
            currentTrack.style.display = 'none';
            syncBtn.disabled = false;
            syncBtn.innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><path d="M23 4v6h-6"/><path d="M1 20v-6h6"/><path d="M3.51 9a9 9 0 0114.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0020.49 15"/></svg><span>重试同步</span>`;
            showToast(`同步失败: ${state.syncError}`, 'error');
            break;
    }
}

function renderDeviceList() {
    const list = $('#deviceList');
    const empty = $('#emptyDevices');
    const emptyText = $('#emptyText');

    if (state.discoveredDevices.length === 0) {
        list.innerHTML = '';
        empty.style.display = 'block';
        if (state.isScanning) {
            emptyText.textContent = '正在搜索手表设备...';
        }
        return;
    }

    empty.style.display = 'none';
    list.innerHTML = state.discoveredDevices.map(device => `
        <div class="device-item ${state.selectedDevice?.id === device.id ? 'selected' : ''}" 
             onclick="selectDevice('${device.id}')">
            <div class="device-info">
                <div class="device-name">${escapeHtml(device.name)}</div>
                <div class="device-meta">
                    ${device.id} • ${device.rssi ? `信号: ${device.rssi} dBm` : '未知信号'}
                    ${device.battery !== undefined ? ` • 电量: ${device.battery}%` : ''}
                </div>
            </div>
            ${state.selectedDevice?.id === device.id ? 
                '<svg class="device-check" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="24" height="24"><polyline points="20 6 9 17 4 12"/></svg>' : ''}
        </div>
    `).join('');
}

function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

function renderTrackList() {
    const list = $('#trackList');
    const count = $('#tracksCount');

    count.textContent = `${state.syncedTracks.length} 首`;

    if (state.syncedTracks.length === 0) {
        list.innerHTML = `
            <div class="empty-devices" style="padding: 24px;">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" width="48" height="48">
                    <path d="M9 18V5l12-2v13"/>
                    <circle cx="6" cy="18" r="3"/>
                    <circle cx="18" cy="16" r="3"/>
                </svg>
                <p>暂无同步曲目，点击"开始同步音乐"获取</p>
            </div>
        `;
        return;
    }

    list.innerHTML = state.syncedTracks.map(track => `
        <div class="track-item">
            <img src="${track.cover || 'icon.svg'}" alt="${escapeHtml(track.title)}">
            <div class="track-info">
                <div class="track-name">${escapeHtml(track.title)}</div>
                <div class="track-artist">${escapeHtml(track.artist)}</div>
            </div>
        </div>
    `).join('');
}

// ============ 蓝牙通信核心 ============
async function requestBluetoothPermissions() {
    try {
        // 检查是否支持 Web Bluetooth
        if (!navigator.bluetooth) {
            throw new Error('当前浏览器不支持 Web Bluetooth API，请使用 Chrome/Edge 等现代浏览器');
        }

        // 请求蓝牙设备
        const device = await navigator.bluetooth.requestDevice({
            filters: [
                { namePrefix: 'Xiaomi Watch' },
                { namePrefix: 'Redmi Watch' },
                { namePrefix: 'Mi Watch' }
            ],
            optionalServices: [UUIDS.SERVICE]
        });

        return device;
    } catch (error) {
        if (error.name === 'NotFoundError') {
            throw new Error('未找到符合条件的手表设备，请确保手表已开启蓝牙并运行"触觉音乐"应用');
        }
        throw error;
    }
}

async function connectToDevice(device) {
    state.isConnecting = true;
    state.bluetoothDevice = device;
    updateConnectionUI();

    try {
        // 连接 GATT 服务器
        const server = await device.gatt.connect();
        state.gattServer = server;

        // 获取服务
        const service = await server.getPrimaryService(UUIDS.SERVICE);

        // 获取特征值
        state.writeCharacteristic = await service.getCharacteristic(UUIDS.WRITE);
        state.notifyCharacteristic = await service.getCharacteristic(UUIDS.NOTIFY);

        // 启用通知
        await state.notifyCharacteristic.startNotifications();
        state.notifyCharacteristic.addEventListener('characteristicvaluechanged', handleNotification);

        // 监听断开连接
        device.addEventListener('gattserverdisconnected', onDisconnected);

        state.isConnected = true;
        state.isConnecting = false;
        updateConnectionUI();

        showToast('连接成功！', 'success');

        // 发送配对确认
        sendMessage({ type: MESSAGE_TYPES.PAIRING_CODE, code: generatePairingCode() });

        return true;
    } catch (error) {
        console.error('连接失败:', error);
        state.isConnecting = false;
        state.isConnected = false;
        await cleanup();
        updateConnectionUI();
        throw error;
    }
}

function onDisconnected() {
    console.log('设备已断开连接');
    state.isConnected = false;
    state.isConnecting = false;
    cleanup().then(() => {
        updateConnectionUI();
        showToast('手表连接已断开', 'error');
    });
}

async function cleanup() {
    if (state.notifyCharacteristic) {
        try {
            await state.notifyCharacteristic.stopNotifications();
            state.notifyCharacteristic.removeEventListener('characteristicvaluechanged', handleNotification);
        } catch (e) {}
    }
    if (state.gattServer && state.gattServer.connected) {
        state.gattServer.disconnect();
    }
    state.gattServer = null;
    state.writeCharacteristic = null;
    state.notifyCharacteristic = null;
    state.bluetoothDevice = null;
}

function handleNotification(event) {
    const value = event.target.value;
    const decoder = new TextDecoder('utf-8');
    const json = decoder.decode(value);

    try {
        const message = JSON.parse(json);
        handleIncomingMessage(message);
    } catch (e) {
        console.warn('解析消息失败:', json);
    }
}

function handleIncomingMessage(message) {
    console.log('收到手表消息:', message);

    switch (message.type) {
        case MESSAGE_TYPES.SYNC_REQUEST:
            // 手表请求同步
            if (state.syncState === 'idle') {
                startSync();
            }
            break;

        case MESSAGE_TYPES.REQUEST_TRACK_LIST:
            // 手表请求曲目列表
            sendTrackList();
            break;

        case MESSAGE_TYPES.PLAYBACK_STATE:
            // 手表播放状态更新
            console.log('手表播放状态:', message.state);
            break;

        case MESSAGE_TYPES.ERROR:
            state.syncState = 'error';
            state.syncError = message.message;
            updateSyncUI();
            break;

        case MESSAGE_TYPES.SYNC_PROGRESS:
            state.syncProgress = message.progress;
            if (message.status === 'completed') {
                // 更新本地同步状态
                const track = state.syncedTracks.find(t => t.id === message.trackId);
                if (track) track.synced = true;
            }
            updateSyncUI();
            break;
    }
}

function sendMessage(message) {
    if (!state.writeCharacteristic) {
        console.warn('未连接，无法发送消息');
        return false;
    }

    try {
        const json = JSON.stringify(message);
        const encoder = new TextEncoder();
        const data = encoder.encode(json);

        // 分包发送（MTU 限制）
        const MTU = 200; // 保守估计
        if (data.length <= MTU) {
            state.writeCharacteristic.writeValue(data);
        } else {
            // 分片发送
            for (let i = 0; i < data.length; i += MTU) {
                const chunk = data.slice(i, i + MTU);
                state.writeCharacteristic.writeValue(chunk);
            }
        }
        return true;
    } catch (error) {
        console.error('发送失败:', error);
        return false;
    }
}

// ============ 扫描功能 ============
async function toggleScan() {
    if (state.isScanning) {
        stopScan();
        return;
    }

    try {
        state.isScanning = true;
        $('#scanBtnText').textContent = '停止扫描';
        $('#scanBtn').innerHTML = `<span class="spinner"></span><span>停止扫描</span>`;
        $('#emptyText').textContent = '正在搜索手表设备...';
        renderDeviceList();

        // 使用 requestDevice 进行一次性扫描（Web Bluetooth 不支持持续扫描）
        // 这里模拟持续扫描效果
        const device = await navigator.bluetooth.requestDevice({
            filters: WATCH_NAME_PREFIXES.map(prefix => ({ namePrefix: prefix })),
            optionalServices: [UUIDS.SERVICE]
        });

        // 添加到发现列表
        const existingIndex = state.discoveredDevices.findIndex(d => d.id === device.id);
        const deviceInfo = {
            id: device.id,
            name: device.name || `Watch ${device.id.slice(-4)}`,
            rssi: null,
            battery: null
        };

        if (existingIndex >= 0) {
            state.discoveredDevices[existingIndex] = deviceInfo;
        } else {
            state.discoveredDevices.push(deviceInfo);
        }

        renderDeviceList();

        // 自动选择第一个设备
        if (!state.selectedDevice && state.discoveredDevices.length > 0) {
            selectDevice(state.discoveredDevices[0].id);
        }

    } catch (error) {
        if (error.name !== 'NotFoundError') {
            showToast(`扫描失败: ${error.message}`, 'error');
        }
    } finally {
        stopScan();
    }
}

function stopScan() {
    state.isScanning = false;
    $('#scanBtnText').textContent = '扫描手表';
    $('#scanBtn').innerHTML = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="20" height="20"><path d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/></svg><span>扫描手表</span>`;
    renderDeviceList();
}

function selectDevice(deviceId) {
    const device = state.discoveredDevices.find(d => d.id === deviceId);
    if (device) {
        state.selectedDevice = device;
        renderDeviceList();
    }
}

async function connectSelectedDevice() {
    if (!state.selectedDevice) {
        showToast('请先选择设备', 'error');
        return;
    }

    try {
        // 通过 ID 重新获取设备（Web Bluetooth 需要用户交互）
        const device = await navigator.bluetooth.requestDevice({
            filters: [{ services: [UUIDS.SERVICE] }],
            optionalServices: [UUIDS.SERVICE]
        });

        await connectToDevice(device);
    } catch (error) {
        showToast(`连接失败: ${error.message}`, 'error');
    }
}

// 从设备列表点击连接
window.selectDevice = selectDevice;
window.connectSelectedDevice = connectSelectedDevice;

// ============ 同步功能 ============
async function startSync() {
    if (!state.isConnected) {
        showToast('请先连接手表', 'error');
        return;
    }

    state.syncState = 'syncing';
    state.syncProgress = 0;
    state.syncError = null;
    state.currentSyncTrack = null;
    updateSyncUI();

    try {
        // 发送同步请求
        sendMessage({
            type: MESSAGE_TYPES.SYNC_REQUEST,
            options: {
                playlist: true,
                hapticConfig: true,
                wifiOnly: true
            }
        });

        // 发送曲目列表
        await sendTrackList();

        // 模拟同步进度
        await simulateSyncProgress();

        state.syncState = 'completed';
        updateSyncUI();

    } catch (error) {
        state.syncState = 'error';
        state.syncError = error.message;
        updateSyncUI();
    }
}

async function sendTrackList() {
    // 获取本地音乐文件（通过 File System Access API 或模拟数据）
    const tracks = await getLocalTracks();

    sendMessage({
        type: MESSAGE_TYPES.TRACK_LIST,
        tracks: tracks.map(t => t.toWatchSyncFormat())
    });

    state.syncedTracks = tracks;
}

async function getLocalTracks() {
    // 尝试使用 File System Access API 读取本地音乐
    // 如果不支持，返回模拟数据
    if ('showOpenFilePicker' in window) {
        try {
            return await pickMusicFiles();
        } catch (e) {
            console.warn('文件选择取消或失败，使用模拟数据');
        }
    }

    // 模拟曲目数据
    return generateMockTracks();
}

async function pickMusicFiles() {
    const handles = await window.showOpenFilePicker({
        types: [{
            description: '音频文件',
            accept: {
                'audio/mpeg': ['.mp3'],
                'audio/flac': ['.flac'],
                'audio/wav': ['.wav'],
                'audio/mp4': ['.m4a', '.aac'],
                'audio/ogg': ['.ogg']
            }
        }],
        multiple: true
    });

    const tracks = [];
    for (let i = 0; i < handles.length; i++) {
        const handle = handles[i];
        const file = await handle.getFile();
        const metadata = await extractAudioMetadata(file);

        tracks.push({
            id: Date.now() + i,
            title: metadata.title || file.name.replace(/\.[^.]+$/, ''),
            artist: metadata.artist || '未知艺术家',
            album: metadata.album || '未知专辑',
            duration: metadata.duration || 0,
            bpm: metadata.bpm || 120,
            cover: metadata.cover || null,
            localPath: file.name,
            watchPath: null,
            synced: false,
            toWatchSyncFormat() {
                return {
                    id: this.id,
                    title: this.title,
                    artist: this.artist,
                    album: this.album,
                    duration: this.duration,
                    bpm: this.bpm,
                    cover: this.cover || '',
                    src: this.watchPath || this.localPath
                };
            }
        });
    }

    return tracks;
}

function extractAudioMetadata(file) {
    return new Promise((resolve) => {
        const url = URL.createObjectURL(file);
        const audio = new Audio(url);
        const retriever = new MediaMetadataRetriever();

        audio.addEventListener('loadedmetadata', () => {
            retriever.setDataSource(url);
            const metadata = {
                title: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                duration: Math.floor(audio.duration),
                cover: null,
                bpm: null
            };

            // 尝试提取封面
            const picture = retriever.getEmbeddedPicture();
            if (picture) {
                const blob = new Blob([picture], { type: 'image/jpeg' });
                metadata.cover = URL.createObjectURL(blob);
            }

            URL.revokeObjectURL(url);
            resolve(metadata);
        });

        audio.addEventListener('error', () => {
            URL.revokeObjectURL(url);
            resolve({});
        });
    });
}

function generateMockTracks() {
    return [
        { id: 1, title: 'Summer Breeze', artist: 'Chillhop Music', album: 'Chillhop Essentials', duration: 210, bpm: 90, cover: null, localPath: null, watchPath: null, synced: true, toWatchSyncFormat() { return { id: this.id, title: this.title, artist: this.artist, album: this.album, duration: this.duration, bpm: this.bpm, cover: '', src: '' }; } },
        { id: 2, title: 'Neon Dreams', artist: 'Synthwave Collective', album: 'Retrowave', duration: 195, bpm: 120, cover: null, localPath: null, watchPath: null, synced: true, toWatchSyncFormat() { return { id: this.id, title: this.title, artist: this.artist, album: this.album, duration: this.duration, bpm: this.bpm, cover: '', src: '' }; } },
        { id: 3, title: 'Rainy Days', artist: 'Lo-fi Girl', album: 'Lo-fi Beats', duration: 240, bpm: 75, cover: null, localPath: null, watchPath: null, synced: true, toWatchSyncFormat() { return { id: this.id, title: this.title, artist: this.artist, album: this.album, duration: this.duration, bpm: this.bpm, cover: '', src: '' }; } },
        { id: 4, title: 'Electric Pulse', artist: 'EDM Producer', album: 'Festival Anthems', duration: 180, bpm: 128, cover: null, localPath: null, watchPath: null, synced: false, toWatchSyncFormat() { return { id: this.id, title: this.title, artist: this.artist, album: this.album, duration: this.duration, bpm: this.bpm, cover: '', src: '' }; } },
        { id: 5, title: 'Acoustic Morning', artist: 'Indie Folk', album: 'Coffee Shop Vibes', duration: 225, bpm: 85, cover: null, localPath: null, watchPath: null, synced: false, toWatchSyncFormat() { return { id: this.id, title: this.title, artist: this.artist, album: this.album, duration: this.duration, bpm: this.bpm, cover: '', src: '' }; } }
    ];
}

async function simulateSyncProgress() {
    const tracks = state.syncedTracks.filter(t => !t.synced);
    if (tracks.length === 0) {
        state.syncProgress = 100;
        updateSyncUI();
        return;
    }

    for (let i = 0; i < tracks.length; i++) {
        state.currentSyncTrack = tracks[i];
        state.syncProgress = Math.round(((i + 1) / tracks.length) * 100);
        updateSyncUI();

        // 发送单个曲目
        sendMessage({
            type: MESSAGE_TYPES.CURRENT_TRACK,
            track: tracks[i].toWatchSyncFormat(),
            autoPlay: false
        });

        // 模拟传输延迟
        await new Promise(r => setTimeout(r, 500 + Math.random() * 500));
    }

    state.syncProgress = 100;
    state.currentSyncTrack = null;
    updateSyncUI();
}

function requestTrackList() {
    if (!state.isConnected) return;
    sendMessage({ type: MESSAGE_TYPES.REQUEST_TRACK_LIST });
}

function disconnect() {
    if (state.bluetoothDevice && state.gattServer?.connected) {
        state.gattServer.disconnect();
    }
    cleanup().then(() => {
        state.isConnected = false;
        state.selectedDevice = null;
        state.discoveredDevices = [];
        state.syncedTracks = [];
        updateConnectionUI();
        updateSyncUI();
        renderTrackList();
        showToast('已断开连接', 'info');
    });
}

// ============ 配对码生成 ============
function generatePairingCode() {
    return Math.random().toString(36).substring(2, 8).toUpperCase();
}

// ============ PWA 支持 ============
let deferredPrompt;

window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    deferredPrompt = e;
    // 可以显示安装提示
    console.log('PWA 可安装');
});

async function installPWA() {
    if (deferredPrompt) {
        deferredPrompt.prompt();
        const { outcome } = await deferredPrompt.userChoice;
        if (outcome === 'accepted') {
            showToast('应用已安装到主屏幕', 'success');
        }
        deferredPrompt = null;
    }
}

// 注册 Service Worker
if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
        navigator.serviceWorker.register('sw.js').then(reg => {
            console.log('Service Worker 注册成功:', reg.scope);
        }).catch(err => {
            console.log('Service Worker 注册失败:', err);
        });
    });
}

// ============ 初始化 ============
document.addEventListener('DOMContentLoaded', () => {
    // 缓存 DOM 元素
    elements.scanBtn = $('#scanBtn');
    elements.syncBtn = $('#syncBtn');
    elements.refreshBtn = $('#refreshBtn');
    elements.disconnectBtn = $('#disconnectBtn');
    elements.deviceList = $('#deviceList');
    elements.emptyDevices = $('#emptyDevices');

    // 绑定事件
    $('#scanBtn').addEventListener('click', toggleScan);
    $('#syncBtn').addEventListener('click', startSync);
    $('#refreshBtn').addEventListener('click', requestTrackList);
    $('#disconnectBtn').addEventListener('click', disconnect);

    // 检查蓝牙支持
    if (!navigator.bluetooth) {
        showToast('当前浏览器不支持 Web Bluetooth，请使用 Chrome/Edge', 'error');
        $('#scanBtn').disabled = true;
        $('#scanBtnText').textContent = '不支持';
    }

    // 恢复之前的连接（如果有）
    // 实际应用中可以从 localStorage 恢复设备 ID

    updateConnectionUI();
    updateSyncUI();
    renderTrackList();
});

// 导出供 HTML onclick 使用
window.toggleScan = toggleScan;
window.startSync = startSync;
window.requestTrackList = requestTrackList;
window.disconnect = disconnect;
window.selectDevice = selectDevice;
window.connectSelectedDevice = connectSelectedDevice;
window.installPWA = installPWA;