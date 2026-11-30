/**
 * 같은 사건 묶음 (#163): 서버 응답 읽기(이전 서버·모양 다른 값은 묶음 없이), 목록 "관련 보도 N건", 상세 같은 사건 보도 (예시 값, 실제 기사 아님)
 */
import { type ArticleApiResponse, toBriefingItem } from '@/data/mappers/api-response-mapper';
import { toArticleDetail } from '@/data/mappers/article-detail-mapper';
import { toArticleRowView } from '@/features/articles/article-row-view';
import { toArticleDetailView } from '@/features/article-detail/article-detail-view';
import { toRelatedCoverageLabel } from '@/features/story/story-texts';

import { NOW, kisaItem, nvdItem } from './briefing-item-fixtures';

const articleResponse: ArticleApiResponse = {
  id: 7,
  kind: 'NEWS',
  region: 'DOMESTIC',
  topic: 'GENERAL',
  title: '예시 회사 제로데이 패치',
  translatedTitle: null,
  originalUrl: 'https://example.test/articles/7',
  publisherName: '예시 매체',
  publishedAt: '2026-11-28T00:00:00Z',
  isPublishedAtEstimated: false,
  cveId: null,
  cvssScore: null,
  cvssVersion: null,
  isKev: false,
  isUrgent: false,
} as ArticleApiResponse;

describe('묶음 응답 읽기', () => {
  test('묶음이 있으면 번호·기사 수를 읽는다', () => {
    expect(toBriefingItem({ ...articleResponse, story: { id: 3, articleCount: 4 } }).story).toEqual({ id: '3', articleCount: 4 });
  });

  test('이전 서버·null·모양이 다른 값은 묶음 없이 읽는다', () => {
    expect(toBriefingItem(articleResponse).story).toBeUndefined();
    expect(toBriefingItem({ ...articleResponse, story: null }).story).toBeUndefined();
    expect(toBriefingItem({ ...articleResponse, story: { id: 3, articleCount: 1 } }).story).toBeUndefined();
  });

  test('상세의 같은 사건 보도는 기사 모양인 행만 읽고, 이전 서버는 빈 목록', () => {
    const detail = toArticleDetail({
      article: articleResponse,
      storyArticles: [{ article: { ...articleResponse, id: 8 }, isLead: true }, { article: { id: 'x' } }, 'wrong'],
    });
    expect(detail.storyArticles).toHaveLength(1);
    expect(detail.storyArticles[0]).toMatchObject({ isLead: true, article: { id: '8' } });
    expect(toArticleDetail({ article: articleResponse }).storyArticles).toEqual([]);
  });
});

describe('목록 관련 보도 표시', () => {
  test('묶음 기사 수에서 자기 자신을 빼고 카드 아래 줄·읽기 도우미에 붙인다 (머리 줄은 그대로)', () => {
    const rowView = toArticleRowView({ ...nvdItem, story: { id: '3', articleCount: 3 } }, NOW);
    expect(rowView.footnoteLabel).toBe('관련 보도 2건');
    expect(rowView.kicker.label).not.toContain('관련 보도');
    expect(rowView.accessibilityLabel).toContain('관련 보도 2건');
  });

  test('묶음이 없으면 붙이지 않는다', () => {
    expect(toArticleRowView(nvdItem, NOW).footnoteLabel).toBeUndefined();
    expect(toRelatedCoverageLabel(undefined)).toBeUndefined();
  });
});

describe('상세 같은 사건 보도', () => {
  test('대표는 카드 아래 줄에 대표 보도, 지금 기사는 뺀다', () => {
    const detailView = toArticleDetailView(
      {
        article: nvdItem,
        keyPoints: [],
        isAiSummarized: false,
        isSummaryPending: false,
        facts: [],
        relatedItems: [],
        responseGuideSections: [],
        sourceChanges: [],
        isBriefRefreshPending: false,
        storyArticles: [
          { article: kisaItem, isLead: true },
          { article: nvdItem, isLead: false },
        ],
      },
      NOW,
    );
    expect(detailView.storyArticles).toHaveLength(1);
    expect(detailView.storyArticles[0].id).toBe(kisaItem.id);
    expect(detailView.storyArticles[0].footnoteLabel).toBe('대표 보도');
  });
});
