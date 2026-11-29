/*
 * 운영자 알림 서비스 워커 (#167): 서버가 보낸 웹 알림 > 브라우저 알림 띄우기, 누르면 관리자 화면 열기
 * 알림 내용(JSON): title, body, url(관리자 경로), tag(같은 tag 는 이전 알림 칸을 바꿈)
 * 범위 /admin/ (서버가 Service-Worker-Allowed 를 붙여 줌, AdminOperatorAlertWorkerController)
 */
'use strict';

const DEFAULT_TITLE = '시큐브리프 운영 알림';
const DEFAULT_OPEN_PATH = '/admin/health';

// 받은 내용 > 알림 (읽지 못하면 기본 제목만)
self.addEventListener('push', event => {
    let payload = {};
    try {
        payload = event.data ? event.data.json() : {};
    } catch (ignored) {
        payload = {};
    }
    event.waitUntil(self.registration.showNotification(payload.title || DEFAULT_TITLE, {
        body: payload.body || '',
        tag: payload.tag,
        renotify: Boolean(payload.tag),
        data: { url: payload.url || DEFAULT_OPEN_PATH }
    }));
});

// 누르면: 열린 관리자 탭이 있으면 그 탭을 옮김, 없으면 새 탭 (같은 사이트 경로만)
self.addEventListener('notificationclick', event => {
    event.notification.close();
    const requestedPath = (event.notification.data && event.notification.data.url) || DEFAULT_OPEN_PATH;
    const openUrl = new URL(requestedPath.startsWith('/') ? requestedPath : DEFAULT_OPEN_PATH, self.location.origin).href;
    event.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(windowClients => {
        const adminClient = windowClients.find(client => new URL(client.url).pathname.startsWith('/admin'));
        if (adminClient) {
            return adminClient.navigate(openUrl).then(client => (client || adminClient).focus());
        }
        return self.clients.openWindow(openUrl);
    }));
});
