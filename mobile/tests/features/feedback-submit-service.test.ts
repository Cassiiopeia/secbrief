/**
 * 제보 보내기·보관함 (#149): 보내면 제보 번호, 연결 실패는 보관, 입력 거부는 보관하지 않고 알림, 다시 보내기 (서버·저장소는 가짜)
 */
import { AppFailure } from '@/core/error/app-failure';
import type { PendingFeedback } from '@/data/models/feedback';
import { flushPendingFeedbacks, sendOrQueueFeedback } from '@/features/feedback/feedback-submit-service';

const mockSubmitFeedback = jest.fn();
let mockStoredOutbox: PendingFeedback[] = [];

jest.mock('@/data/sources/feedback-source', () => ({ submitFeedback: (...args: unknown[]) => mockSubmitFeedback(...args) }));
jest.mock('@/data/sources/feedback-outbox-storage', () => ({
  readOrCreateInstallationId: async () => 'install-0001-test',
  readPendingFeedbacks: async () => mockStoredOutbox,
  savePendingFeedbacks: async (pendingFeedbacks: PendingFeedback[]) => {
    mockStoredOutbox = pendingFeedbacks;
  },
}));
jest.mock('@/data/sources/device-diagnostics-source', () => ({
  collectFeedbackDiagnostics: async () => ({ schemaVersion: 1, device: { model: 'Pixel 9' } }),
  toFeedbackPlatform: () => 'ANDROID',
  toOsVersion: () => '16',
}));

const DRAFT = { message: ' 상세가 안 열려요 ', replyEmail: '', errorCode: 'APP_TIMEOUT', screenPath: '/articles/1', images: [], shouldIncludeDiagnostics: true };

beforeEach(() => {
  mockSubmitFeedback.mockReset();
  mockStoredOutbox = [];
});

test('보내면 제보 번호를 돌려주고 진단·기기 모델을 함께 싣는다', async () => {
  mockSubmitFeedback.mockResolvedValueOnce({ feedbackId: 42, storedImageCount: 0 });
  await expect(sendOrQueueFeedback(DRAFT)).resolves.toEqual({ kind: 'sent', feedbackId: 42 });
  const [report] = mockSubmitFeedback.mock.calls[0];
  expect(report).toMatchObject({ message: '상세가 안 열려요', installationId: 'install-0001-test', errorCode: 'APP_TIMEOUT', device: { platform: 'ANDROID', model: 'Pixel 9' } });
  expect(report.replyEmail).toBeUndefined();
  expect(report.diagnostics.schemaVersion).toBe(1);
});

test('진단을 끄면 진단 묶음과 모델을 보내지 않는다', async () => {
  mockSubmitFeedback.mockResolvedValueOnce({ feedbackId: 43, storedImageCount: 0 });
  await sendOrQueueFeedback({ ...DRAFT, shouldIncludeDiagnostics: false });
  const [report] = mockSubmitFeedback.mock.calls[0];
  expect(report.diagnostics).toBeUndefined();
  expect(report.device.model).toBeUndefined();
});

test('연결 실패는 보관함에 넣고, 입력 거부는 보관하지 않고 그대로 알린다', async () => {
  mockSubmitFeedback.mockRejectedValueOnce(new AppFailure('APP_NETWORK', '인터넷 연결을 확인해 주세요.'));
  await expect(sendOrQueueFeedback(DRAFT)).resolves.toEqual({ kind: 'queued' });
  expect(mockStoredOutbox).toHaveLength(1);

  mockSubmitFeedback.mockRejectedValueOnce(new AppFailure('FEEDBACK_MESSAGE_LENGTH', '내용은 1자에서 2000자 사이로 써 주세요.'));
  await expect(sendOrQueueFeedback(DRAFT)).rejects.toMatchObject({ errorCode: 'FEEDBACK_MESSAGE_LENGTH' });
  expect(mockStoredOutbox).toHaveLength(1);
});

test('다시 보내기: 보낸 것은 빼고, 또 실패하면 시도 횟수를 늘려 남기고, 거부되면 버린다', async () => {
  const queuedAt = new Date().toISOString();
  mockStoredOutbox = ['sent', 'retry', 'rejected'].map((localId) => ({
    localId,
    report: { message: localId, installationId: 'install-0001-test', app: { version: '0.10.1' }, device: { platform: 'IOS' } },
    images: [],
    attemptCount: 1,
    queuedAt,
  }));
  mockSubmitFeedback
    .mockResolvedValueOnce({ feedbackId: 1, storedImageCount: 0 })
    .mockRejectedValueOnce(new AppFailure('APP_TIMEOUT', '응답이 늦어요.'))
    .mockRejectedValueOnce(new AppFailure('FEEDBACK_CATEGORY_NOT_FOUND', '없는 종류예요.'));

  await expect(flushPendingFeedbacks()).resolves.toBe(1);
  expect(mockStoredOutbox).toEqual([expect.objectContaining({ localId: 'retry', attemptCount: 2 })]);
});
