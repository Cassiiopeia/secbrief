/**
 * 논문 화면 상태 (#193): 카드(번역·요약 대기·요약 없음), 상세 요약 칸(DONE·PENDING·FAILED·NO_ABSTRACT), 트렌드(증감·빈 상태·주 칩)
 */
import { toPaperDetail, toPaperPage, toPaperTopics, toPaperTrend } from '@/data/mappers/paper-mapper';
import { PAPER_SUMMARY_PENDING_TEXT, toPaperCardView, toPaperTopicNameByCode } from '@/features/papers/paper-card-view';
import { toPaperDetailView, toPaperSummarySection } from '@/features/papers/paper-detail-view';
import {
  isPaperTrendEmpty,
  isPaperTrendWeekCollecting,
  toPaperTrendChange,
  toPaperTrendCollectingMessage,
  toPaperTrendTopicViews,
  toPaperTrendTotalDetail,
  toPaperWeekChipOptions,
  toPaperWeekRangeLabel,
} from '@/features/papers/paper-trend-view';

import {
  DONE_PAPER_CARD_RESPONSE,
  DONE_PAPER_DETAIL_RESPONSE,
  EMPTY_PAPER_TREND_RESPONSE,
  PAPER_TOPICS_RESPONSE,
  PAPER_TREND_RESPONSE,
  PENDING_PAPER_CARD_RESPONSE,
} from '../support/paper-api-fixtures';

const NOW = new Date('2026-11-30T03:00:00Z');
const topicNameByCode = toPaperTopicNameByCode(toPaperTopics(PAPER_TOPICS_RESPONSE));
const [doneCard, pendingCard] = toPaperPage({ items: [DONE_PAPER_CARD_RESPONSE, PENDING_PAPER_CARD_RESPONSE] }).items;

function toDetail(overrides: Record<string, unknown>) {
  const detail = toPaperDetail({ ...DONE_PAPER_DETAIL_RESPONSE, ...overrides });
  if (detail === undefined) throw new Error('detail fixture broken');
  return detail;
}

describe('카드', () => {
  test('요약 완료: 한국어 제목 + 한 줄 요약, 머리 줄은 서버 분야 이름 · 학회 · 날짜, 저자는 아래 줄', () => {
    const cardView = toPaperCardView(doneCard, topicNameByCode, NOW);
    expect(cardView.title).toBe('LLM 에이전트 대상 프롬프트 주입 공격');
    expect(cardView.secondaryLine).toEqual({ text: DONE_PAPER_CARD_RESPONSE.oneLine, tone: 'summary' });
    expect(cardView.kicker.label.startsWith('AI·LLM 보안 · arXiv cs.CR · ')).toBe(true);
    expect(cardView.footnote).toBe('Alice Kim, Bob Lee, Carol Park 외 2명');
    expect(cardView.accessibilityLabel).toContain('AI가 번역한 제목이에요');
  });

  test('요약 대기: 원문 제목 + "요약을 준비하고 있어요", 분야 없음은 머리 줄에서 뺌', () => {
    const cardView = toPaperCardView(pendingCard, topicNameByCode, NOW);
    expect(cardView.title).toBe('A New Side Channel on Cloud TPUs');
    expect(cardView.secondaryLine).toEqual({ text: PAPER_SUMMARY_PENDING_TEXT, tone: 'reference' });
    expect(cardView.kicker.label.startsWith('arXiv cs.CR · ')).toBe(true);
    expect(cardView.accessibilityLabel).not.toContain('AI가 번역한 제목이에요');
  });

  test('요약 없음(한 줄 null·대기 아님): 번역 제목이 있으면 원문 제목을 아래 줄로, 없으면 줄 없음', () => {
    const translatedOnly = { ...doneCard, oneLine: undefined };
    expect(toPaperCardView(translatedOnly, topicNameByCode, NOW).secondaryLine).toEqual({ text: doneCard.title, tone: 'reference' });
    const titleOnly = { ...doneCard, oneLine: undefined, translatedTitle: undefined };
    expect(toPaperCardView(titleOnly, topicNameByCode, NOW).secondaryLine).toBeUndefined();
  });

  test('분야 목록을 못 받았으면 분야 이름 없이 그림 (앱에 분야 이름을 두지 않음)', () => {
    expect(toPaperCardView(doneCard, new Map(), NOW).kicker.label.startsWith('arXiv cs.CR · ')).toBe(true);
  });
});

describe('상세 요약 칸', () => {
  test('DONE: 한 줄 + 핵심 3개(문제·방법·결과), 출판본 보기, 학회 · 날짜', () => {
    const detailView = toPaperDetailView(toDetail({}), topicNameByCode);
    expect(detailView.summarySection).toEqual({
      kind: 'summary',
      oneLine: DONE_PAPER_DETAIL_RESPONSE.oneLine,
      keyPointFacts: [
        { label: '문제', value: '외부 문서가 에이전트 지시를 덮어씀' },
        { label: '방법', value: '도구 호출 경로 12가지를 분류' },
        { label: '결과', value: '방어 3종 비교' },
      ],
    });
    expect(detailView.originalTitle).toBe(DONE_PAPER_DETAIL_RESPONSE.title);
    expect(detailView.topicName).toBe('AI·LLM 보안');
    expect(detailView.publishedVersion).toEqual({ url: 'https://doi.org/10.1000/example', title: 'IEEE S&P 2026' });
    expect(detailView.venueDateLabel).toMatch(/^arXiv cs\.CR · 2026\.11\.2[78]$/);
    expect(detailView.landingUrl).toBe('https://arxiv.org/abs/2611.00001');
    // 학회 이름과 같은 출처 이름은 두 번 쓰지 않음
    expect(detailView.sourceLabel).toBeUndefined();
    expect(toPaperDetailView(toDetail({ venueName: 'IEEE S&P 2026', sourceName: 'Crossref' }), topicNameByCode).sourceLabel).toBe('Crossref');
  });

  test('PENDING 은 대기 안내, FAILED·NO_ABSTRACT 는 제목·출판처 링크만 (서비스 원칙 5)', () => {
    expect(toPaperSummarySection(toDetail({ summaryStatus: 'PENDING', isSummaryPending: true }))).toEqual({ kind: 'pending' });
    expect(toPaperSummarySection(toDetail({ summaryStatus: 'FAILED', oneLine: null, keyPoints: null }))).toEqual({ kind: 'unavailable' });
    expect(toPaperSummarySection(toDetail({ summaryStatus: 'NO_ABSTRACT' }))).toEqual({ kind: 'unavailable' });
  });

  test('DONE 인데 한 줄·핵심이 모두 비면 제목·링크만, 핵심이 하나라도 비면 핵심 칸 없음', () => {
    expect(toPaperSummarySection(toDetail({ oneLine: null, keyPoints: null }))).toEqual({ kind: 'unavailable' });
    const section = toPaperSummarySection(toDetail({ keyPoints: { problem: 'a', approach: '', result: 'c' } }));
    expect(section).toEqual({ kind: 'summary', oneLine: DONE_PAPER_DETAIL_RESPONSE.oneLine, keyPointFacts: [] });
  });

  test('모르는 요약 상태 값은 대기 여부로 짐작', () => {
    expect(toDetail({ summaryStatus: 'NEW_STATUS', isSummaryPending: true }).summaryStatus).toBe('PENDING');
    expect(toDetail({ summaryStatus: 'NEW_STATUS', isSummaryPending: false }).summaryStatus).toBe('FAILED');
  });

  test('게시일을 짐작한 논문은 "무렵"', () => {
    expect(toPaperDetailView(toDetail({ isPublishedAtEstimated: true }), topicNameByCode).venueDateLabel).toMatch(/ 무렵$/);
  });
});

describe('주간 트렌드', () => {
  const trend = toPaperTrend(PAPER_TREND_RESPONSE);

  test('분야별: 편수, 지난주 대비 문장, 가장 많은 분야 대비 막대', () => {
    const topicViews = toPaperTrendTopicViews(trend);
    expect(topicViews[0]).toEqual(
      expect.objectContaining({ topicName: 'AI·LLM 보안', countLabel: '12편', detail: '12편 · 지난주보다 3편 늘었어요', ratio: 1 }),
    );
    expect(topicViews[0].change).toEqual({ direction: 'up', label: '3' });
    expect(topicViews[1].detail).toBe('6편 · 지난주에는 없던 흐름이에요');
    expect(topicViews[1].change).toEqual({ direction: 'new', label: 'NEW' });
  });

  test('증감 표시: 줄면 아래, 같으면 줄표, 지난주·이번 주 모두 0이면 없음', () => {
    expect(toPaperTrendChange({ paperCount: 2, previousWeekCount: 5, changeCount: -3 })).toEqual({ direction: 'down', label: '3' });
    expect(toPaperTrendChange({ paperCount: 4, previousWeekCount: 4, changeCount: 0 })).toEqual({ direction: 'flat', label: '' });
    expect(toPaperTrendChange({ paperCount: 0, previousWeekCount: 0, changeCount: 0 })).toBeUndefined();
  });

  test('주 전체: 기간, 지난주 대비 한 줄, 주 고르기 칩', () => {
    expect(toPaperWeekRangeLabel(trend)).toBe('11.23 ~ 11.29');
    expect(toPaperTrendTotalDetail(trend)).toBe('지난주보다 5편 늘었어요');
    expect(toPaperWeekChipOptions(trend.availableWeekStartDates).map((option) => option.value)).toEqual(['2026-11-23', '2026-11-16']);
  });

  test('트렌드가 하나도 없으면 빈 상태', () => {
    expect(isPaperTrendEmpty(trend)).toBe(false);
    expect(isPaperTrendEmpty(toPaperTrend(EMPTY_PAPER_TREND_RESPONSE))).toBe(true);
  });

  test('0편 분야는 막대·구역에서 뺌, 막대 비율은 남은 분야 기준', () => {
    const zeroTopic = { ...PAPER_TREND_RESPONSE.topics[1], topicCode: 'NETWORK', topicName: '네트워크', paperCount: 0, changeCount: 0 };
    const topicViews = toPaperTrendTopicViews(toPaperTrend({ ...PAPER_TREND_RESPONSE, topics: [...PAPER_TREND_RESPONSE.topics, zeroTopic] }));
    expect(topicViews.map((topicView) => topicView.topicCode)).toEqual(['AI_SECURITY', 'CRYPTOGRAPHY']);
    expect(topicViews[0].representativePapers).toHaveLength(1);
  });

  test('주는 있는데 총 0편이면 모으는 중 한 줄 (#209)', () => {
    const collectingTrend = toPaperTrend({
      ...PAPER_TREND_RESPONSE,
      totalPaperCount: 0,
      previousWeekTotalCount: 0,
      topics: PAPER_TREND_RESPONSE.topics.map((topic) => ({ ...topic, paperCount: 0, previousWeekCount: 0, changeCount: 0 })),
    });
    expect(isPaperTrendWeekCollecting(collectingTrend)).toBe(true);
    expect(toPaperTrendTopicViews(collectingTrend)).toEqual([]);
    expect(toPaperTrendCollectingMessage(collectingTrend)).toBe('11.23 ~ 11.29 논문을 모으고 있어요');
    expect(isPaperTrendWeekCollecting(trend)).toBe(false);
    expect(isPaperTrendWeekCollecting(toPaperTrend(EMPTY_PAPER_TREND_RESPONSE))).toBe(false);
  });
});
