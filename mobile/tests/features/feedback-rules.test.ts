/**
 * 의견 보내기 규칙 (#149): 입력 검증, 보관함(최대 5건·7일·10번·3번 뒤 사진 빼기), 다시 보낼 실패 종류, 서버 상한과 같은 값
 */
import * as fs from 'fs';
import * as path from 'path';

import type { PendingFeedback } from '@/data/models/feedback';
import { toFeedbackCategories, toPendingFeedbacks } from '@/data/models/feedback';
import { FEEDBACK_IMAGE_LONG_SIDE_PIXELS } from '@/data/sources/feedback-image-source';
import {
  MAXIMUM_FEEDBACK_IMAGE_COUNT,
  MAXIMUM_FEEDBACK_MESSAGE_LENGTH,
  checkFeedbackForm,
  toDiagnosticsPreviewLines,
  toErrorAttachmentNotice,
  toRemainingImageCount,
} from '@/features/feedback/feedback-form-view';
import {
  IMAGE_DROP_ATTEMPT_COUNT,
  MAXIMUM_PENDING_ATTEMPT_COUNT,
  MAXIMUM_PENDING_FEEDBACK_COUNT,
  isRetryableFeedbackFailure,
  toFailedAttempt,
  toImagesForAttempt,
  toLivePendingFeedbacks,
  toOutboxWithAdded,
} from '@/features/feedback/feedback-outbox-rules';

jest.mock('expo-image-manipulator', () => ({ SaveFormat: { JPEG: 'jpeg' }, manipulateAsync: jest.fn() }));
jest.mock('expo-image-picker', () => ({ launchImageLibraryAsync: jest.fn() }));

const NOW = new Date('2026-11-29T03:00:00.000Z');

function pendingFeedback(localId: string, overrides: Partial<PendingFeedback> = {}): PendingFeedback {
  return {
    localId,
    report: { message: localId, installationId: 'install-0001', app: { version: '0.10.1' }, device: { platform: 'IOS' } },
    images: [{ uri: `file:///${localId}.jpg`, width: 10, height: 10 }],
    attemptCount: 1,
    queuedAt: NOW.toISOString(),
    ...overrides,
  };
}

test('내용이 있어야 보내고, 이메일은 비우거나 모양이 맞아야 한다', () => {
  expect(checkFeedbackForm({ message: '  ', replyEmail: '', imageCount: 0 }).canSubmit).toBe(false);
  expect(checkFeedbackForm({ message: '버그가 있어요', replyEmail: '', imageCount: 0 }).canSubmit).toBe(true);
  const invalidEmailCheck = checkFeedbackForm({ message: '버그', replyEmail: 'name@', imageCount: 0 });
  expect(invalidEmailCheck.canSubmit).toBe(false);
  expect(invalidEmailCheck.replyEmailErrorText).toBeDefined();
  expect(checkFeedbackForm({ message: 'x'.repeat(MAXIMUM_FEEDBACK_MESSAGE_LENGTH + 1), replyEmail: '', imageCount: 0 }).messageErrorText).toBeDefined();
  expect(toRemainingImageCount(2)).toBe(1);
  expect(toRemainingImageCount(5)).toBe(0);
});

test('보관함은 5건까지, 넘치면 오래된 것부터 버린다', () => {
  let outbox: PendingFeedback[] = [];
  for (let index = 0; index < 7; index++) outbox = toOutboxWithAdded(outbox, pendingFeedback(`p${index}`));
  expect(outbox.map((item) => item.localId)).toEqual(['p2', 'p3', 'p4', 'p5', 'p6']);
  expect(outbox).toHaveLength(MAXIMUM_PENDING_FEEDBACK_COUNT);
});

test('7일 지났거나 10번 실패한 항목은 버리고, 3번 실패한 뒤로는 사진 없이 보낸다', () => {
  const eightDaysAgo = new Date(NOW.getTime() - 8 * 24 * 60 * 60 * 1000).toISOString();
  const live = toLivePendingFeedbacks(
    [pendingFeedback('fresh'), pendingFeedback('old', { queuedAt: eightDaysAgo }), pendingFeedback('tired', { attemptCount: MAXIMUM_PENDING_ATTEMPT_COUNT })],
    NOW,
  );
  expect(live.map((item) => item.localId)).toEqual(['fresh']);
  expect(toImagesForAttempt(pendingFeedback('a'))).toHaveLength(1);
  expect(toImagesForAttempt(pendingFeedback('b', { attemptCount: IMAGE_DROP_ATTEMPT_COUNT }))).toEqual([]);
  expect(toFailedAttempt(pendingFeedback('c')).attemptCount).toBe(2);
});

test('연결·시간 초과·서버 오류·속도 제한만 다시 보내고 입력 거부는 다시 보내지 않는다', () => {
  ['APP_NETWORK', 'APP_TIMEOUT', 'HTTP_502', 'INTERNAL_SERVER_ERROR', 'FEEDBACK_RATE_LIMITED'].forEach((errorCode) =>
    expect(isRetryableFeedbackFailure(errorCode)).toBe(true),
  );
  ['FEEDBACK_MESSAGE_LENGTH', 'FEEDBACK_IMAGE_INVALID', 'HTTP_413', 'FEEDBACK_UPLOAD_TOO_LARGE'].forEach((errorCode) =>
    expect(isRetryableFeedbackFailure(errorCode)).toBe(false),
  );
});

test('서버 응답·저장값을 너그럽게 읽는다 (모양이 틀린 항목은 뺌)', () => {
  expect(toFeedbackCategories([{ code: 'bug', name: '버그 제보', isBugReport: true }, { code: 1 }, 'x'])).toEqual([
    { code: 'bug', name: '버그 제보', description: '', isBugReport: true },
  ]);
  expect(toFeedbackCategories(undefined)).toEqual([]);
  expect(toPendingFeedbacks([pendingFeedback('ok'), { localId: 'broken' }])).toHaveLength(1);
});

test('앱 상한은 서버 원본과 같다 (글 2000자, 사진 3장, 긴 변 1600px)', () => {
  const serverRoot = path.join(__dirname, '../../../server');
  const policySource = fs.readFileSync(
    path.join(serverRoot, 'SB-Application/src/main/java/kr/suhsaechan/secbrief/application/feedback/FeedbackSubmissionPolicy.java'),
    'utf-8',
  );
  const applicationYaml = fs.readFileSync(path.join(serverRoot, 'SB-Web/src/main/resources/application.yml'), 'utf-8');
  expect(policySource).toContain(`MAXIMUM_MESSAGE_LENGTH = ${MAXIMUM_FEEDBACK_MESSAGE_LENGTH};`);
  expect(policySource).toContain(`MAXIMUM_IMAGE_COUNT = ${MAXIMUM_FEEDBACK_IMAGE_COUNT};`);
  expect(applicationYaml).toContain(`image-long-side-pixels: ${FEEDBACK_IMAGE_LONG_SIDE_PIXELS}`);
});

test('펼쳐 보기는 권한·연결 종류를 화면 이름으로 보여 준다', () => {
  const previewLines = toDiagnosticsPreviewLines({
    schemaVersion: 1,
    collectedAt: NOW.toISOString(),
    app: { version: '0.11.0', buildNumber: '24', isDevelopmentBuild: false },
    device: { platform: 'ANDROID', osVersion: '16', model: 'Pixel 9', screenWidthPoints: 412, screenHeightPoints: 915, pixelRatio: 2.6 },
    locale: { languageTag: 'ko-KR', timeZone: 'Asia/Seoul' },
    accessibility: { fontScale: 1.3, colorScheme: 'dark', isReduceMotionEnabled: true },
    network: { type: 'WIFI', isConnected: true },
    notifications: { permissionStatus: 'denied', enabledAlertCategoryCount: 2, interestCount: 3, isQuietHoursEnabled: true, deliveryMode: 'DIGEST' },
    breadcrumbs: [],
    apiCalls: [],
    logs: [],
    jsErrors: [],
  });
  const valueByLabel = Object.fromEntries(previewLines.map((previewLine) => [previewLine.label, previewLine.value]));
  expect(valueByLabel['앱']).toBe('0.11.0 (24)');
  expect(valueByLabel['네트워크']).toBe('와이파이');
  expect(valueByLabel['알림 설정']).toContain('권한 거부');
  expect(valueByLabel['화면 설정']).toBe('글자 1.3배 · 어둡게 · 동작 줄이기');
});

test('오류 안내는 영어 코드·경로 뒤에 조사를 붙이지 않고 홈 경로는 홈으로 쓴다 (#162)', () => {
  expect(toErrorAttachmentNotice('INTERNAL_SERVER_ERROR', '/')).toBe('이 오류 정보를 함께 보내요 · INTERNAL_SERVER_ERROR · 화면 홈');
  expect(toErrorAttachmentNotice('APP_TIMEOUT', '/articles/1134')).toBe('이 오류 정보를 함께 보내요 · APP_TIMEOUT · 화면 /articles/1134');
  expect(toErrorAttachmentNotice('APP_NETWORK')).toBe('이 오류 정보를 함께 보내요 · APP_NETWORK');
});
