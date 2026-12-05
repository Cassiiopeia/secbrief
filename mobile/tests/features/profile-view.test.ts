/**
 * 프로필 값 변환 (#241): 함께한 시기, 최근 본 순서, 관심 사안 행, 서버 응답(숫자·좋아요·관심 사안)
 */
import { toAccountState, toFollowedStories, toLikedArticlePage } from '@/data/mappers/account-mapper';
import { toFollowedStoryRowView, toJoinedLabel, toRecentArticleIds } from '@/features/profile/profile-view';

describe('프로필 값', () => {
  test('함께한 시기: 연·월, 모르거나 깨진 값은 줄 없음', () => {
    expect(toJoinedLabel('2026-12-15T03:00:00Z')).toBe('2026년 12월부터 함께했어요');
    expect(toJoinedLabel(undefined)).toBeUndefined();
    expect(toJoinedLabel('어제')).toBeUndefined();
  });

  test('최근 본 순서: 마지막에 읽은 것이 앞 (원본은 그대로)', () => {
    const readArticleIds = ['1', '2', '3'];
    expect(toRecentArticleIds(readArticleIds)).toEqual(['3', '2', '1']);
    expect(readArticleIds).toEqual(['1', '2', '3']);
  });

  test('관심 사안 행: 새 소식이 있을 때만 표시', () => {
    const story = { articleId: '12', title: '사안', sourceName: 'KISA 보호나라', articleCount: 6, newArticleCount: 2 };
    expect(toFollowedStoryRowView(story)).toMatchObject({ detail: 'KISA 보호나라 · 소식 6건', newsLabel: '새 소식 2' });
    expect(toFollowedStoryRowView({ ...story, sourceName: '', newArticleCount: 0 })).toMatchObject({ detail: '소식 6건', newsLabel: undefined });
  });
});

describe('프로필 서버 응답 (#240 계약)', () => {
  test('계정 상태: 숫자와 알림 켬, 없으면 모름', () => {
    const state = toAccountState({ counts: { saved: 3, liked: 5, followed: 2, followedWithNews: 1 }, isFollowedStoryAlertEnabled: false });
    expect(state.counts).toEqual({ saved: 3, liked: 5, followed: 2, followedWithNews: 1 });
    expect(state.isFollowedStoryAlertEnabled).toBe(false);
    expect(toAccountState({}).counts).toBeUndefined();
    expect(toAccountState({}).isFollowedStoryAlertEnabled).toBeUndefined();
  });

  test('좋아요 목록: 모양이 틀린 행은 버리고 커서는 글자만', () => {
    expect(toLikedArticlePage({ items: [{ likedAt: '2026-12-05T00:00:00Z', article: null }], nextCursor: null })).toEqual({
      items: [],
      nextCursor: undefined,
    });
  });

  test('관심 사안: 따라간 기사 번호를 글자로, 번호·제목 없는 행은 버림', () => {
    const response = { items: [{ followedArticleId: 12, title: '사안', sourceName: 'KISA', articleCount: 6, newArticleCount: 2 }, { title: '번호 없음' }] };
    expect(toFollowedStories(response)).toEqual([{ articleId: '12', title: '사안', sourceName: 'KISA', articleCount: 6, newArticleCount: 2 }]);
  });
});
