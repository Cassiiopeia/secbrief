import type { AlertDigestSettings, AlertInterests } from './alert-interest';
import type { BriefingItem } from './briefing-item';
import type { SavedArticleEntry } from './saved-article';

/** 로그인 공급자 3개 (서버 AccountProvider, 표시 순서는 서버 GET /api/v1/auth/providers) */
export const ACCOUNT_PROVIDERS = ['KAKAO', 'APPLE', 'GOOGLE'] as const;
export type AccountProvider = (typeof ACCOUNT_PROVIDERS)[number];

/** 앱 실행 플랫폼 (서버 platform 값) */
export type AppPlatform = 'ANDROID' | 'IOS' | 'WEB';

/** 계정과 합치는 기기 데이터 4개 (§4: 관심 기술·받는 방식·저장·읽음) */
export interface AccountSyncedState {
  interests: AlertInterests;
  digest: AlertDigestSettings;
  savedArticles: SavedArticleEntry[];
  readArticleIds: string[];
}

/** 계정 상태 (GET /api/v1/me/state): 합친 값 + 이번 방문으로 취소된 장기 미사용 정리 예정일 (없으면 undefined) */
export interface AccountState extends AccountSyncedState {
  cancelledDeletionOn?: string;
  /** 프로필 숫자 (서버가 안 주면 undefined) */
  counts?: AccountReactionCounts;
  /** 관심 사안 새 소식 알림 켬 (계정 설정) */
  isFollowedStoryAlertEnabled?: boolean;
  /** 로그인 공급자의 프로필 사진 주소 (https, 없으면 undefined, #309) */
  profileImageUrl?: string;
}

/** 프로필 숫자: 저장, 좋아요, 관심 사안, 그중 새 소식이 있는 사안 */
export interface AccountReactionCounts {
  saved: number;
  liked: number;
  followed: number;
  followedWithNews: number;
}

/** 좋아요한 소식 1쪽 (GET /api/v1/me/liked-articles, 다음 쪽이 없으면 nextCursor undefined) */
export interface LikedArticlePage {
  items: BriefingItem[];
  nextCursor?: string;
}

/** 관심 사안 1건 (GET /api/v1/me/followed-stories): 따라간 기사 + 새 소식 수 */
export interface FollowedStory {
  articleId: string;
  title: string;
  sourceName: string;
  articleCount: number;
  newArticleCount: number;
}

/** 변경 알림을 받는 CVE 1건 (GET /api/v1/me/cve-subscriptions): 그 CVE 의 기사 + 마지막 변경 시각(없으면 없음) */
export interface CveSubscription {
  cveId: string;
  articleId: string;
  title: string;
  sourceName: string;
  lastChangedAt?: Date;
}

/** 로그인 결과 (POST /api/v1/auth/sign-in) */
export interface AccountSignInResult {
  accountId: string;
  provider: AccountProvider;
  isNewAccount: boolean;
  /** 이 계정에서 기기 값 옮기기를 한 번이라도 답했는지 (false 면 첫 계정) */
  isDeviceStateMergeAnswered: boolean;
  mergedState: AccountSyncedState;
  /** 이 로그인으로 푸시 기기를 이었을 때만 (#238) */
  unlinkKey?: string;
}

/** 로그인 선택지 (GET /api/v1/auth/providers): 보일 공급자(표시 순서) + 계정 기능을 열었는지 */
export interface SignInOptions {
  providers: AccountProvider[];
  isAccountFeatureEnabled: boolean;
}

/** 지금 로그인한 Firebase 사용자 (이름·이메일은 쓰지 않음) */
export interface SignedInAccount {
  provider: AccountProvider;
  /** 처음 로그인한 때 (Firebase 사용자 생성 시각 글자, 모르면 undefined) */
  createdAt?: string;
}

/** 기사 좋아요 상태 (PUT·DELETE /api/v1/articles/{id}/like) */
export interface ArticleLikeState {
  articleId: string;
  isLiked: boolean;
  likeCount: number;
}
