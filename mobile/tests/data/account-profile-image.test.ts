import { toAccountState } from '@/data/mappers/account-mapper';

// 프로필 사진 주소 (#309): https 만 남기고 그 밖은 사진 없음(제공자 아이콘)
describe('계정 상태의 프로필 사진 주소', () => {
  it('https 주소를 읽는다', () => {
    expect(toAccountState({ profileImageUrl: 'https://example.com/a.jpg' }).profileImageUrl).toBe('https://example.com/a.jpg');
  });

  it('없거나 https 가 아니면 비운다', () => {
    for (const profileImageUrl of [undefined, null, 12, '', 'http://example.com/a.jpg', 'file:///a.jpg']) {
      expect(toAccountState({ profileImageUrl }).profileImageUrl).toBeUndefined();
    }
  });
});
