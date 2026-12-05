/**
 * 로그인 안내 정책 (#127 §8): 저장 N건째 또는 관심 기술 저장 직후 중 먼저 오는 때, 평생 1번
 * 로그인 상태·로그인 못 쓰는 기기(웹)·이미 보인 기기는 안내하지 않음
 */
import { accountConfig } from '@/core/config/account-config';

/** 안내를 부를 수 있는 때 2개 */
export type LoginPromptTrigger = { kind: 'articleSaved'; savedArticleCount: number } | { kind: 'interestsSaved' };

export interface LoginPromptContext {
  isSignedIn: boolean;
  canUseAccountSignIn: boolean;
  isPromptShown: boolean;
}

/** 이번 때에 로그인 안내를 보일지 */
export function shouldShowLoginPrompt(context: LoginPromptContext, trigger: LoginPromptTrigger): boolean {
  if (context.isSignedIn || !context.canUseAccountSignIn || context.isPromptShown) return false;
  if (trigger.kind === 'interestsSaved') return true;
  return trigger.savedArticleCount === accountConfig.loginPromptSavedArticleCount;
}
