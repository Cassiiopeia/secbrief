/*
 * 공지 쓰기·고치기 화면: 입력 > 미리보기(모달·상세, 밝게·어둡게) 반영, 칸 켜고 끄기, 이미지 미리보기·5MB 확인, 저장 확인 문구
 * 템플릿 admin/notice-edit.html, fragments/notice-form.html 의 data-notice-* 속성으로 찾음
 */
(function () {
    'use strict';

    // 버튼 종류 값 (서버 NoticeCallToActionKind + 없음)
    const CALL_TO_ACTION_NONE = 'NONE';
    const CALL_TO_ACTION_APP_ROUTE = 'APP_ROUTE';
    // 대상 플랫폼 이름 (서버 NoticeTargetPlatform)
    const PLATFORM_LABEL_BY_NAME = { ALL: '모든 사용자', IOS: 'iOS 사용자', ANDROID: 'Android 사용자' };

    document.addEventListener('DOMContentLoaded', () => {
        const form = document.querySelector('[data-notice-editor]');
        const preview = document.querySelector('[data-notice-preview]');
        if (!form || !preview) return;

        const input = name => form.querySelector('[data-notice-input="' + name + '"]');
        const previewAll = selector => preview.querySelectorAll(selector);
        const existingImagePath = preview.dataset.existingImagePath || '';
        // 새로 고른 이미지의 임시 주소 (바꾸면 이전 것은 놓아 줌)
        let pickedImageUrl = '';

        // ── 버튼·모달 칸 켜고 끄기 ──

        function applyFieldVisibility() {
            const callToActionKind = input('callToActionKind').value;
            form.querySelectorAll('[data-notice-call-to-action-field]').forEach(field => {
                field.hidden = callToActionKind === CALL_TO_ACTION_NONE;
            });
            const targetInput = input('callToActionTarget');
            const isAppRoute = callToActionKind === CALL_TO_ACTION_APP_ROUTE;
            targetInput.placeholder = isAppRoute ? '/alert-level' : 'https://';
            targetInput.type = isAppRoute ? 'text' : 'url';
            targetInput.required = callToActionKind !== CALL_TO_ACTION_NONE;
            if (isAppRoute) targetInput.setAttribute('list', 'noticeAppRouteChoices');
            else targetInput.removeAttribute('list');
            form.querySelector('[data-notice-target-label]').textContent = isAppRoute ? '열 앱 화면' : '열 웹 주소';
            const targetHelp = form.querySelector('[data-notice-target-help]');
            targetHelp.textContent = isAppRoute ? targetHelp.dataset.appRouteHelp : targetHelp.dataset.webUrlHelp;

            const isModalEnabled = input('isModalEnabled').checked;
            form.querySelectorAll('[data-notice-modal-field]').forEach(field => {
                field.classList.toggle('opacity-50', !isModalEnabled);
            });
        }

        // ── 이미지 ──

        function onImagePicked() {
            const imageInput = input('image');
            const errorElement = form.querySelector('[data-notice-image-error]');
            const pickedFile = imageInput.files && imageInput.files[0];
            const maximumBytes = Number(imageInput.dataset.maximumBytes);
            errorElement.hidden = true;
            if (pickedImageUrl) URL.revokeObjectURL(pickedImageUrl);
            pickedImageUrl = '';
            if (pickedFile && pickedFile.size > maximumBytes) {
                // 서버까지 보내지 않고 바로 안내 (큰 파일은 보안 토큰보다 먼저 버려짐)
                imageInput.value = '';
                errorElement.textContent = '이미지는 5MB 이하로 골라 주세요. (NOTICE_IMAGE_TOO_LARGE)';
                errorElement.hidden = false;
            } else if (pickedFile) {
                pickedImageUrl = URL.createObjectURL(pickedFile);
            }
            renderPreview();
        }

        // 보일 이미지: 새로 고른 것 > 빼기 안 한 지금 이미지 > 없음
        function currentPreviewImageUrl() {
            if (pickedImageUrl) return pickedImageUrl;
            const removeImageInput = input('removeImage');
            if (removeImageInput && removeImageInput.checked) return '';
            return existingImagePath;
        }

        // ── 미리보기 ──

        function renderPreview() {
            const title = input('title').value.trim() || '제목을 써 주세요';
            const body = input('body').value.replace(/\r\n?/g, '\n').trim() || '본문을 써 주세요';
            previewAll('[data-notice-preview-title]').forEach(element => { element.textContent = title; });
            previewAll('[data-notice-preview-body]').forEach(element => { element.textContent = body; });

            const imageUrl = currentPreviewImageUrl();
            const imageAltText = input('imageAltText').value.trim();
            previewAll('[data-notice-preview-image]').forEach(image => {
                image.hidden = !imageUrl;
                if (imageUrl) image.src = imageUrl;
                else image.removeAttribute('src');
                image.alt = imageAltText;
            });

            const callToActionKind = input('callToActionKind').value;
            const labelInput = input('callToActionLabel');
            const callToActionLabel = labelInput.value.trim() || labelInput.dataset.defaultLabel;
            previewAll('[data-notice-preview-call-to-action]').forEach(button => {
                button.hidden = callToActionKind === CALL_TO_ACTION_NONE;
                button.textContent = callToActionLabel;
            });

            const isModalEnabled = input('isModalEnabled').checked;
            const platformLabel = PLATFORM_LABEL_BY_NAME[input('targetPlatform').value] || PLATFORM_LABEL_BY_NAME.ALL;
            const scheduledPrefix = isScheduledStart() ? '예약: ' + input('displayStartsAt').value.replace('T', ' ') + '부터 보여요. ' : '';
            preview.querySelector('[data-notice-preview-summary]').textContent = scheduledPrefix + (isModalEnabled
                ? '모달 켜짐: 노출 기간 동안 앱을 여는 ' + platformLabel + '에게 보여요.'
                : '모달 꺼짐: 앱 알림함의 공지사항 칸에만 보여요.');
            updateConfirmMessage(isModalEnabled, platformLabel);
        }

        // 노출 시작이 지금보다 뒤인지 (예약: 앱 알림함·상세·모달 모두 그때부터)
        function isScheduledStart() {
            const startsAtText = input('displayStartsAt').value;
            return startsAtText !== '' && new Date(startsAtText).getTime() > Date.now();
        }

        // 저장 확인 문구: 예약이면 예약 안내, 아니면 기본 문구 + 모달이 켜졌으면 누가 보는지
        function updateConfirmMessage(isModalEnabled, platformLabel) {
            const isScheduled = isScheduledStart();
            const baseMessage = isScheduled
                ? (form.dataset.confirmMessageScheduled || '').replace('{start}', input('displayStartsAt').value.replace('T', ' '))
                : (form.dataset.confirmMessageBase || '');
            form.dataset.confirmMessage = isModalEnabled
                ? baseMessage + '\n모달을 켰어요: 노출 기간 동안 앱을 여는 ' + platformLabel + '에게 띄워요.'
                : baseMessage;
            // 예약 공지는 푸시를 함께 보내지 않음 (서버도 거부: 열면 아직 볼 수 없는 공지)
            const pushField = form.querySelector('[data-notice-push-field]');
            if (pushField) {
                const pushInput = pushField.querySelector('input[name="sendPush"]');
                pushInput.disabled = isScheduled;
                if (isScheduled) pushInput.checked = false;
                pushField.classList.toggle('opacity-50', isScheduled);
            }
        }

        function selectPreviewMode(mode) {
            previewAll('[data-notice-preview-panel]').forEach(panel => {
                panel.hidden = panel.dataset.noticePreviewPanel !== mode;
            });
            previewAll('[data-notice-preview-mode]').forEach(button => {
                const isSelected = button.dataset.noticePreviewMode === mode;
                button.classList.toggle('btn-active', isSelected);
                button.setAttribute('aria-pressed', String(isSelected));
            });
        }

        function selectPreviewTheme(theme) {
            preview.querySelector('[data-notice-preview-frame]').setAttribute('data-theme', theme);
            previewAll('[data-notice-preview-theme]').forEach(button => {
                const isSelected = button.dataset.noticePreviewTheme === theme;
                button.classList.toggle('btn-active', isSelected);
                button.setAttribute('aria-pressed', String(isSelected));
            });
        }

        form.addEventListener('input', () => { applyFieldVisibility(); renderPreview(); });
        form.addEventListener('change', event => {
            if (event.target === input('image')) onImagePicked();
            applyFieldVisibility();
            renderPreview();
        });
        preview.addEventListener('click', event => {
            const modeButton = event.target.closest('[data-notice-preview-mode]');
            if (modeButton) selectPreviewMode(modeButton.dataset.noticePreviewMode);
            const themeButton = event.target.closest('[data-notice-preview-theme]');
            if (themeButton) selectPreviewTheme(themeButton.dataset.noticePreviewTheme);
        });

        applyFieldVisibility();
        renderPreview();
    });
})();
