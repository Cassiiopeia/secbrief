/**
 * 알림 누름 보고 (#147): 번호마다 실행 1번에 1번, 응답 안 기다림, 실패 무시
 */
import { createNotificationOpenReporter } from '@/features/notifications/notification-open-reporter';

test('같은 번호는 1번만 보내고 다른 번호는 따로 보낸다', () => {
  const sendOpen = jest.fn().mockResolvedValue(undefined);
  const reportOpened = createNotificationOpenReporter(sendOpen);
  expect(reportOpened(7)).toBe(true);
  expect(reportOpened(7)).toBe(false);
  expect(reportOpened(8)).toBe(true);
  expect(sendOpen.mock.calls).toEqual([[7], [8]]);
});

test('응답을 기다리지 않는다 (끝나지 않는 요청이어도 곧바로 돌아옴)', () => {
  const sendOpen = jest.fn(() => new Promise<void>(() => undefined));
  expect(createNotificationOpenReporter(sendOpen)(1)).toBe(true);
});

test('서버 실패(404 등)는 조용히 넘기고 다시 보내지 않는다', async () => {
  const sendOpen = jest.fn().mockRejectedValue(new Error('HTTP_404'));
  const reportOpened = createNotificationOpenReporter(sendOpen);
  expect(reportOpened(3)).toBe(true);
  // 거부된 약속이 처리되지 않은 거부로 남지 않음
  await new Promise((resolve) => setImmediate(resolve));
  expect(reportOpened(3)).toBe(false);
  expect(sendOpen).toHaveBeenCalledTimes(1);
});
