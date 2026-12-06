import { sendApiRequestWithoutResponse } from './secbrief-api-client';

/**
 * 사용 이벤트 종류 10개 (#127 §6.1, 서버 ApiUsageGroup 이름): 저장·풀기, 구독 알약 보임·누름, 로그인 안내 보임(전체 + 누른 동작별)·닫기, iOS Apple 토큰 철회 실패(§3.4)
 */
export type UsageEventType =
  | 'ARTICLE_SAVE'
  | 'ARTICLE_UNSAVE'
  | 'SUBSCRIBE_PILL_SHOWN'
  | 'SUBSCRIBE_PILL_TAPPED'
  | 'LOGIN_PROMPT_SHOWN'
  | 'LOGIN_PROMPT_SHOWN_FROM_SAVE'
  | 'LOGIN_PROMPT_SHOWN_FROM_LIKE'
  | 'LOGIN_PROMPT_SHOWN_FROM_FOLLOW'
  | 'LOGIN_PROMPT_SHOWN_FROM_CVE'
  | 'LOGIN_PROMPT_DISMISSED'
  | 'ACCOUNT_APPLE_REVOKE_FAILED';

/** 사용 이벤트 1건 보내기: POST /api/v1/usage-events (건수만, 실패는 조용히 넘김: 화면 동작을 막지 않음) */
export function sendUsageEvent(type: UsageEventType): void {
  void sendApiRequestWithoutResponse('POST', '/api/v1/usage-events', { type }).catch(() => undefined);
}
