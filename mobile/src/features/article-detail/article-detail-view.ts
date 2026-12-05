import { toSharedArticleUrl } from '@/core/config/share-link-config';
import type { ArticleDetail, ArticleViewer, SummaryPendingReason } from '@/data/models/article-detail';
import type { BriefingTopic } from '@/data/models/briefing-item';
import type { SbFact } from '@/design';

import { type ArticleRowView, toArticleRowView, toTopicLabel } from '../articles/article-row-view';
import { toTopicBrowseKey } from '../browse/browse-target';
import { isBrowsableTopic } from '../catalog/topic-catalog';
import { type ResponseGuideSectionView, toResponseGuideSectionViews } from '../response-guide/response-guide-view';
import { toStoryArticleRowViews } from '../story/story-article-view';
import { AI_SOURCE_CHECK_NOTE, type ArticleBriefingView, toArticleBriefingView } from './article-briefing-view';
import { BRIEF_REFRESH_NOTICE, WITHDRAWN_NOTICE, toEpssFact, toSourceChangeFacts } from './article-source-change-view';

/** 요약 대기 안내: 문구 + 카드 안 원문 보기 버튼 여부 */
export interface SummaryPendingNotice {
  text: string;
  isOriginalLinkSuggested: boolean;
}

// 대기 안내 문구: 곧 요약 (#87) / 쉬는 사유별 (#252, 끝없는 "준비 중" 대신 언제 요약하는지)
const SUMMARY_PENDING_TEXT = 'AI 요약을 준비하고 있어요. 잠시 뒤에 다시 열어 주세요.';
const SUMMARY_PENDING_TEXT_BY_REASON: Record<SummaryPendingReason, string> = {
  DAILY_LIMIT: '오늘 AI 요약이 많아 이 소식은 내일 요약해요. 지금은 원문에서 내용을 확인해 주세요.',
  AI_BUDGET: 'AI 요약을 잠시 쉬고 있어요. 다시 시작하면 이 소식도 요약해요. 지금은 원문에서 내용을 확인해 주세요.',
};

/** 함께 볼 소식이 없을 때 대신 보여 주는 이동: 버튼 문구 + 모아 보기 묶음 키 (없으면 홈) */
export interface MoreArticlesLink {
  label: string;
  browseKey?: string;
}

/**
 * 기사 상세 화면 표시 내용: AI 브리핑(있으면 이것만) 또는 이전 방식 요약·핵심·대응 + 확인된 정보 + 대응 모아보기(없으면 함께 볼 소식)
 */
export interface ArticleDetailView {
  article: ArticleRowView;
  /** AI 브리핑 (있으면 요약·핵심·대응 카드 대신 이것을 보여 줌) */
  briefing?: ArticleBriefingView;
  /** 요약 문단 (없으면 요약 없음 안내) */
  summary?: string;
  keyPoints: string[];
  actionGuide?: string;
  /** 요약·핵심·대응 카드 아래 AI 안내 한 줄 (AI 가 쓴 경우만, #257) */
  aiSourceNote?: string;
  /** 요약도 핵심도 없음 (입력 없음·대기·실패 공통) */
  isSummaryMissing: boolean;
  /** 요약이 없고 서버가 대기 중이라고 함: 요약 카드 자리에 준비 중 안내 (입력 없음·실패는 카드 숨김) */
  isSummaryPending: boolean;
  /** 대기 안내 (대기일 때만): 쉬는 사유가 있으면 나중에 요약한다는 안내 + 원문 보기 권함 (#252) */
  summaryPendingNotice?: SummaryPendingNotice;
  /** 서버가 준 값 그대로 (앱에서 만들거나 고치지 않음). 머리 CVSS 게이지와 같은 값 줄은 뺌, EPSS 가 있으면 끝에 한 줄 */
  facts: SbFact[];
  /** 원문 변경 줄 (#153, 최근순, 없으면 빈 배열) */
  sourceChangeFacts: SbFact[];
  /** 원문 철회 안내 (철회된 기사만) */
  withdrawnNotice?: string;
  /** 브리핑을 다시 쓰는 중 안내 (브리핑이 있을 때만) */
  briefRefreshNotice?: string;
  /** 대응 모아보기 구역 (공식 대응 > 확인된 취약점 정보 > 관련 기사, 없으면 빈 배열) */
  responseGuideSections: ResponseGuideSectionView[];
  /** 대응 모아보기가 비었을 때만 채움 (있으면 빈 배열: 같은 자료를 두 번 보여 주지 않음) */
  relatedArticles: ArticleRowView[];
  /** 대응 모아보기도 함께 볼 소식도 없을 때만 있음 */
  moreArticlesLink?: MoreArticlesLink;
  /** 같은 사건 보도 (#163, 대표 먼저, 묶음 없으면 빈 배열) */
  storyArticles: ArticleRowView[];
  /** 좋아요 수 (0 이면 화면에서 숨김, 이전 서버면 없음) */
  likeCount?: number;
  /** 기사의 CVE (묶음이 없어도 사안으로 따라갈 수 있음) */
  cveId?: string;
  /** 로그인한 계정의 반응 상태 (로그아웃이면 없음) */
  viewer?: ArticleViewer;
}

/**
 * 기사 상세 > 표시 내용: 기사 표시 내용 > 브리핑 > 요약 > 핵심 > 대응 > 확인된 정보(+ EPSS) > 원문 변경·철회·다시 쓰는 중 (#153)
 * > 같은 사건 보도 (#163) > 대응 모아보기 (비었으면 함께 볼 소식(자기 자신 제외), 그것도 없으면 다른 소식 이동)
 */
export function toArticleDetailView(detail: ArticleDetail, now: Date): ArticleDetailView {
  const keyPoints = detail.keyPoints.map((keyPoint) => keyPoint.trim()).filter((keyPoint) => keyPoint !== '');
  const isSummaryMissing = detail.summary === undefined && keyPoints.length === 0;
  const isSummaryPending = isSummaryMissing && detail.brief === undefined && detail.isSummaryPending;
  const responseGuideSections = toResponseGuideSectionViews(detail.responseGuideSections, now);
  const relatedArticles =
    responseGuideSections.length > 0
      ? []
      : detail.relatedItems.filter((relatedItem) => relatedItem.id !== detail.article.id).map((relatedItem) => toArticleRowView(relatedItem, now));
  return {
    article: toArticleRowView(detail.article, now),
    briefing: detail.brief && toArticleBriefingView(detail.brief, detail.article.productCode),
    summary: detail.summary,
    keyPoints,
    actionGuide: detail.actionGuide,
    aiSourceNote: detail.isAiSummarized ? AI_SOURCE_CHECK_NOTE : undefined,
    isSummaryMissing,
    isSummaryPending,
    summaryPendingNotice: isSummaryPending ? toSummaryPendingNotice(detail.summaryPendingReason) : undefined,
    facts: [
      ...toShownFacts(detail.facts, detail.article.cvssScore !== undefined),
      ...(detail.epss === undefined ? [] : [toEpssFact(detail.epss)]),
    ],
    sourceChangeFacts: toSourceChangeFacts(detail.sourceChanges),
    withdrawnNotice: detail.article.isWithdrawn === true ? WITHDRAWN_NOTICE : undefined,
    briefRefreshNotice: detail.isBriefRefreshPending && detail.brief !== undefined ? BRIEF_REFRESH_NOTICE : undefined,
    responseGuideSections,
    relatedArticles,
    moreArticlesLink:
      responseGuideSections.length === 0 && relatedArticles.length === 0 ? toMoreArticlesLink(detail.article.topic) : undefined,
    storyArticles: toStoryArticleRowViews(detail.storyArticles, detail.article.id, now),
    likeCount: detail.likeCount,
    cveId: detail.article.cveId,
    viewer: detail.viewer,
  };
}

/** 대기 사유 > 안내 (사유 없음: 곧 요약하니 다시 열기, 사유 있음: 나중에 요약하니 원문 보기) */
function toSummaryPendingNotice(summaryPendingReason: SummaryPendingReason | undefined): SummaryPendingNotice {
  if (summaryPendingReason === undefined) return { text: SUMMARY_PENDING_TEXT, isOriginalLinkSuggested: false };
  return { text: SUMMARY_PENDING_TEXT_BY_REASON[summaryPendingReason], isOriginalLinkSuggested: true };
}

/** 주제 > 다른 소식 이동: 모아 볼 수 있는 주제면 그 주제 모아 보기, 일반이면 홈 */
function toMoreArticlesLink(topic: BriefingTopic): MoreArticlesLink {
  const topicLabel = toTopicLabel(topic);
  if (!isBrowsableTopic(topic) || topicLabel === undefined) return { label: '다른 소식 보러 가기' };
  return { label: `다른 ${topicLabel} 소식 보러 가기`, browseKey: toTopicBrowseKey(topic) };
}

// 원문 보기 버튼 (#112): 링크 복사·공유 아이콘 옆 남은 폭에 게시자 이름이 들어가는지 폭 단위로 어림
const ORIGINAL_BUTTON_SUFFIX = '원문 보기';
// 글자 배율 1배 기준 (360pt 폭 웹 실측): 글자 칸 150px, " 원문 보기" 55px
// 13 단위 "KISA 경보단계" 138px 들어감, 15 단위 "GitHub 보안 권고" 156px 잘림
const ORIGINAL_BUTTON_TEXT_SLOT_PIXELS = 150;
const ORIGINAL_BUTTON_SUFFIX_PIXELS = 55;
// 1배에서 이름 칸(150 - 55 = 95px)에 들어가는 최대 폭 단위
const MAXIMUM_PUBLISHER_NAME_WIDTH_UNITS_AT_BASE_FONT_SCALE = 13;
// 전각 글자: 한글 자모·음절, CJK 기호·한자, 전각 영숫자
const FULL_WIDTH_CHARACTER_PATTERN = /[\u1100-\u11FF\u3000-\u9FFF\uAC00-\uD7AF\uFF00-\uFFEF]/;
const FULL_WIDTH_CHARACTER_UNITS = 2;
const HALF_WIDTH_CHARACTER_UNITS = 1;

/**
 * 원문 보기 버튼 문구: 게시자 이름이 버튼에 들어가면 "{게시자} 원문 보기", 길면 "원문 보기"
 * buttonFontScale: 버튼 글자가 지금 그려지는 배율 (useSbFontScale('button'), 기본 1배)
 */
export function toOriginalButtonLabel(article: ArticleRowView, buttonFontScale = 1): string {
  return isPublisherNameFittingOriginalButton(article.publisherName, buttonFontScale) ? toOriginalButtonAccessibilityLabel(article) : ORIGINAL_BUTTON_SUFFIX;
}

/** 원문 보기 버튼 읽기 도우미 문구: 버튼 문구가 줄어도 항상 "{게시자} 원문 보기" */
export function toOriginalButtonAccessibilityLabel(article: ArticleRowView): string {
  return `${article.publisherName} ${ORIGINAL_BUTTON_SUFFIX}`;
}

/** 글자 배율 > 게시자 이름 최대 폭 단위: 글자 칸은 그대로, 이름·" 원문 보기" 는 배율만큼 커짐 (1배 13, 1.3배 8, 1.6배 5) */
export function toMaximumPublisherNameWidthUnits(buttonFontScale: number): number {
  // 배율로 나눈 글자 칸에서 " 원문 보기" 를 뺀 이름 칸 (1배 기준 픽셀) > 1배 이름 칸과의 비율만큼 폭 단위
  const publisherNamePixelsAtBaseScale = ORIGINAL_BUTTON_TEXT_SLOT_PIXELS / buttonFontScale - ORIGINAL_BUTTON_SUFFIX_PIXELS;
  const widthUnits = (publisherNamePixelsAtBaseScale * MAXIMUM_PUBLISHER_NAME_WIDTH_UNITS_AT_BASE_FONT_SCALE) / (ORIGINAL_BUTTON_TEXT_SLOT_PIXELS - ORIGINAL_BUTTON_SUFFIX_PIXELS);
  return Math.max(0, Math.floor(widthUnits));
}

function isPublisherNameFittingOriginalButton(publisherName: string, buttonFontScale: number): boolean {
  return toTextWidthUnits(publisherName) <= toMaximumPublisherNameWidthUnits(buttonFontScale);
}

// 글자 폭 어림 (전각 2, 그 밖 1)
function toTextWidthUnits(text: string): number {
  return Array.from(text).reduce(
    (widthUnits, character) =>
      widthUnits + (FULL_WIDTH_CHARACTER_PATTERN.test(character) ? FULL_WIDTH_CHARACTER_UNITS : HALF_WIDTH_CHARACTER_UNITS),
    0,
  );
}

/** 공유 내용 (Share.share 첫 인자): iOS 는 url 칸이 따로 있음, Android 는 url 을 무시해 글에 이어 붙임 */
export interface ArticleShareContent {
  message: string;
  url?: string;
}

/**
 * 공유 내용: 글(한 줄 결론 > 없으면 한국어 제목) + 시큐브리프 공유 링크 (원문 링크는 넣지 않음, 원문은 링크 복사로)
 * 제목은 링크 미리보기 카드에 이미 보여 글에는 한 줄 결론을 씀 (#126)
 */
export function toArticleShareContent(article: ArticleRowView, platformOs: string, oneLine?: string): ArticleShareContent {
  const sharedArticleUrl = toSharedArticleUrl(article.id);
  const shareMessage = oneLine !== undefined && oneLine.trim() !== '' ? oneLine.trim() : article.title;
  return platformOs === 'ios' ? { message: shareMessage, url: sharedArticleUrl } : { message: `${shareMessage}\n${sharedArticleUrl}` };
}

// 머리 CVSS 게이지가 이미 보여 주는 확인된 정보 줄 이름 (서버 SourceFactLabel.CVSS_SCORE·CVSS_VERSION, 벡터는 게이지에 없어 남김)
const CVSS_FACT_LABELS_SHOWN_IN_HEADER = ['CVSS 점수', 'CVSS 버전'];

/** 확인된 정보 > 보일 줄: 빈 이름·값 제외, 머리에 CVSS 게이지가 있으면 점수·버전 줄 제외 (같은 값 두 번 방지, #139) */
export function toShownFacts(facts: SbFact[], isCvssShownInHeader: boolean): SbFact[] {
  return facts
    .filter((fact) => fact.label.trim() !== '' && fact.value.trim() !== '')
    .filter((fact) => !isCvssShownInHeader || !CVSS_FACT_LABELS_SHOWN_IN_HEADER.includes(fact.label.trim()));
}
