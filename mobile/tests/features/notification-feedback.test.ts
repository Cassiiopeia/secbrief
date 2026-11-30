import { toNotificationFeedbackReasons, toNotificationFeedbackResult } from '@/data/mappers/notification-feedback-mapper';
import { EMPTY_ALERT_INTERESTS } from '@/data/models/alert-interest';
import { toInterestsWithSubscribedLinks } from '@/data/models/notification-feedback';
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
      interestLinks: [{ kind: 'PRODUCT', code: 'fortinet', name: 'fortinet', isSubscribed: false }],
      alertCategories: ['KEV'],
    });
  });

  test('결과 안내: 관심 기술 > 관심 기술 밖 종류(알림 설정) > 둘 다 없음', () => {
    expect(
      toFeedbackResultGuide(
        {
          kind: 'NOT_RELEVANT',
          interestLinks: [{ kind: 'FIELD', code: 'network', name: '네트워크', isSubscribed: true }],
          alertCategories: [],
        },
        1,
      ),
    ).toEqual({ message: expect.stringContaining('관심 기술 때문에'), hasSettingsButton: false });
    expect(
      toFeedbackResultGuide(
        {
          kind: 'NOT_RELEVANT',
          interestLinks: [{ kind: 'FIELD', code: 'network', name: '네트워크', isSubscribed: true }],
          alertCategories: [],
        },
        0,
      ).message,
    ).toBe('관심 기술 알림을 껐어요. 이 기술 소식은 더 알려 드리지 않아요.');
    expect(toFeedbackResultGuide({ kind: 'NOT_RELEVANT', interestLinks: [], alertCategories: ['KEV'] }, 0)).toEqual({
      message: '악용 중인 취약점 알림이라 왔어요. 알림 설정에서 끌 수 있어요.',
      hasSettingsButton: true,
    });
    expect(toFeedbackResultGuide({ kind: 'NOT_RELEVANT', interestLinks: [], alertCategories: [] }, 0).hasSettingsButton).toBe(false);
    expect(toFeedbackFailedMessage('APP_NETWORK')).toContain('(APP_NETWORK)');
  });

  test('결과 알약 상태: 서버가 받는 중이라고 한 연결은 기기 관심 기술에 더함 (끈 것·이미 있는 것은 그대로)', () => {
    const feedbackResult = toNotificationFeedbackResult(
      {
        interestLinks: [
          { kind: 'PRODUCT', code: 'fortinet', name: 'Fortinet', isSubscribed: true },
          { kind: 'FIELD', code: 'network', name: '네트워크', isSubscribed: false },
        ],
        alertCategories: [],
      },
      'NOT_RELEVANT',
    );
    const syncedInterests = toInterestsWithSubscribedLinks(EMPTY_ALERT_INTERESTS, feedbackResult?.interestLinks ?? []);
    expect(syncedInterests).toEqual({ productCodes: ['fortinet'], fieldCodes: [], ecosystemCodes: [] });
    // 이미 있으면 같은 값 (다시 저장하지 않음)
    expect(toInterestsWithSubscribedLinks(syncedInterests, feedbackResult?.interestLinks ?? [])).toBe(syncedInterests);
  });
});
