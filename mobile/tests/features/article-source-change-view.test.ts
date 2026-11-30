/**
 * 원문 변경 표시 (#153): 바뀐 내용 줄 문구, EPSS 줄, 철회·다시 쓰는 중 안내, 목록 업데이트·철회됨 배지 (예시 값, 실제 기사 아님)
 */
import type { ArticleDetail } from '@/data/models/article-detail';
import { toArticleBadges } from '@/features/articles/article-badges';
import { toArticleDetailView } from '@/features/article-detail/article-detail-view';
import {
  BRIEF_REFRESH_NOTICE,
  EPSS_FACT_LABEL,
  WITHDRAWN_NOTICE,
  toEpssFact,
  toSourceChangeFacts,
} from '@/features/article-detail/article-source-change-view';

import { NOW, nvdItem } from './briefing-item-fixtures';

const DETECTED_AT = new Date(2026, 10, 22, 9, 0);
const baseDetail: ArticleDetail = {
  article: nvdItem,
  brief: { oneLine: '예시 VPN 에서 원격 코드 실행이 가능해요', affectedTargets: [], actions: [] },
  keyPoints: [],
  isAiSummarized: true,
  isSummaryPending: false,
  facts: [{ label: 'CVSS 점수', value: '8.7' }],
  relatedItems: [],
  responseGuideSections: [],
  sourceChanges: [],
  isBriefRefreshPending: false,
  storyArticles: [],
};

describe('바뀐 내용 줄', () => {
  test('사실 값은 이전 → 지금, 새 값은 새로 생겼어요, 값 없는 변경은 고정 문구 (날짜는 기기 날짜)', () => {
    expect(
      toSourceChangeFacts([
        { kind: 'CVSS_SCORE', label: 'CVSS 점수', previousValue: '9.3', currentValue: '8.7', detectedAt: DETECTED_AT },
        { kind: 'WEAKNESS', label: 'CWE', currentValue: 'CWE-89', detectedAt: DETECTED_AT },
        { kind: 'DESCRIPTION', label: '원문 설명', detectedAt: DETECTED_AT },
        { kind: 'BRIEF_REWRITTEN', label: 'AI 브리핑', detectedAt: DETECTED_AT },
      ]),
    ).toEqual([
      { label: 'CVSS 점수', value: '9.3 → 8.7 · 11월 22일' },
      { label: 'CWE', value: 'CWE-89 (새로 생겼어요) · 11월 22일' },
      { label: '원문 설명', value: '원문 설명이 바뀌었어요 · 11월 22일' },
      { label: 'AI 브리핑', value: '바뀐 원문으로 다시 썼어요 · 11월 22일' },
    ]);
  });

  test('이전·지금 값이 모두 없는 사실 값 변경은 숨김 (#139 빈 줄 숨김)', () => {
    expect(toSourceChangeFacts([{ kind: 'CVSS_VECTOR', label: 'CVSS 벡터', detectedAt: DETECTED_AT }])).toEqual([]);
  });

  test('EPSS 는 백분율·상위 비율·기준일 (기준일은 시간대로 바꾸지 않음)', () => {
    expect(toEpssFact({ score: 0.02861, percentile: 0.87498, scoredOn: '2026-11-28', sourceUrl: 'https://www.first.org/epss/' }))
      .toEqual({ label: EPSS_FACT_LABEL, value: '2.9% · 상위 13% · 11월 28일 기준' });
    expect(toEpssFact({ score: 0.9, percentile: 0.9999, scoredOn: '2026-11-28', sourceUrl: 'https://www.first.org/epss/' }).value)
      .toContain('상위 1%');
  });
});

describe('상세 표시 내용', () => {
  test('변경·EPSS·다시 쓰는 중이 있으면 각 자리에 보이고, 없으면 비어 있음', () => {
    const view = toArticleDetailView(
      {
        ...baseDetail,
        sourceChanges: [{ kind: 'CVSS_SCORE', label: 'CVSS 점수', previousValue: '9.3', currentValue: '8.7', detectedAt: DETECTED_AT }],
        isBriefRefreshPending: true,
        epss: { score: 0.02861, percentile: 0.87498, scoredOn: '2026-11-28', sourceUrl: 'https://www.first.org/epss/' },
      },
      NOW,
    );
    expect(view.sourceChangeFacts).toHaveLength(1);
    expect(view.briefRefreshNotice).toBe(BRIEF_REFRESH_NOTICE);
    // CVSS 점수 줄은 머리 게이지와 같은 값이라 빠지고 (#139) EPSS 만 끝에
    expect(view.facts.map((fact) => fact.label)).toEqual([EPSS_FACT_LABEL]);
    expect(view.withdrawnNotice).toBeUndefined();

    const plainView = toArticleDetailView(baseDetail, NOW);
    expect(plainView.sourceChangeFacts).toEqual([]);
    expect(plainView.briefRefreshNotice).toBeUndefined();
  });

  test('브리핑이 없으면 다시 쓰는 중 안내를 보이지 않고, 철회면 철회 안내', () => {
    const view = toArticleDetailView(
      { ...baseDetail, brief: undefined, isBriefRefreshPending: true, article: { ...nvdItem, isWithdrawn: true } },
      NOW,
    );
    expect(view.briefRefreshNotice).toBeUndefined();
    expect(view.withdrawnNotice).toBe(WITHDRAWN_NOTICE);
  });
});

describe('상세 머리 배지 (전체)', () => {
  test('원문 변경 7일 안이면 업데이트, 지나면 없음', () => {
    const recentLabels = toArticleBadges({ ...nvdItem, sourceChangedAt: new Date(2026, 10, 20, 12, 0) }, NOW).map((badge) => badge.label);
    const oldLabels = toArticleBadges({ ...nvdItem, sourceChangedAt: new Date(2026, 10, 10, 12, 0) }, NOW).map((badge) => badge.label);
    expect(recentLabels).toContain('업데이트');
    expect(oldLabels).not.toContain('업데이트');
  });

  test('철회되면 철회됨이 맨 앞이고 긴급·업데이트는 빠짐', () => {
    const labels = toArticleBadges({ ...nvdItem, isUrgent: true, isWithdrawn: true, sourceChangedAt: NOW }, NOW).map((badge) => badge.label);
    expect(labels[0]).toBe('철회됨');
    expect(labels).not.toContain('긴급');
    expect(labels).not.toContain('업데이트');
  });
});
