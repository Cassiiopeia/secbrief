import { useEffect, useState } from 'react';

import { type InterestTag, hasAlertInterest } from '@/data/models/alert-interest';
import { readStoredAlertInterests } from '@/data/sources/alert-interest-storage';
import { readStoredTagViewHistory, saveStoredTagViewHistory } from '@/data/sources/tag-view-history-storage';

import { shouldShowTagPrompt, toHistoryWithPromptDismissed, toHistoryWithPromptShown, toHistoryWithView, toTagViewKey } from './tag-view-prompt-rule';

/**
 * 태그 1번 봄 기록 > 안내 조건 확인 > 보이면 오늘 안내함 표시 (기기 저장, 실패는 조용히 넘김: 안내를 안 보일 뿐)
 * 돌려주는 값: 이번에 안내를 보일지
 */
async function recordTagViewAndCheckPrompt(tag: InterestTag, now: Date): Promise<boolean> {
  const viewedHistory = toHistoryWithView(await readStoredTagViewHistory(), tag, now);
  const isPromptShown = shouldShowTagPrompt(viewedHistory, tag, hasAlertInterest(await readStoredAlertInterests(), tag), now);
  await saveStoredTagViewHistory(isPromptShown ? toHistoryWithPromptShown(viewedHistory, now) : viewedHistory);
  return isPromptShown;
}

/**
 * 같은 분야·생태계·제품을 3번째 볼 때 한 번 안내 (#128 시안 d): 태그가 바뀔 때마다 본 기록 1번
 * 안내는 그 태그를 보는 동안만, 닫으면 그 태그는 다시 안 보임
 */
export function useTagViewPrompt(tag: InterestTag | undefined) {
  const tagKey = tag === undefined ? undefined : toTagViewKey(tag);
  const [promptTagKey, setPromptTagKey] = useState<string>();

  useEffect(() => {
    if (tag === undefined) return;
    let isCancelled = false;
    void recordTagViewAndCheckPrompt(tag, new Date())
      .then((isPromptShown) => {
        if (!isCancelled && isPromptShown) setPromptTagKey(toTagViewKey(tag));
      })
      .catch(() => undefined);
    return () => {
      isCancelled = true;
    };
    // 태그 키가 바뀔 때만 1번 (같은 태그의 새 객체로는 다시 세지 않음)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tagKey]);

  return {
    isVisible: tagKey !== undefined && promptTagKey === tagKey,
    /** 알림을 켰거나 닫음: 지금 숨김 (닫음이면 다시 안 보이게 저장) */
    hide: (isDismissed: boolean) => {
      setPromptTagKey(undefined);
      if (!isDismissed || tag === undefined) return;
      void readStoredTagViewHistory()
        .then((history) => saveStoredTagViewHistory(toHistoryWithPromptDismissed(history, tag)))
        .catch(() => undefined);
    },
  };
}
