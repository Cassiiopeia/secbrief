import { toNotificationFeedbackReasons, toNotificationFeedbackResult } from '@/data/mappers/notification-feedback-mapper';
import { toFeedbackFailedMessage, toFeedbackResultGuide } from '@/features/notifications/notification-feedback-texts';

describe('알림 피드백 (#165)', () => {
  test('사유 응답: 빈 code·이름 행은 버리고 서버 순서 그대로', () => {
    expect(
      toNotificationFeedbackReasons({
        reasons: [
          { code: 'NOT_USED', label: '안 쓰는 제품이에요' },
          { code: '', label: '빈 code' },
          'bad',
          { code: 'TOO_FREQUENT', label: '너무 자주 와요' },
        ],
      }),
    ).toEqual([
      { code: 'NOT_USED', label: '안 쓰는 제품이에요' },
      { code: 'TOO_FREQUENT', label: '너무 자주 와요' },
    ]);
    expect(toNotificationFeedbackReasons(null)).toBeUndefined();
  });

  test('결과 응답: 모르는 종류·알림 종류는 버리고 이름이 없으면 code', () => {
    const feedbackResult = toNotificationFeedbackResult(
      {
        interestLinks: [
          { kind: 'PRODUCT', code: 'fortinet' },
          { kind: 'VENDOR', code: 'x' },
        ],
        alertCategories: ['KEV', 'UNKNOWN'],
      },
      'NOT_RELEVANT',
    );
    expect(feedbackResult).toEqual({
      kind: 'NOT_RELEVANT',
      interestLinks: [{ kind: 'PRODUCT', code: 'fortinet', name: 'fortinet' }],
      alertCategories: ['KEV'],
    });
  });

  test('결과 안내: 관심 기술 > 관심 기술 밖 종류(알림 설정) > 둘 다 없음', () => {
    expect(
      toFeedbackResultGuide({
        kind: 'NOT_RELEVANT',
        interestLinks: [{ kind: 'FIELD', code: 'network', name: '네트워크' }],
        alertCategories: [],
      }),
    ).toEqual({ message: expect.stringContaining('관심 기술 때문에'), hasSettingsButton: false });
    expect(toFeedbackResultGuide({ kind: 'NOT_RELEVANT', interestLinks: [], alertCategories: ['KEV'] })).toEqual({
      message: '악용 중인 취약점 알림이라 왔어요. 알림 설정에서 끌 수 있어요.',
      hasSettingsButton: true,
    });
    expect(toFeedbackResultGuide({ kind: 'NOT_RELEVANT', interestLinks: [], alertCategories: [] }).hasSettingsButton).toBe(false);
    expect(toFeedbackFailedMessage('APP_NETWORK')).toContain('(APP_NETWORK)');
  });
});
