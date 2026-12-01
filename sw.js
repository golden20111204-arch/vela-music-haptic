/**
 * Service Worker - 触觉音乐同步 PWA 离线支持
 */

const CACHE_NAME = 'haptic-music-sync-v1';
const STATIC_ASSETS = [
    '/',
    '/index.html',
    '/app.js',
    '/manifest.json',
    '/icon.svg',
    '/icon-192.png',
    '/icon-512.png'
];

// 安装事件 - 预缓存静态资源
self.addEventListener('install', (event) => {
    event.waitUntil(
        caches.open(CACHE_NAME)
            .then((cache) => {
                console.log('[SW] 缓存静态资源');
                return cache.addAll(STATIC_ASSETS.map(url => new Request(url, { cache: 'reload' })));
            })
            .then(() => self.skipWaiting())
    );
});

// 激活事件 - 清理旧缓存
self.addEventListener('activate', (event) => {
    event.waitUntil(
        caches.keys()
            .then((cacheNames) => {
                return Promise.all(
                    cacheNames
                        .filter((name) => name !== CACHE_NAME)
                        .map((name) => caches.delete(name))
                );
            })
            .then(() => self.clients.claim())
    );
});

// 拦截请求 - 网络优先，回退到缓存
self.addEventListener('fetch', (event) => {
    const { request } = event;
    const url = new URL(request.url);

    // 只处理同源请求
    if (url.origin !== location.origin) {
        return;
    }

    // 导航请求：网络优先
    if (request.mode === 'navigate') {
        event.respondWith(
            fetch(request)
                .then((response) => {
                    // 缓存成功的响应
                    if (response.ok) {
                        const responseClone = response.clone();
                        caches.open(CACHE_NAME).then((cache) => {
                            cache.put(request, responseClone);
                        });
                    }
                    return response;
                })
                .catch(() => {
                    // 离线时返回缓存的 index.html
                    return caches.match('/index.html');
                })
        );
        return;
    }

    // 静态资源：缓存优先
    if (STATIC_ASSETS.some(asset => url.pathname.endsWith(asset.replace('/', '')))) {
        event.respondWith(
            caches.match(request)
                .then((cachedResponse) => {
                    if (cachedResponse) {
                        return cachedResponse;
                    }
                    return fetch(request).then((response) => {
                        if (response.ok) {
                            const responseClone = response.clone();
                            caches.open(CACHE_NAME).then((cache) => {
                                cache.put(request, responseClone);
                            });
                        }
                        return response;
                    });
                })
        );
        return;
    }

    // 其他请求：网络优先
    event.respondWith(
        fetch(request)
            .catch(() => caches.match(request))
    );
});

// 后台同步（如果支持）
self.addEventListener('sync', (event) => {
    if (event.tag === 'sync-music') {
        event.waitUntil(syncMusicData());
    }
});

async function syncMusicData() {
    // 这里可以实现后台同步逻辑
    console.log('[SW] 后台同步音乐数据');
    const clients = await self.clients.matchAll();
    clients.forEach(client => {
        client.postMessage({ type: 'BACKGROUND_SYNC' });
    });
}

// 推送通知（如果需要）
self.addEventListener('push', (event) => {
    if (!event.data) return;

    const data = event.data.json();
    const options = {
        body: data.body || '有新的同步任务',
        icon: '/icon-192.png',
        badge: '/icon-72.png',
        vibrate: [200, 100, 200],
        tag: 'haptic-music-sync',
        renotify: true,
        actions: [
            { action: 'open', title: '打开应用' },
            { action: 'sync', title: '开始同步' }
        ],
        data: { url: data.url || '/' }
    };

    event.waitUntil(
        self.registration.showNotification(data.title || '触觉音乐同步', options)
    );
});

// 通知点击处理
self.addEventListener('notificationclick', (event) => {
    event.notification.close();

    if (event.action === 'sync') {
        // 发送同步命令给打开的客户端
        event.waitUntil(
            self.clients.matchAll({ type: 'window' }).then(clients => {
                clients.forEach(client => {
                    client.postMessage({ type: 'START_SYNC' });
                });
                if (clients.length === 0) {
                    self.clients.openWindow('/?action=sync');
                }
            })
        );
    } else {
        event.waitUntil(
            self.clients.matchAll({ type: 'window' }).then(clients => {
                if (clients.length > 0) {
                    clients[0].focus();
                } else {
                    self.clients.openWindow('/');
                }
            })
        );
    }
});

// 消息通道
self.addEventListener('message', (event) => {
    if (event.data === 'skipWaiting') {
        self.skipWaiting();
    }
});