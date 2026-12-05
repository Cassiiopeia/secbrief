/**
 * 상세 반응 (#240): 좋아요 숫자 낙관적 갱신, viewer 매핑, 상세 조회는 로그인 토큰을 붙이는 경로 (예시 값)
 */
import type { ArticleDetail } from '@/data/models/article-detail';
import { toDetailWithLike } from '@/features/article-reactions/article-reaction-service';
import { toLikeAccessibilityLabel } from '@/features/article-reactions/article-reaction-texts';

import { nvdItem } from './briefing-item-fixtures';

jest.mock('@/design', () => ({ showSbToast: jest.fn() }));
jest.mock('@/data/sources/article-like-source', () => ({ saveArticleLike: jest.fn() }));
jest.mock('@/data/sources/followed-article-source', () => ({ saveArticleFollow: jest.fn() }));

const baseDetail: ArticleDetail = { article: nvdItem, keyPoints: [], isAiSummarized: false, isSummaryPending: false, facts: [], relatedItems: [], responseGuideSections: [], sourceChanges: [], isBriefRefreshPending: false, storyArticles: [], likeCount: 3 };

describe('좋아요 낙관적 갱신', () => {
  test('누르면 1 늘고 풀면 1 줄며, 이미 그 상태면 그대로다', () => {
    const liked = toDetailWithLike(baseDetail, true);
    expect(liked).toMatchObject({ likeCount: 4, viewer: { isLiked: true, isFollowing: false } });
    expect(toDetailWithLike(liked, true)).toBe(liked);
    expect(toDetailWithLike(liked, false)).toMatchObject({ likeCount: 3, viewer: { isLiked: false } });
  });

  test('숫자를 주지 않는 이전 서버면 숫자를 만들지 않는다', () => {
    expect(toDetailWithLike({ ...baseDetail, likeCount: undefined }, true).likeCount).toBeUndefined();
  });

  test('읽기 도우미 문구는 숫자가 있을 때만 숫자를 읽는다', () => {
    expect(toLikeAccessibilityLabel(false, 0)).toBe('좋아요');
    expect(toLikeAccessibilityLabel(true, 4)).toBe('좋아요 풀기, 4명');
  });
});
