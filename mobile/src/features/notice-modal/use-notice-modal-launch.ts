import { type Href, router } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { Platform } from 'react-native';

import type { NoticeModal, NoticeModalEvent } from '@/data/models/notice-modal';
import { type NoticeModalPlatform, fetchNoticeModals, postNoticeModalEvent } from '@/data/sources/notice-modal-source';
import { readNoticeModalSnoozeRecords, saveNoticeModalSnoozeRecords } from '@/data/sources/notice-modal-snooze-storage';
import { showSbToast } from '@/design';

import { openOriginalArticle } from '../articles/open-original-article';
import { useIsRootNavigatorReady } from '../navigation/use-is-root-navigator-ready';
import { toNoticeCallToActionTarget } from './notice-call-to-action-target';
import { pickNoticeModalToShow, toSnoozeRecordsAfterSnooze } from './notice-modal-decision';
import { claimNoticeModalSession } from './notice-modal-session';
import { NOTICE_MODAL_TEXTS } from './notice-modal-texts';

// 첫 화면이 다 그려진 뒤 조금 더 기다렸다가 묻기 (시작 화면·첫 조회와 겹치지 않게, 밀리초)
const NOTICE_MODAL_LAUNCH_WAIT_MILLISECONDS = 800;

/** 띄운 모달 공지와 누름 처리 3개 (닫기, 일주일간 보지 않기, 버튼) */
export interface NoticeModalLaunchState {
  shownNotice?: NoticeModal;
  onClosePressed: () => void;
  onSnoozePressed: () => void;
  onCallToActionPressed: () => void;
}

/**
 * 앱 실행 시 공지 모달: 화면 스택 준비 > (이번 실행 처음만) 첫 화면 뒤 잠시 > 후보 조회 > 보지 않기 기록 확인 > 1건 띄움
 * 조회·저장 실패는 조용히 넘김 (앱 시작을 막지 않음, 다음 실행에 다시)
 */
export function useNoticeModalLaunch(): NoticeModalLaunchState {
  const isNavigatorReady = useIsRootNavigatorReady();
  const [shownNotice, setShownNotice] = useState<NoticeModal>();

  useEffect(() => {
    if (!isNavigatorReady) return;
    let isCancelled = false;
    // 첫 화면이 그려진 뒤(스택 준비) 잠시 기다렸다가 조회
    const launchTimer = setTimeout(() => {
      // 이번 실행 첫 번만 (타이머 안에서 차지: 취소된 효과가 기회를 써 버리지 않게)
      if (!claimNoticeModalSession()) return;
      void findNoticeToShow().then((notice) => {
        if (isCancelled || notice === undefined) return;
        setShownNotice(notice);
        recordModalEvent(notice, 'SHOWN');
      });
    }, NOTICE_MODAL_LAUNCH_WAIT_MILLISECONDS);
    return () => {
      isCancelled = true;
      clearTimeout(launchTimer);
    };
  }, [isNavigatorReady]);

  const onClosePressed = useCallback(() => {
    if (shownNotice === undefined) return;
    recordModalEvent(shownNotice, 'CLOSED');
    setShownNotice(undefined);
  }, [shownNotice]);

  const onSnoozePressed = useCallback(() => {
    if (shownNotice === undefined) return;
    recordModalEvent(shownNotice, 'SNOOZED');
    setShownNotice(undefined);
    void snoozeNotice(shownNotice).then(() => showSbToast(NOTICE_MODAL_TEXTS.snoozedToast));
  }, [shownNotice]);

  const onCallToActionPressed = useCallback(() => {
    if (shownNotice === undefined) return;
    const callToActionTarget = toNoticeCallToActionTarget(shownNotice.callToAction);
    recordModalEvent(shownNotice, 'CTA_TAPPED');
    setShownNotice(undefined);
    if (callToActionTarget?.kind === 'appRoute') router.push(callToActionTarget.route as Href);
    else if (callToActionTarget?.kind === 'webUrl') void openOriginalArticle(callToActionTarget.url);
  }, [shownNotice]);

  return { shownNotice, onClosePressed, onSnoozePressed, onCallToActionPressed };
}

// 후보 조회 + 보지 않기 기록 > 띄울 1건 (실패는 없음)
async function findNoticeToShow(): Promise<NoticeModal | undefined> {
  try {
    const [candidates, snoozeRecords] = await Promise.all([
      fetchNoticeModals(toNoticeModalPlatform()),
      readNoticeModalSnoozeRecords(),
    ]);
    return pickNoticeModalToShow(candidates, snoozeRecords, new Date());
  } catch {
    return undefined;
  }
}

async function snoozeNotice(notice: NoticeModal): Promise<void> {
  try {
    const snoozeRecords = await readNoticeModalSnoozeRecords();
    await saveNoticeModalSnoozeRecords(toSnoozeRecordsAfterSnooze(snoozeRecords, notice, new Date()));
  } catch {
    // 저장 실패: 다음 실행에 다시 보일 뿐 (앱은 그대로 씀)
  }
}

// 집계는 보내고 잊음 (실패해도 화면과 무관)
function recordModalEvent(notice: NoticeModal, event: NoticeModalEvent): void {
  postNoticeModalEvent(notice.id, event).catch(() => undefined);
}

function toNoticeModalPlatform(): NoticeModalPlatform {
  if (Platform.OS === 'ios') return 'IOS';
  return Platform.OS === 'android' ? 'ANDROID' : 'WEB';
}
