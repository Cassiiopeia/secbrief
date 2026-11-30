import {
  PAPER_SUMMARY_STATUSES,
  type PaperCard,
  type PaperDetail,
  type PaperDigestNotification,
  type PaperKeyPoints,
  type PaperPage,
  type PaperSummaryStatus,
  type PaperTopic,
  type PaperTrend,
  type PaperTrendTopic,
} from '../models/paper';
import { isNonArrayObject, toLocalCalendarDate, toNonBlankText, toValidDate } from './unknown-value-guards';

/**
 * 논문 API 응답 > 모델 (#193): 분야, 카드, 페이지, 상세, 주간 트렌드, 묶음 알림
 * 필수 값(id·제목·출판처 링크·게시일)이 깨진 카드는 버림 (화면 전체를 실패로 만들지 않음)
 */

/** GET /api/v1/papers/topics > 분야 목록 (순서대로, 깨진 항목은 버림) */
export function toPaperTopics(response: unknown): PaperTopic[] {
  if (!isNonArrayObject(response) || !Array.isArray(response.topics)) return [];
  return response.topics
    .map(toPaperTopic)
    .filter((topic): topic is PaperTopic => topic !== undefined)
    .sort((left, right) => left.displayOrder - right.displayOrder);
}

/** GET /api/v1/papers > 한 페이지 (마지막 쪽이면 nextCursor 없음) */
export function toPaperPage(response: unknown): PaperPage {
  if (!isNonArrayObject(response)) return { items: [] };
  return { items: toPaperCards(response.items), nextCursor: toNonBlankText(response.nextCursor) };
}

/** GET /api/v1/papers/{id} > 상세 (필수 값이 깨졌으면 없음) */
export function toPaperDetail(response: unknown): PaperDetail | undefined {
  const card = toPaperCard(response);
  if (card === undefined || !isNonArrayObject(response)) return undefined;
  const publishedVersionUrl = isNonArrayObject(response.publishedVersion) ? toHttpUrl(response.publishedVersion.url) : undefined;
  return {
    ...card,
    keyPoints: toPaperKeyPoints(response.keyPoints),
    keywords: Array.isArray(response.keywords) ? response.keywords.map(toNonBlankText).filter((keyword): keyword is string => keyword !== undefined) : [],
    authorCount: typeof response.authorCount === 'number' ? response.authorCount : 0,
    doi: toNonBlankText(response.doi),
    publishedVersion:
      publishedVersionUrl === undefined || !isNonArrayObject(response.publishedVersion)
        ? undefined
        : { url: publishedVersionUrl, venueName: toNonBlankText(response.publishedVersion.venueName) },
    summaryStatus: toPaperSummaryStatus(response.summaryStatus, card.isSummaryPending),
  };
}

/** GET /api/v1/papers/trends > 주간 트렌드 (트렌드가 없으면 날짜 없음·빈 목록) */
export function toPaperTrend(response: unknown): PaperTrend {
  if (!isNonArrayObject(response)) return { totalPaperCount: 0, previousWeekTotalCount: 0, topics: [], availableWeekStartDates: [] };
  return {
    weekStartDate: toLocalCalendarDate(response.weekStartDate),
    weekStartDateValue: toLocalCalendarDate(response.weekStartDate) === undefined ? undefined : String(response.weekStartDate),
    weekEndDate: toLocalCalendarDate(response.weekEndDate),
    totalPaperCount: toCount(response.totalPaperCount),
    previousWeekTotalCount: toCount(response.previousWeekTotalCount),
    topics: Array.isArray(response.topics)
      ? response.topics.map(toPaperTrendTopic).filter((topic): topic is PaperTrendTopic => topic !== undefined)
      : [],
    availableWeekStartDates: Array.isArray(response.availableWeekStartDates)
      ? response.availableWeekStartDates.filter((date): date is string => toLocalCalendarDate(date) !== undefined)
      : [],
  };
}

/** GET /api/v1/notifications/{id} 의 paperDigest > 묶음 (다른 종류라 null 이면 없음) */
export function toPaperDigestNotification(response: unknown): PaperDigestNotification | undefined {
  if (!isNonArrayObject(response) || !isNonArrayObject(response.paperDigest)) return undefined;
  const papers = toPaperCards(response.paperDigest.papers);
  return { paperCount: typeof response.paperDigest.paperCount === 'number' ? response.paperDigest.paperCount : papers.length, papers };
}

function toPaperTopic(value: unknown): PaperTopic | undefined {
  if (!isNonArrayObject(value)) return undefined;
  const code = toNonBlankText(value.code);
  const name = toNonBlankText(value.name);
  if (code === undefined || name === undefined) return undefined;
  return { code, name, displayOrder: typeof value.displayOrder === 'number' ? value.displayOrder : 0 };
}

function toPaperCards(value: unknown): PaperCard[] {
  return Array.isArray(value) ? value.map(toPaperCard).filter((card): card is PaperCard => card !== undefined) : [];
}

// 카드 필수 4개: id(숫자·글), 원문 제목, http(s) 출판처 링크, 게시일
function toPaperCard(value: unknown): PaperCard | undefined {
  if (!isNonArrayObject(value)) return undefined;
  const id = typeof value.id === 'number' || typeof value.id === 'string' ? String(value.id) : undefined;
  const title = toNonBlankText(value.title);
  const landingUrl = toHttpUrl(value.landingUrl);
  const publishedAt = toValidDate(value.publishedAt);
  if (id === undefined || title === undefined || landingUrl === undefined || publishedAt === undefined) return undefined;
  return {
    id,
    title,
    translatedTitle: toNonBlankText(value.translatedTitle),
    oneLine: toNonBlankText(value.oneLine),
    authorNames: toNonBlankText(value.authorNames),
    venueName: toNonBlankText(value.venueName),
    sourceCode: toNonBlankText(value.sourceCode) ?? '',
    sourceName: toNonBlankText(value.sourceName) ?? '',
    publishedAt,
    isPublishedAtEstimated: value.isPublishedAtEstimated === true,
    topicCode: toNonBlankText(value.topicCode),
    landingUrl,
    isSummaryPending: value.isSummaryPending === true,
  };
}

// 핵심 3개가 모두 있을 때만 (하나라도 비면 핵심 칸 없음)
function toPaperKeyPoints(value: unknown): PaperKeyPoints | undefined {
  if (!isNonArrayObject(value)) return undefined;
  const problem = toNonBlankText(value.problem);
  const approach = toNonBlankText(value.approach);
  const resultSummary = toNonBlankText(value.result);
  if (problem === undefined || approach === undefined || resultSummary === undefined) return undefined;
  return { problem, approach, result: resultSummary };
}

// 모르는 상태 값은 대기 여부로 짐작 (대기면 PENDING, 아니면 제목·링크만 보이는 FAILED)
function toPaperSummaryStatus(value: unknown, isSummaryPending: boolean): PaperSummaryStatus {
  return PAPER_SUMMARY_STATUSES.find((status) => status === value) ?? (isSummaryPending ? 'PENDING' : 'FAILED');
}

function toPaperTrendTopic(value: unknown): PaperTrendTopic | undefined {
  if (!isNonArrayObject(value)) return undefined;
  const topicCode = toNonBlankText(value.topicCode);
  if (topicCode === undefined) return undefined;
  return {
    topicCode,
    topicName: toNonBlankText(value.topicName) ?? topicCode,
    paperCount: toCount(value.paperCount),
    previousWeekCount: toCount(value.previousWeekCount),
    changeCount: typeof value.changeCount === 'number' ? value.changeCount : 0,
    trendSummary: toNonBlankText(value.trendSummary),
    representativePapers: toPaperCards(value.representativePapers),
  };
}

function toCount(value: unknown): number {
  return typeof value === 'number' && value >= 0 ? value : 0;
}

// 공식 출판처 링크는 http(s) 만 (다른 스킴은 외부 브라우저로 열지 않음)
function toHttpUrl(value: unknown): string | undefined {
  const url = toNonBlankText(value);
  return url !== undefined && /^https?:\/\//i.test(url) ? url : undefined;
}
