/**
 * 제보 보내기 (#149): 보낼 값 만들기 > 보내기 > 다시 보낼 실패면 보관함에 넣기, 보관함 다시 보내기
 * 입력 거부(4xx) 는 보관하지 않고 그대로 알림 (화면이 에러 코드와 함께 보여 줌)
 */
import { appInfo } from '@/core/config/app-info';
import { recordLog } from '@/core/diagnostics/app-diagnostic-recorder';
import { createRequestId } from '@/core/diagnostics/request-id';
import { toAppFailure } from '@/core/error/app-failure';
import type { FeedbackDiagnostics, FeedbackImageAttachment, FeedbackReportPayload, PendingFeedback } from '@/data/models/feedback';
import { collectFeedbackDiagnostics, toFeedbackPlatform, toOsVersion } from '@/data/sources/device-diagnostics-source';
import { readOrCreateInstallationId, readPendingFeedbacks, updatePendingFeedbacks } from '@/data/sources/feedback-outbox-storage';
import { submitFeedback } from '@/data/sources/feedback-source';

import { isRetryableFeedbackFailure, toFailedAttempt, toImagesForAttempt, toLivePendingFeedbacks, toOutboxWithAdded } from './feedback-outbox-rules';

/** 화면이 넘기는 제보 내용 */
export interface FeedbackDraft {
  categoryCode?: string;
  message: string;
  replyEmail: string;
  errorCode?: string;
  screenPath?: string;
  images: FeedbackImageAttachment[];
  /** 진단 정보 함께 보내기 (켜면 보내는 순간 다시 모은 값) */
  shouldIncludeDiagnostics: boolean;
}

/** 보낸 결과: 접수(제보 번호) 또는 보관(연결되면 다시 보냄) */
export type FeedbackSendOutcome = { kind: 'sent'; feedbackId: number } | { kind: 'queued' };

export async function buildFeedbackReport(draft: FeedbackDraft, diagnostics?: FeedbackDiagnostics): Promise<FeedbackReportPayload> {
  const replyEmail = draft.replyEmail.trim();
  return {
    categoryCode: draft.categoryCode,
    message: draft.message.trim(),
    replyEmail: replyEmail.length > 0 ? replyEmail : undefined,
    installationId: await readOrCreateInstallationId(),
    app: { version: appInfo.version, buildNumber: appInfo.buildNumber },
    device: { platform: toFeedbackPlatform(), osVersion: toOsVersion(), model: diagnostics?.device.model },
    errorCode: draft.errorCode,
    screenPath: draft.screenPath,
    diagnostics,
  };
}

/** 보내기 > 실패가 다시 보낼 종류면 보관 (입력 거부는 AppFailure 그대로) */
export async function sendOrQueueFeedback(draft: FeedbackDraft): Promise<FeedbackSendOutcome> {
  const diagnostics = draft.shouldIncludeDiagnostics ? await collectFeedbackDiagnostics() : undefined;
  const report = await buildFeedbackReport(draft, diagnostics);
  try {
    const submitResult = await submitFeedback(report, draft.images);
    return { kind: 'sent', feedbackId: submitResult.feedbackId };
  } catch (error) {
    const failure = toAppFailure(error);
    if (!isRetryableFeedbackFailure(failure.errorCode)) throw failure;
    const pendingFeedback: PendingFeedback = { localId: createRequestId(), report, images: draft.images, attemptCount: 1, queuedAt: new Date().toISOString() };
    await updatePendingFeedbacks((latest) => toOutboxWithAdded(latest, pendingFeedback));
    recordLog('warn', `[feedback] queued : ${failure.errorCode}`);
    return { kind: 'queued' };
  }
}

// 다시 보내기가 겹치지 않게 (앱 시작·복귀가 연달아 올 때)
let isFlushing = false;

/**
 * 보관함 다시 보내기 (앱 시작·앱 복귀): 오래된·많이 실패한 항목 버림 > 차례로 보냄 > 끝난 항목만 지움
 * @return 이번에 보낸 수
 */
export async function flushPendingFeedbacks(now: Date = new Date()): Promise<number> {
  if (isFlushing) return 0;
  isFlushing = true;
  try {
    const livePendingFeedbacks = toLivePendingFeedbacks(await readPendingFeedbacks(), now);
    // 처리 결과: localId > 남길 항목 (보냈거나 버리면 undefined)
    const attemptedByLocalId = new Map<string, PendingFeedback | undefined>();
    let sentCount = 0;
    for (const pendingFeedback of livePendingFeedbacks) {
      try {
        await submitFeedback(pendingFeedback.report, toImagesForAttempt(pendingFeedback));
        sentCount++;
        attemptedByLocalId.set(pendingFeedback.localId, undefined);
      } catch (error) {
        const failure = toAppFailure(error);
        // 다시 보내도 같은 거부(입력 오류)는 버림
        const isRetryable = isRetryableFeedbackFailure(failure.errorCode);
        if (!isRetryable) recordLog('warn', `[feedback] dropped pending : ${failure.errorCode}`);
        attemptedByLocalId.set(pendingFeedback.localId, isRetryable ? toFailedAttempt(pendingFeedback) : undefined);
      }
    }
    // 보내는 동안 새로 보관한 항목은 그대로 둠
    await updatePendingFeedbacks((latest) =>
      toLivePendingFeedbacks(latest, now).flatMap((pendingFeedback) => {
        if (!attemptedByLocalId.has(pendingFeedback.localId)) return [pendingFeedback];
        const attempted = attemptedByLocalId.get(pendingFeedback.localId);
        return attempted === undefined ? [] : [attempted];
      }),
    );
    return sentCount;
  } finally {
    isFlushing = false; // (성공·실패 공통)
  }
}
