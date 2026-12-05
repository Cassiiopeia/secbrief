import { isObject } from './unknown-value-guards';
import { type ArticleDetail, type ArticleViewer, type StoryArticle, SUMMARY_PENDING_REASONS, type SummaryPendingReason } from '../models/article-detail';
import { type ArticleApiResponse, isArticleApiResponse, toBriefingItem } from './api-response-mapper';
import { type ArticleBriefApiResponse, toArticleBrief } from './article-brief-mapper';
import { toArticleLikeCount } from './article-like-mapper';
import { toArticleEpss, toArticleSourceChanges } from './article-source-change-mapper';
import { toResponseGuideSections } from './response-guide-mapper';

// 기사 상세 응답 > 상세: 기사 매퍼·대응 모아보기 매퍼를 함께 써서 따로 둠 (두 매퍼 순환 import 방지, #87)

export interface ArticleDetailApiResponse {
  article: ArticleApiResponse;
  summary?: string | null;
  keyPoints?: string[] | null;
  actionGuide?: string | null;
  isAiSummarized?: boolean | null;
  /** 요약 대기 중 (#87). 이 필드가 생기기 전 서버는 아예 안 줌 */
  isSummaryPending?: boolean | null;
  /** 요약 대기 중 쉬는 사유 (#252). 이 필드가 생기기 전 서버는 아예 안 줌 */
  summaryPendingReason?: string | null;
  /** AI 브리핑. 이전 방식 요약만 있으면 null, 이 필드가 생기기 전 서버는 아예 안 줌 */
  brief?: ArticleBriefApiResponse | null;
  facts?: { label: string; value: string }[] | null;
  relatedItems?: ArticleApiResponse[] | null;
  /** 대응 모아보기 (#71). 이 필드가 생기기 전 서버는 아예 안 줌 (모양은 response-guide-mapper 가 확인) */
  responseGuideSections?: unknown;
  /** 원문 변경·다시 쓰는 중·EPSS (#153). 이 필드가 생기기 전 서버는 아예 안 줌 (모양은 article-source-change-mapper 가 확인) */
  changes?: unknown;
  isBriefRefreshPending?: boolean | null;
  epss?: unknown;
  /** 같은 사건 보도 (#163). 이 필드가 생기기 전 서버는 아예 안 줌 (모양은 여기서 확인) */
  storyArticles?: unknown;
  /** 좋아요 수 (#127). 이 필드가 생기기 전 서버는 아예 안 줌 */
  likeCount?: unknown;
  viewer?: unknown;
}

/** 기사 상세 응답 > 상세 (요약이 아직 없으면 summary 없음·keyPoints 빈 배열, 없는 목록은 빈 배열, 브리핑·대응 모아보기는 읽을 수 있을 때만) */
export function toArticleDetail(response: ArticleDetailApiResponse): ArticleDetail {
  const article = toBriefingItem(response.article);
  return {
    article,
    brief: toArticleBrief(response.brief, article.oneLine),
    summary: response.summary ? response.summary : undefined,
    keyPoints: response.keyPoints ?? [],
    actionGuide: response.actionGuide ? response.actionGuide : undefined,
    isAiSummarized: response.isAiSummarized === true,
    isSummaryPending: response.isSummaryPending === true,
    summaryPendingReason: toSummaryPendingReason(response.summaryPendingReason),
    facts: (response.facts ?? []).map(({ label, value }) => ({ label, value })),
    relatedItems: (response.relatedItems ?? []).map(toBriefingItem),
    responseGuideSections: toResponseGuideSections(response.responseGuideSections),
    sourceChanges: toArticleSourceChanges(response.changes),
    isBriefRefreshPending: response.isBriefRefreshPending === true,
    epss: toArticleEpss(response.epss),
    storyArticles: toStoryArticles(response.storyArticles),
    likeCount: toArticleLikeCount(response.likeCount),
    viewer: toArticleViewer(response.viewer),
  };
}

// 요약 대기 사유: 아는 값만 (새 서버가 더한 모르는 값은 사유 없음으로 보고 기본 준비 중 안내)
function toSummaryPendingReason(summaryPendingReason: string | null | undefined): SummaryPendingReason | undefined {
  return SUMMARY_PENDING_REASONS.find((reason) => reason === summaryPendingReason);
}

// 보는 계정 상태: 객체가 아니면 없음 (로그아웃), 모르는 값은 안 누른 것
function toArticleViewer(viewer: unknown): ArticleViewer | undefined {
  if (!isObject(viewer)) return undefined;
  return { isSaved: viewer.isSaved === true, isLiked: viewer.isLiked === true, isFollowing: viewer.isFollowing === true };
}

// 같은 사건 보도: 배열이 아니거나 기사 모양이 아닌 행은 뺌
function toStoryArticles(storyArticles: unknown): StoryArticle[] {
  if (!Array.isArray(storyArticles)) return [];
  return storyArticles.flatMap((storyArticle: unknown) => {
    if (typeof storyArticle !== 'object' || storyArticle === null) return [];
    const candidate = storyArticle as { article?: unknown; isLead?: unknown };
    if (!isArticleApiResponse(candidate.article)) return [];
    return [{ article: toBriefingItem(candidate.article), isLead: candidate.isLead === true }];
  });
}
