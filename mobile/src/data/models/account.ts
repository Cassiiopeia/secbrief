import type { AlertDigestSettings, AlertInterests } from './alert-interest';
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
}

/** 기사 좋아요 상태 (PUT·DELETE /api/v1/articles/{id}/like) */
export interface ArticleLikeState {
  articleId: string;
  isLiked: boolean;
  likeCount: number;
}
