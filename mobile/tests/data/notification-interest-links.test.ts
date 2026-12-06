import { toNotificationInterestLinks } from '@/data/mappers/notification-feedback-mapper';
import { toMuteInterestLabel } from '@/features/notifications/notification-row-action-texts';

// 알림함 더보기의 관심 기술 연결 (#308)
describe('알림의 관심 기술 연결', () => {
  it('아는 종류만 읽고, 모양이 틀리면 없음', () => {
    const links = toNotificationInterestLinks({
      interestLinks: [
        { kind: 'PRODUCT', code: 'fortinet', name: 'Fortinet', isSubscribed: true },
        { kind: 'UNKNOWN', code: 'x' },
      ],
    });
    expect(links).toEqual([{ kind: 'PRODUCT', code: 'fortinet', name: 'Fortinet', isSubscribed: true }]);
    expect(toNotificationInterestLinks({})).toBeUndefined();
    expect(toNotificationInterestLinks(null)).toBeUndefined();
  });

  it('제품과 그 밖의 관심 기술은 끄기 문구가 다르다', () => {
    expect(toMuteInterestLabel('PRODUCT')).toBe('이 제품 알림 끄기');
    expect(toMuteInterestLabel('FIELD')).toBe('이 관심 기술 알림 끄기');
    expect(toMuteInterestLabel('ECOSYSTEM')).toBe('이 관심 기술 알림 끄기');
  });
});
