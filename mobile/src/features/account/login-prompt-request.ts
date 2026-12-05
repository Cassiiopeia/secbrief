import { readIsLoginPromptShown, saveLoginPromptShown } from '@/data/sources/saved-article-storage';
import { sendUsageEvent } from '@/data/sources/usage-event-source';

import { canUseAccountSignIn, readSignedInAccount } from './account-session';
import { type LoginPromptTrigger, shouldShowLoginPrompt } from './login-prompt-policy';
import { openLoginSheet } from './login-sheet-store';

/** 정책에 맞으면 로그인 안내 시트 열기 (보인 기록 저장 + LOGIN_PROMPT_SHOWN 1건). 저장 실패는 넘김 */
export async function requestLoginPromptIfDue(trigger: LoginPromptTrigger): Promise<void> {
  const isPromptShown = await readIsLoginPromptShown();
  const context = { isSignedIn: readSignedInAccount() !== undefined, canUseAccountSignIn: canUseAccountSignIn(), isPromptShown };
  if (!shouldShowLoginPrompt(context, trigger)) return;
  await saveLoginPromptShown().catch(() => undefined);
  sendUsageEvent('LOGIN_PROMPT_SHOWN');
  openLoginSheet('prompt');
}
