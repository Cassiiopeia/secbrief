/**
 * 기사 상세 표시 내용: 브리핑이 있으면 브리핑 구역, 없으면 이전 방식 요약, 아무것도 없으면 준비 중 (예시 값, 실제 기사 아님)
 */
import type { ArticleBrief, ArticleDetail } from '@/data/models/article-detail';
import { BRIEFING_SECTION_TITLES, toArticleBriefingView } from '@/features/article-detail/article-briefing-view';
import { toArticleDetailView, toShownFacts } from '@/features/article-detail/article-detail-view';

import { NOW, kisaItem, nvdItem } from './briefing-item-fixtures';

const fullBrief: ArticleBrief = {
  oneLine: '예시 게이트웨이의 인증 우회 취약점이 공개됐어요',
  whatHappened: '예시 게이트웨이 관리 화면에서 인증 없이 명령을 실행할 수 있는 취약점이 공개됐어요.',
  whyItMatters: '관리 화면이 인터넷에 열려 있으면 바로 공격받을 수 있어요.',
  affectedTargets: [{ target: '예시 게이트웨이 9.x', detail: '9.0.0 ~ 9.4.2' }, { target: '예시 게이트웨이 8.x' }],
  actions: ['9.4.3 으로 올려요', '관리 화면을 내부망에서만 열어요'],
};
const newsBrief: ArticleBrief = { oneLine: '예시 기관이 보안 점검 안내서를 냈어요', whatHappened: '안내서가 공개됐어요.', affectedTargets: [], actions: [] };

const baseDetail: ArticleDetail = { article: nvdItem, keyPoints: [], isAiSummarized: false, isSummaryPending: false, facts: [], relatedItems: [], responseGuideSections: [], sourceChanges: [], isBriefRefreshPending: false, storyArticles: [] };

describe('브리핑 표시 내용 (보일 구역 고르기)', () => {
  test('값이 다 있으면 한 줄 요약과 구역 4개가 모두 보인다', () => {
    const briefing = toArticleBriefingView(fullBrief);
    expect(briefing).toMatchObject({
      aiSourceNote: 'AI가 원문을 읽고 정리했어요. 정확한 내용은 원문에서 확인해 주세요.',
      oneLine: fullBrief.oneLine,
      oneLineAccessibilityLabel: `AI 요약, ${fullBrief.oneLine}`,
      whatHappened: fullBrief.whatHappened,
      whyItMatters: fullBrief.whyItMatters,
      actions: fullBrief.actions,
    });
    expect(briefing.affectedTargets).toHaveLength(2);
  });
  test('왜 중요·영향 대상·대응이 없으면 그 구역 값이 비어 구역째 숨김 (없어요 문구 반복 없음, #139)', () => {
    const briefing = toArticleBriefingView(newsBrief);
    expect(briefing.whyItMatters).toBeUndefined();
    expect(briefing.affectedTargets).toEqual([]);
    expect(briefing.actions).toEqual([]);
    expect(briefing).not.toHaveProperty('emptyActionMessage');
  });
  test('영향 대상은 받은 값 그대로, 읽기 도우미 문구는 대상과 조건을 이어서', () => {
    expect(toArticleBriefingView(fullBrief).affectedTargets).toEqual([
      { target: '예시 게이트웨이 9.x', detail: '9.0.0 ~ 9.4.2', accessibilityLabel: '예시 게이트웨이 9.x, 9.0.0 ~ 9.4.2' },
      { target: '예시 게이트웨이 8.x', detail: undefined, accessibilityLabel: '예시 게이트웨이 8.x' },
    ]);
  });
  test('구역 제목은 자연스러운 해요체 (한 줄 요약은 제목 없음, #257)', () => {
    expect(BRIEFING_SECTION_TITLES).toEqual({
      whatHappened: '무슨 일이 있었나요',
      whyItMatters: '왜 중요한가요',
      affectedTargets: '영향을 받는 대상',
      actions: '이렇게 대응해요',
    });
  });
});

describe('상세 표시 내용 (브리핑 / 이전 방식 / 준비 중)', () => {
  test('브리핑이 있으면 briefing 이 있다 (이전 방식 값이 함께 와도)', () => {
    const view = toArticleDetailView({ ...baseDetail, brief: fullBrief, summary: '이전 요약', keyPoints: ['핵심'], isAiSummarized: true }, NOW);
    expect(view.briefing?.oneLine).toBe(fullBrief.oneLine);
  });
  test('브리핑이 없고 이전 방식 요약이 있으면 이전 방식 그대로', () => {
    const view = toArticleDetailView({ ...baseDetail, summary: '이전 요약', keyPoints: [' 핵심 ', ''], actionGuide: '대응', isAiSummarized: true }, NOW);
    expect(view.briefing).toBeUndefined();
    expect(view).toMatchObject({ summary: '이전 요약', keyPoints: ['핵심'], actionGuide: '대응', aiSourceNote: 'AI가 원문을 읽고 정리했어요. 정확한 내용은 원문에서 확인해 주세요.', isSummaryMissing: false });
  });
  test('AI 내용이 하나도 없으면 요약 없음 안내 (제목·확인된 정보·원문 보기만)', () => {
    const view = toArticleDetailView({ ...baseDetail, article: kisaItem, facts: [{ label: '조치 버전', value: '원문에 없음' }] }, NOW);
    expect(view.briefing).toBeUndefined();
    expect(view).toMatchObject({ summary: undefined, keyPoints: [], aiSourceNote: undefined, isSummaryMissing: true });
    expect(view.facts).toEqual([{ label: '조치 버전', value: '원문에 없음' }]);
    expect(view.isSummaryPending).toBe(false);
  });
  test('서버가 대기 중이라고 할 때만 준비 중 안내 (요약·브리핑이 있으면 안내 없음, #87)', () => {
    expect(toArticleDetailView({ ...baseDetail, isSummaryPending: true }, NOW).isSummaryPending).toBe(true);
    expect(toArticleDetailView({ ...baseDetail, isSummaryPending: true, summary: '이전 요약', isAiSummarized: true }, NOW).isSummaryPending).toBe(false);
    expect(toArticleDetailView({ ...baseDetail, isSummaryPending: true, brief: fullBrief }, NOW).isSummaryPending).toBe(false);
  });
  test('쉬는 사유가 있으면 끝없는 준비 중 대신 나중에 요약한다고 알리고 원문 보기를 권함 (#252)', () => {
    const waitingView = toArticleDetailView({ ...baseDetail, isSummaryPending: true }, NOW);
    expect(waitingView.summaryPendingNotice).toEqual({ text: 'AI 요약을 준비하고 있어요. 잠시 뒤에 다시 열어 주세요.', isOriginalLinkSuggested: false });

    const dailyLimitView = toArticleDetailView({ ...baseDetail, isSummaryPending: true, summaryPendingReason: 'DAILY_LIMIT' }, NOW);
    expect(dailyLimitView.summaryPendingNotice).toEqual({
      text: '오늘 AI 요약이 많아 이 소식은 내일 요약해요. 지금은 원문에서 내용을 확인해 주세요.',
      isOriginalLinkSuggested: true,
    });
    const budgetView = toArticleDetailView({ ...baseDetail, isSummaryPending: true, summaryPendingReason: 'AI_BUDGET' }, NOW);
    expect(budgetView.summaryPendingNotice).toEqual({
      text: 'AI 요약을 잠시 쉬고 있어요. 다시 시작하면 이 소식도 요약해요. 지금은 원문에서 내용을 확인해 주세요.',
      isOriginalLinkSuggested: true,
    });
    // 대기가 아니면 안내 없음
    expect(toArticleDetailView({ ...baseDetail, summaryPendingReason: 'DAILY_LIMIT' }, NOW).summaryPendingNotice).toBeUndefined();
  });
});

describe('확인된 정보 줄 (#139)', () => {
  const facts = [
    { label: 'CVSS 점수', value: '9.8' },
    { label: 'CVSS 버전', value: '3.1' },
    { label: 'CVSS 벡터', value: 'AV:N/AC:L' },
    { label: '영향 버전', value: '1.0 ~ 1.2' },
    { label: ' ', value: '빈 이름' },
  ];
  test('머리에 CVSS 게이지가 있으면 점수·버전 줄을 빼고 벡터는 남김', () => {
    expect(toShownFacts(facts, true).map((fact) => fact.label)).toEqual(['CVSS 벡터', '영향 버전']);
  });
  test('게이지가 없으면 CVSS 줄도 그대로 (빈 줄만 뺌)', () => {
    expect(toShownFacts(facts, false).map((fact) => fact.label)).toEqual(['CVSS 점수', 'CVSS 버전', 'CVSS 벡터', '영향 버전']);
  });
});
