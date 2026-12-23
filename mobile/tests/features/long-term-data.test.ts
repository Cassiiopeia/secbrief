/**
 * 장기 사용에서 이용자 데이터가 뒤집히거나 사라지던 문제의 재발 방지 (#370·#371·#375·#376). 앱 코드를 그대로 부르고 네트워크·네이티브만 가짜
 */
import AsyncStorage from '@react-native-async-storage/async-storage';
import { QueryClient } from '@tanstack/react-query';

import { toAccountState } from '@/data/mappers/account-mapper';
import { answerDeviceStateMerge, postAccountReadArticles } from '@/data/sources/account-source';
import { readReadArticleIds, saveReadArticleIds } from '@/data/sources/read-article-storage';
import { saveStoredPaperDigestSettings } from '@/data/sources/paper-digest-storage';
import * as savedSource from '@/data/sources/saved-article-source';
import * as feedbackSource from '@/data/sources/feedback-source';
import { overwriteDeviceCopy } from '@/features/account/account-device-copy';
import { toReadArticleIdsWith } from '@/features/articles/read-article-ids';
import { flushPendingFeedbacks, sendOrQueueFeedback } from '@/features/feedback/feedback-submit-service';
import { saveArticle } from '@/features/saved-articles/saved-article-service';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY } from '@/features/saved-articles/saved-article-query-keys';
import { syncPushRegistrationOnLaunch } from '@/features/notifications/push-registration-service';
import { toRecentArticleIds } from '@/features/profile/profile-view';
import { AppFailure, NETWORK_ERROR_CODE } from '@/core/error/app-failure';

jest.mock('@react-native-async-storage/async-storage', () =>
  jest.requireActual('@react-native-async-storage/async-storage/jest/async-storage-mock'),
);
jest.mock('@/design', () => ({ showSbToast: jest.fn(), playSbHaptic: jest.fn() }));
jest.mock('@/data/sources/device-notification-client', () => ({
  ensureUrgentAlertChannel: jest.fn(async () => undefined),
  fetchExpoPushToken: jest.fn(async () => 'ExponentPushToken[new-token]'),
  getPushPlatform: () => 'ANDROID',
  getPushUnavailableReason: () => undefined,
  isPushPermissionGranted: jest.fn(async () => true),
  requestPushPermission: jest.fn(async () => true),
}));
jest.mock('@/data/sources/push-unlink-key-storage', () => ({
  readCurrentPushUnlinkKey: async () => undefined,
  saveCurrentPushUnlinkKey: async () => undefined,
  readPendingPushUnlinkKeys: async () => [],
  savePendingPushUnlinkKeys: async () => undefined,
}));
jest.mock('@/data/sources/feedback-source', () => ({ submitFeedback: jest.fn() }));
jest.mock('@/data/sources/device-diagnostics-source', () => ({
  collectFeedbackDiagnostics: jest.fn(),
  toFeedbackPlatform: () => 'ANDROID',
  toOsVersion: () => '16',
}));

jest.mock('@/data/sources/usage-event-source', () => ({ sendUsageEvent: jest.fn() }));
jest.mock('@/data/sources/saved-article-source', () => ({ saveAccountSavedArticle: jest.fn(), deleteAccountSavedArticle: jest.fn(), fetchAccountSavedArticles: jest.fn() }));

beforeEach(async () => {
  await AsyncStorage.clear();
});

// 서버 계정 상태의 readArticleIds 는 최근 읽은 것이 앞 (AccountReadArticleRepository.findRecentArticleIds: read_at desc)
const serverNewestFirst = (newestId: number, count: number) => Array.from({ length: count }, (_, index) => newestId - index);

test('읽음 순서: 동기화·로그인 합치기·읽음 전송 모두 서버는 최근 먼저, 기기는 최근이 뒤 (#370)', async () => {
  // 이전 버전이 뒤집어 저장한 기기도 다음 동기화에서 바로잡힘
  await saveReadArticleIds(['103', '102', '101']);
  await overwriteDeviceCopy(new QueryClient(), toAccountState({ readArticleIds: [103, 102, 101] }));
  expect(toRecentArticleIds(await readReadArticleIds())).toEqual(['103', '102', '101']);
  // 500건 사용자: 동기화 뒤 새 글을 읽어도 방금 전에 읽은 글의 읽음 표시가 남음
  await overwriteDeviceCopy(new QueryClient(), toAccountState({ readArticleIds: serverNewestFirst(1500, 500) }));
  const afterRead = toReadArticleIdsWith(await readReadArticleIds(), '1501');
  expect(afterRead).toContain('1500'); // 직전에 읽은 글

  // 로그인 합치기·읽음 전송: 최근 것 먼저
  const bodies: { readArticleIds: number[] }[] = [];
  globalThis.fetch = jest.fn(async (_url: unknown, init?: RequestInit) => {
    bodies.push(JSON.parse(String(init?.body)));
    return { ok: true, status: 200, text: async () => JSON.stringify({ data: {} }) } as Response;
  }) as unknown as typeof fetch;
  // 기기 저장 순서: 101 먼저 읽고 103 이 가장 최근
  await answerDeviceStateMerge({
    interests: { productCodes: [], fieldCodes: [], ecosystemCodes: [] },
    digest: { deliveryMode: 'DIGEST', digestTime: '08:00' },
    savedArticles: [],
    readArticleIds: ['101', '102', '103'],
  });
  expect(bodies[0].readArticleIds).toEqual([103, 102, 101]);
  await postAccountReadArticles(['101', '102', '103']);
  expect((bodies[1] as unknown as { articleIds: number[] }).articleIds).toEqual([103, 102, 101]);
});

test('논문 묶음만 켠 기기: 앱 시작 때 바뀐 토큰에 논문 구독부터 다시 등록 (#371)', async () => {
  const requests: string[] = [];
  globalThis.fetch = jest.fn(async (url: unknown, init?: RequestInit) => {
    requests.push(`${init?.method ?? 'GET'} ${String(url)}`);
    return { ok: true, status: 200, text: async () => JSON.stringify({ data: { enabledAlertCategories: [], cadence: 'WEEKLY', topicCodes: [], dayOfWeek: 'MONDAY', deliveryTime: '09:00' } }) } as Response;
  }) as unknown as typeof fetch;
  await saveStoredPaperDigestSettings({ cadence: 'WEEKLY', topicCodes: [], dayOfWeek: 'MONDAY', deliveryTime: '09:00' });
  await syncPushRegistrationOnLaunch();
  // 논문 구독이 먼저여야 서버가 새 토큰의 기기 행을 남김
  const deviceRequests = requests.filter((request) => request.includes('/api/v1/push-devices'));
  expect(deviceRequests.map((request) => request.replace(/^PUT .*\/api/, '/api'))).toEqual(['/api/v1/push-devices/paper-digest', '/api/v1/push-devices']);
});

test('보관함 다시 보내는 중에 새로 보관한 제보가 사라지지 않음 (#375)', async () => {
  const submit = jest.mocked(feedbackSource.submitFeedback);
  const offline = new AppFailure(NETWORK_ERROR_CODE, 'offline');
  const draft = (message: string) => ({ message, replyEmail: '', images: [], shouldIncludeDiagnostics: false });
  submit.mockRejectedValueOnce(offline);
  await sendOrQueueFeedback(draft('첫 번째'));
  // 다시 보내기: 느린 망에서 응답 대기
  let finishRetry: () => void = () => undefined;
  submit.mockImplementationOnce(() => new Promise((resolve) => (finishRetry = () => resolve({ feedbackId: 1, storedImageCount: 0 }))));
  const flush = flushPendingFeedbacks();
  for (let turn = 0; turn < 20; turn++) await Promise.resolve();
  // 그 사이 사용자가 두 번째 제보 > 실패 > "연결되면 보낼게요" 로 보관
  submit.mockRejectedValueOnce(offline);
  await expect(sendOrQueueFeedback(draft('두 번째'))).resolves.toEqual({ kind: 'queued' });
  finishRetry();
  await flush;
  const outbox = JSON.parse((await AsyncStorage.getItem('secbrief.feedbackOutbox')) ?? '[]');
  expect(outbox.map((pending: { report: { message: string } }) => pending.report.message)).toEqual(['두 번째']);
});

test('느린 망에서 두 건 저장이 모두 실패하면 저장 목록은 비어 있고, 한 건만 실패하면 성공한 글은 남음 (#376)', async () => {
  const rejects: (() => void)[] = [];
  jest.mocked(savedSource.saveAccountSavedArticle).mockImplementation(
    () => new Promise((_resolve, reject) => rejects.push(() => reject(new AppFailure(NETWORK_ERROR_CODE, 'offline')))),
  );
  const queryClient = new QueryClient();
  queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, []);
  const first = saveArticle(queryClient, '1');
  for (let turn = 0; turn < 10; turn++) await Promise.resolve();
  const second = saveArticle(queryClient, '2');
  for (let turn = 0; turn < 10; turn++) await Promise.resolve();
  rejects.forEach((reject) => reject());
  await Promise.all([first, second]);
  expect(queryClient.getQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY)).toEqual([]);
  // 1건째 실패 · 2건째 성공: 성공분만 남음
  rejects.length = 0;
  const settlers: { resolve: () => void; reject: () => void }[] = [];
  jest.mocked(savedSource.saveAccountSavedArticle).mockImplementation(
    () => new Promise((resolve, reject) => settlers.push({ resolve: () => resolve(), reject: () => reject(new AppFailure(NETWORK_ERROR_CODE, 'offline')) })),
  );
  const failing = saveArticle(queryClient, '1');
  const succeeding = saveArticle(queryClient, '2');
  for (let turn = 0; turn < 20; turn++) await Promise.resolve();
  settlers[0].reject();
  settlers[1].resolve();
  await Promise.all([failing, succeeding]);
  expect(queryClient.getQueryData<{ articleId: string }[]>(SAVED_ARTICLE_ENTRIES_QUERY_KEY)?.map((entry) => entry.articleId)).toEqual(['2']);
  queryClient.clear();
});
