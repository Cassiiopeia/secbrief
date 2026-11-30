/**
 * 논문 API 응답 예시 (#193): 설계 문서 5.2 계약 모양 그대로 (서버 PaperController 가 develop 에 들어오기 전 가짜 응답)
 * 값은 지어낸 시험용 (공개 출처 이름만), 칸 이름·모양이 계약
 */

/** PaperCard 1건 (요약 완료) */
export const DONE_PAPER_CARD_RESPONSE = {
  id: 101,
  title: 'Prompt Injection Attacks against LLM Agents',
  translatedTitle: 'LLM 에이전트 대상 프롬프트 주입 공격',
  oneLine: '도구를 쓰는 LLM 에이전트가 외부 문서로 조종되는 경로를 정리했어요',
  authorNames: 'Alice Kim, Bob Lee, Carol Park 외 2명',
  venueName: 'arXiv cs.CR',
  sourceCode: 'ARXIV_CS_CR',
  sourceName: 'arXiv cs.CR',
  publishedAt: '2026-11-28T03:00:00Z',
  isPublishedAtEstimated: false,
  topicCode: 'AI_SECURITY',
  landingUrl: 'https://arxiv.org/abs/2611.00001',
  isSummaryPending: false,
};

/** PaperCard 1건 (요약 대기: 한국어 제목·한 줄 없음) */
export const PENDING_PAPER_CARD_RESPONSE = {
  ...DONE_PAPER_CARD_RESPONSE,
  id: 102,
  title: 'A New Side Channel on Cloud TPUs',
  translatedTitle: null,
  oneLine: null,
  topicCode: null,
  isSummaryPending: true,
  landingUrl: 'https://eprint.iacr.org/2026/1234',
};

/** GET /api/v1/papers/topics */
export const PAPER_TOPICS_RESPONSE = {
  topics: [
    { code: 'CRYPTOGRAPHY', name: '암호', displayOrder: 2 },
    { code: 'AI_SECURITY', name: 'AI·LLM 보안', displayOrder: 1 },
  ],
};

/** GET /api/v1/papers/{id} (요약 완료, 출판본 있음) */
export const DONE_PAPER_DETAIL_RESPONSE = {
  ...DONE_PAPER_CARD_RESPONSE,
  keyPoints: { problem: '외부 문서가 에이전트 지시를 덮어씀', approach: '도구 호출 경로 12가지를 분류', result: '방어 3종 비교' },
  keywords: ['프롬프트 주입', 'LLM 에이전트'],
  authorCount: 5,
  doi: null,
  publishedVersion: { url: 'https://doi.org/10.1000/example', venueName: 'IEEE S&P 2026' },
  contentLicenseUrl: 'https://creativecommons.org/publicdomain/zero/1.0/',
  summaryStatus: 'DONE',
  summarizedAt: '2026-11-28T05:00:00Z',
};

/** GET /api/v1/papers/trends (가장 최근 주) */
export const PAPER_TREND_RESPONSE = {
  weekStartDate: '2026-11-23',
  weekEndDate: '2026-11-29',
  totalPaperCount: 30,
  previousWeekTotalCount: 25,
  topics: [
    {
      topicCode: 'AI_SECURITY',
      topicName: 'AI·LLM 보안',
      paperCount: 12,
      previousWeekCount: 9,
      changeCount: 3,
      trendSummary: '에이전트 도구 호출을 노린 공격 연구가 늘었어요.',
      representativePapers: [DONE_PAPER_CARD_RESPONSE],
    },
    {
      topicCode: 'CRYPTOGRAPHY',
      topicName: '암호',
      paperCount: 6,
      previousWeekCount: 0,
      changeCount: 6,
      trendSummary: null,
      representativePapers: [],
    },
  ],
  availableWeekStartDates: ['2026-11-23', '2026-11-16'],
};

/** 트렌드가 하나도 없을 때 (날짜 null·빈 목록) */
export const EMPTY_PAPER_TREND_RESPONSE = {
  weekStartDate: null,
  weekEndDate: null,
  totalPaperCount: 0,
  previousWeekTotalCount: 0,
  topics: [],
  availableWeekStartDates: [],
};
