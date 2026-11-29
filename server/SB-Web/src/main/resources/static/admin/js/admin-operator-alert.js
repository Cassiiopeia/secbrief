/*
 * 운영자 알림 기기 등록 (#167): [data-operator-alert] 카드
 * 흐름: 지원 확인 > 서비스 워커 등록 > 이미 구독했으면 표에 「이 브라우저」 표시
 *       버튼 > 알림 권한 > 서버 공개키 > 구독(키가 바뀌었으면 다시) > 서버 등록 > 새로 고침
 * 카드 속성: data-key-url, data-register-url, data-worker-url, data-worker-scope
 * 표 행 data-endpoint-fingerprint = 구독 주소 SHA-256 16진 앞 16자 (서버 OperatorAlertSubscriptionService 와 같은 계산)
 */
(function () {
    'use strict';

    const ENDPOINT_FINGERPRINT_LENGTH = 16;
    // 화면 에러 코드 (서버 응답이 아닌 브라우저 쪽 실패)
    const ERROR_CODE_UNSUPPORTED = 'OPERATOR_ALERT_BROWSER_UNSUPPORTED';
    const ERROR_CODE_PERMISSION_DENIED = 'OPERATOR_ALERT_PERMISSION_DENIED';
    const ERROR_CODE_SUBSCRIBE_FAILED = 'OPERATOR_ALERT_SUBSCRIBE_FAILED';

    function isPushSupported() {
        return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window && window.isSecureContext;
    }

    function setStatus(card, message, tone) {
        const status = card.querySelector('[data-operator-alert-status]');
        if (!status) return;
        status.textContent = message;
        status.classList.toggle('text-error', tone === 'error');
        status.classList.toggle('text-success', tone === 'success');
    }

    // base64url > Uint8Array (구독의 applicationServerKey)
    function toBytes(base64Url) {
        const padded = (base64Url + '='.repeat((4 - base64Url.length % 4) % 4)).replace(/-/g, '+').replace(/_/g, '/');
        return Uint8Array.from(atob(padded), character => character.charCodeAt(0));
    }

    function toBase64Url(arrayBuffer) {
        const binary = String.fromCharCode(...new Uint8Array(arrayBuffer));
        return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
    }

    async function toEndpointFingerprint(endpoint) {
        const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(endpoint));
        return Array.from(new Uint8Array(digest)).map(value => value.toString(16).padStart(2, '0')).join('')
            .substring(0, ENDPOINT_FINGERPRINT_LENGTH);
    }

    // 기기 이름 "브라우저 · 운영체제" (브라우저 정보 원문은 보내지 않음)
    function toDeviceLabel() {
        const userAgent = navigator.userAgent;
        const browser = /Edg\//.test(userAgent) ? 'Edge'
            : /Firefox\//.test(userAgent) ? 'Firefox'
                : /Chrome\//.test(userAgent) ? 'Chrome'
                    : /Safari\//.test(userAgent) ? 'Safari' : '브라우저';
        const operatingSystem = /iPhone|iPad/.test(userAgent) ? 'iOS'
            : /Android/.test(userAgent) ? 'Android'
                : /Mac OS X/.test(userAgent) ? 'macOS'
                    : /Windows/.test(userAgent) ? 'Windows'
                        : /Linux/.test(userAgent) ? 'Linux' : '기타';
        return browser + ' · ' + operatingSystem;
    }

    async function markCurrentDevice(card, subscription) {
        if (!subscription) return false;
        const fingerprint = await toEndpointFingerprint(subscription.endpoint);
        const row = card.querySelector('[data-endpoint-fingerprint="' + fingerprint + '"]');
        if (!row) return false;
        row.querySelector('[data-current-device-badge]')?.classList.remove('hidden');
        return true;
    }

    // 구독: 기존 구독의 서버 키가 다르면 해지 후 다시 (서버 키를 새로 만든 경우)
    async function subscribe(registration, serverPublicKey) {
        const applicationServerKey = toBytes(serverPublicKey);
        const existing = await registration.pushManager.getSubscription();
        if (existing) {
            const existingKey = existing.options && existing.options.applicationServerKey;
            if (existingKey && toBase64Url(existingKey) === serverPublicKey) return existing;
            await existing.unsubscribe();
        }
        return registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey });
    }

    async function register(card, registration, button) {
        button.disabled = true;
        try {
            const permission = await Notification.requestPermission();
            if (permission !== 'granted') {
                setStatus(card, '알림 권한을 허용하지 않아 등록하지 못했어요. 브라우저 주소창의 사이트 설정에서 알림을 허용해 주세요. ('
                    + ERROR_CODE_PERMISSION_DENIED + ')', 'error');
                return;
            }
            const keyResponse = await window.AdminUi.request(card.dataset.keyUrl);
            let subscription;
            try {
                subscription = await subscribe(registration, keyResponse.data.publicKey);
            } catch (subscribeError) {
                setStatus(card, '브라우저가 알림 구독을 만들지 못했어요. 잠시 뒤 다시 해 주세요. (' + ERROR_CODE_SUBSCRIBE_FAILED + ')', 'error');
                return;
            }
            const subscriptionJson = subscription.toJSON();
            await window.AdminUi.request(card.dataset.registerUrl, {
                method: 'POST',
                body: {
                    endpoint: subscriptionJson.endpoint,
                    p256dhKey: subscriptionJson.keys && subscriptionJson.keys.p256dh,
                    authSecret: subscriptionJson.keys && subscriptionJson.keys.auth,
                    deviceLabel: toDeviceLabel()
                }
            });
            window.AdminUi.toast('이 브라우저로 운영자 알림을 받아요');
            window.location.reload();
        } catch (error) {
            window.AdminUi.showError(error, '기기를 등록하지 못했어요.');
        } finally {
            button.disabled = false;
        }
    }

    async function initialize(card) {
        const button = card.querySelector('[data-operator-alert-register]');
        if (!isPushSupported()) {
            button.disabled = true;
            setStatus(card, '이 브라우저는 웹 알림을 지원하지 않아요. iPhone·iPad 는 Safari 에서 홈 화면에 추가한 뒤 열어 주세요. ('
                + ERROR_CODE_UNSUPPORTED + ')', 'error');
            return;
        }
        let registration;
        try {
            registration = await navigator.serviceWorker.register(card.dataset.workerUrl, { scope: card.dataset.workerScope });
            await navigator.serviceWorker.ready;
        } catch (error) {
            button.disabled = true;
            setStatus(card, '알림 준비 파일을 불러오지 못했어요. 새로 고친 뒤 다시 해 주세요. (' + ERROR_CODE_SUBSCRIBE_FAILED + ')', 'error');
            return;
        }
        const isRegistered = await markCurrentDevice(card, await registration.pushManager.getSubscription());
        if (isRegistered) {
            setStatus(card, '이 브라우저는 등록돼 있어요. 키가 바뀌었으면 「이 브라우저로 받기」를 다시 눌러 주세요.', 'success');
        } else if (Notification.permission === 'denied') {
            setStatus(card, '이 브라우저에서 알림을 막아 두었어요. 사이트 설정에서 알림을 허용한 뒤 등록해 주세요.', 'error');
        }
        button.addEventListener('click', () => register(card, registration, button));
    }

    document.addEventListener('DOMContentLoaded', () => {
        document.querySelectorAll('[data-operator-alert]').forEach(initialize);
    });
})();
