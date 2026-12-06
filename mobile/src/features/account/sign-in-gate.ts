/**
 * 로그인 게이트 (#239, 설계 §6): 로그아웃 상태에서 저장·좋아요·관심 있어요·CVE 대응 기록 > 로그인 시트 > 로그인 뒤 그 동작 1번 이어 실행
 * 누른 동작은 메모리에만 (앱을 끄거나 시트를 닫으면 버림, 기기에 몰래 쌓지 않음)
 */
import { sendUsageEvent } from '@/data/sources/usage-event-source';

import { readSignedInAccount } from './account-session';
import { openLoginSheet } from './login-sheet-store';

export type PendingSignInActionKind = 'SAVE' | 'LIKE' | 'FOLLOW' | 'CVE' | 'CVE_SUBSCRIBE';

// 누른 동작별 로그인 안내 지표
const LOGIN_PROMPT_EVENT_BY_KIND = {
  SAVE: 'LOGIN_PROMPT_SHOWN_FROM_SAVE',
  LIKE: 'LOGIN_PROMPT_SHOWN_FROM_LIKE',
  FOLLOW: 'LOGIN_PROMPT_SHOWN_FROM_FOLLOW',
  CVE: 'LOGIN_PROMPT_SHOWN_FROM_CVE',
  // CVE 변경 알림도 관심 지표에 묶음 (지표 종류를 따로 늘리지 않음, #327)
  CVE_SUBSCRIBE: 'LOGIN_PROMPT_SHOWN_FROM_FOLLOW',
} as const;

export interface PendingSignInAction {
  kind: PendingSignInActionKind;
  /** 관련 기사 (CVE 변경 알림은 없을 수 있음) */
  articleId?: string;
  /** 로그인 뒤 실행할 일 (결과 알림은 이 안에서) */
  run: () => Promise<void> | void;
}

let pendingSignInAction: PendingSignInAction | undefined;

/** 로그인 중이면 바로 실행, 아니면 동작을 기억하고 로그인 시트 */
export function runWhenSignedIn(action: PendingSignInAction): void {
  if (readSignedInAccount() !== undefined) {
    void action.run();
    return;
  }
  pendingSignInAction = action;
  sendUsageEvent('LOGIN_PROMPT_SHOWN');
  sendUsageEvent(LOGIN_PROMPT_EVENT_BY_KIND[action.kind]);
  openLoginSheet(action.kind);
}

/** 로그인이 끝남: 기억한 동작 1번 실행 */
export async function runPendingSignInAction(): Promise<void> {
  const action = pendingSignInAction;
  pendingSignInAction = undefined;
  await action?.run();
}

/** 로그인을 그만둠: 기억한 동작 버림 */
export function discardPendingSignInAction(): void {
  pendingSignInAction = undefined;
}
