/**
 * 계정·저장 응답 매퍼 (#127 §6): 로그인 결과, 계정 상태, 공급자 목록, 저장한 소식 목록, 기사 묶음
 * 서버 숫자 id > 앱 글자 id, 모양이 틀린 행은 버림 (화면은 남은 값으로 그림)
 */
import {
  ACCOUNT_PROVIDERS,
  type AccountProvider,
  type AccountReactionCounts,
  type AccountSignInResult,
  type AccountState,
  type AccountSyncedState,
  type CveSubscription,
  type FollowedStory,
  type LikedArticlePage,
  type SignInOptions,
} from '../models/account';
import { DEFAULT_ALERT_DIGEST_SETTINGS, EMPTY_ALERT_INTERESTS, toAlertDigestSettings, toAlertInterests } from '../models/alert-interest';
import type { BriefingItem } from '../models/briefing-item';
import type { SavedArticleEntry } from '../models/saved-article';
import { isArticleApiResponse, toBriefingItem } from './api-response-mapper';
import { isObject, toValidDate } from './unknown-value-guards';

/** 저장한 소식 1건 + 카드 (GET /api/v1/me/saved-articles 의 행) */
export interface SavedArticleWithItem {
  savedAt: string;
  item: BriefingItem;
}

/** 로그인 응답 > 결과 (계정·공급자 모양이 틀리면 응답을 읽지 못한 것으로 undefined) */
export function toAccountSignInResult(response: unknown): AccountSignInResult | undefined {
  if (!isObject(response) || !isObject(response.account)) return undefined;
  const { id, provider, isNewAccount, isDeviceStateMergeAnswered } = response.account;
  const accountProvider = toAccountProvider(provider);
  if (typeof id !== 'number' || accountProvider === undefined) return undefined;
  return {
    accountId: String(id),
    provider: accountProvider,
    isNewAccount: isNewAccount === true,
    isDeviceStateMergeAnswered: isDeviceStateMergeAnswered === true,
    mergedState: toAccountSyncedState(response.mergedState),
    unlinkKey: typeof response.unlinkKey === 'string' ? response.unlinkKey : undefined,
  };
}

/** 계정 상태 응답 > 상태 (없는 칸은 빈 값, 취소된 정리 예정일은 글자일 때만) */
export function toAccountState(response: unknown): AccountState {
  const syncedState = toAccountSyncedState(response);
  const cancelledDeletionOn = isObject(response) && typeof response.cancelledDeletionOn === 'string' ? response.cancelledDeletionOn : undefined;
  const isFollowedStoryAlertEnabled =
    isObject(response) && typeof response.isFollowedStoryAlertEnabled === 'boolean' ? response.isFollowedStoryAlertEnabled : undefined;
  const counts = isObject(response) ? toReactionCounts(response.counts) : undefined;
  const profileImageUrl = isObject(response) ? toSecureImageUrl(response.profileImageUrl) : undefined;
  return { ...syncedState, cancelledDeletionOn, counts, isFollowedStoryAlertEnabled, profileImageUrl };
}

// https 주소만 (그 밖의 값은 사진 없음)
function toSecureImageUrl(value: unknown): string | undefined {
  return typeof value === 'string' && value.startsWith('https://') ? value : undefined;
}

/** 좋아요한 소식 응답 > 카드 + 다음 쪽 커서 (기사 모양이 틀린 행은 버림) */
export function toLikedArticlePage(response: unknown): LikedArticlePage {
  if (!isObject(response) || !Array.isArray(response.items)) return { items: [] };
  const items = response.items.flatMap((row: unknown) => (isObject(row) && isArticleApiResponse(row.article) ? [toBriefingItem(row.article)] : []));
  return { items, nextCursor: typeof response.nextCursor === 'string' ? response.nextCursor : undefined };
}

/** 관심 사안 응답 > 목록 (기사 번호·제목이 없는 행은 버림) */
export function toFollowedStories(response: unknown): FollowedStory[] {
  if (!isObject(response) || !Array.isArray(response.items)) return [];
  return response.items.flatMap((row: unknown) => {
    if (!isObject(row) || typeof row.followedArticleId !== 'number' || typeof row.title !== 'string') return [];
    return [
      {
        articleId: String(row.followedArticleId),
        title: row.title,
        sourceName: typeof row.sourceName === 'string' ? row.sourceName : '',
        articleCount: toCount(row.articleCount),
        newArticleCount: toCount(row.newArticleCount),
      },
    ];
  });
}

/** 구독 CVE 응답 > 목록 (CVE 번호·기사 번호·제목이 없는 행은 버림) */
export function toCveSubscriptions(response: unknown): CveSubscription[] {
  if (!isObject(response) || !Array.isArray(response.items)) return [];
  return response.items.flatMap((row: unknown) => {
    if (!isObject(row) || typeof row.cveId !== 'string' || typeof row.articleId !== 'number' || typeof row.title !== 'string') return [];
    return [
      {
        cveId: row.cveId,
        articleId: String(row.articleId),
        title: row.title,
        sourceName: typeof row.sourceName === 'string' ? row.sourceName : '',
        lastChangedAt: toValidDate(row.lastChangedAt),
      },
    ];
  });
}

// 프로필 숫자 4개 (객체가 아니면 모름)
function toReactionCounts(value: unknown): AccountReactionCounts | undefined {
  if (!isObject(value)) return undefined;
  return {
    saved: toCount(value.saved),
    liked: toCount(value.liked),
    followed: toCount(value.followed),
    followedWithNews: toCount(value.followedWithNews),
  };
}

// 0 이상의 수 (아니면 0)
function toCount(value: unknown): number {
  return typeof value === 'number' && value > 0 ? value : 0;
}

/** 로그인 선택지 응답 > 아는 공급자만(서버 순서 유지, 중복 제거) + 계정 기능 여부 (없으면 닫힘) */
export function toSignInOptions(response: unknown): SignInOptions {
  if (!isObject(response) || !Array.isArray(response.providers)) return { providers: [], isAccountFeatureEnabled: false };
  const providers = response.providers.map(toAccountProvider).filter((provider): provider is AccountProvider => provider !== undefined);
  return { providers: [...new Set(providers)], isAccountFeatureEnabled: response.isAccountFeatureEnabled === true };
}

/** 계정 저장 목록 응답 > 저장 시각 + 카드 (기사 모양이 아니거나 시각이 틀린 행은 버림) */
export function toSavedArticlesWithItems(response: unknown): SavedArticleWithItem[] {
  if (!isObject(response) || !Array.isArray(response.articles)) return [];
  return response.articles.flatMap((row: unknown) => {
    if (!isObject(row) || !isArticleApiResponse(row.article) || toValidDate(row.savedAt) === undefined) return [];
    return [{ savedAt: row.savedAt as string, item: toBriefingItem(row.article) }];
  });
}

/** 기사 묶음 응답 (GET /api/v1/articles/by-ids) > 카드 (요청 순서, 모양 틀린 행은 버림) */
export function toArticlesByIds(response: unknown): BriefingItem[] {
  if (!isObject(response) || !Array.isArray(response.articles)) return [];
  return response.articles.filter(isArticleApiResponse).map(toBriefingItem);
}

/** 합친 기기 데이터 (로그인 응답 mergedState·계정 상태 공통) */
function toAccountSyncedState(value: unknown): AccountSyncedState {
  if (!isObject(value)) return { interests: EMPTY_ALERT_INTERESTS, digest: DEFAULT_ALERT_DIGEST_SETTINGS, savedArticles: [], readArticleIds: [] };
  return {
    interests: toAlertInterests(value.interests) ?? EMPTY_ALERT_INTERESTS,
    digest: toAlertDigestSettings(value.digest) ?? DEFAULT_ALERT_DIGEST_SETTINGS,
    savedArticles: toSavedArticleEntries(value.savedArticles),
    readArticleIds: toArticleIds(value.readArticleIds),
  };
}

/** 저장 행 > {글자 id, 저장 시각} (숫자 id·읽을 수 있는 시각만) */
export function toSavedArticleEntries(value: unknown): SavedArticleEntry[] {
  if (!Array.isArray(value)) return [];
  return value.flatMap((row: unknown) => {
    if (!isObject(row) || typeof row.articleId !== 'number' || toValidDate(row.savedAt) === undefined) return [];
    return [{ articleId: String(row.articleId), savedAt: row.savedAt as string }];
  });
}

// 읽음 순서 2가지: 서버는 최근이 앞, 기기는 최근이 뒤 (뒤집기는 아래 2개 함수에서만)

/** 서버 읽음 id 목록 > 기기 순서 글자 id (숫자만) */
function toArticleIds(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  return value.filter((articleId): articleId is number => typeof articleId === 'number').map(String).reverse();
}

/** 기기 읽음 id 목록 > 서버 순서 숫자 id */
export function toServerReadArticleIds(deviceReadArticleIds: string[]): number[] {
  return deviceReadArticleIds.map(Number).filter(Number.isFinite).reverse();
}

function toAccountProvider(value: unknown): AccountProvider | undefined {
  return ACCOUNT_PROVIDERS.find((provider) => provider === value);
}
