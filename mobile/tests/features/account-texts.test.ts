/**
 * 계정 문구: 장기 미사용 정리 취소 안내 (#299, 알림 막대 한 줄에 들어가는 길이)
 */
import { ACCOUNT_TEXTS } from '@/features/account/account-texts';

test('정리 취소 안내는 서버 날짜를 월·일로 보임', () => {
  expect(ACCOUNT_TEXTS.toDeletionCancelledMessage('2028-01-01')).toBe('1월 1일 계정 정리를 취소했어요');
  expect(ACCOUNT_TEXTS.toDeletionCancelledMessage('2028-11-30')).toBe('11월 30일 계정 정리를 취소했어요');
});
