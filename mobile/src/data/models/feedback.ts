/**
 * 의견 보내기·버그 제보 (#149): 서버 제보 종류, 보낼 제보, 진단 정보(schemaVersion 1), 보관함 항목
 * 서버 계약: POST /api/v1/feedback (report JSON 글자 + images), GET /api/v1/feedback/categories
 */
import type { DiagnosticRecords } from '@/core/diagnostics/app-diagnostic-recorder';

import { isObject } from '../mappers/unknown-value-guards';

/** 제보 종류 (서버 데이터): 코드, 이름, 설명, 버그 제보 여부 */
export interface FeedbackCategory {
  code: string;
  name: string;
  description: string;
  isBugReport: boolean;
}

/** 진단 정보 묶음 (schemaVersion 1, 서버 FeedbackDiagnosticsView 가 읽는 칸 이름) */
export interface FeedbackDiagnostics extends DiagnosticRecords {
  schemaVersion: 1;
  collectedAt: string;
  app: { version: string; buildNumber?: string; updateId?: string; isDevelopmentBuild: boolean };
  device: {
    platform: string;
    osVersion?: string;
    model?: string;
    manufacturer?: string;
    isPhysicalDevice?: boolean;
    screenWidthPoints: number;
    screenHeightPoints: number;
    pixelRatio: number;
  };
  locale: { languageTag?: string; timeZone?: string };
  accessibility: { fontScale: number; colorScheme?: string; isReduceMotionEnabled?: boolean; isScreenReaderEnabled?: boolean };
  network: { type?: string; isConnected?: boolean; isInternetReachable?: boolean };
  notifications: {
    permissionStatus: string;
    enabledAlertCategoryCount: number;
    interestCount: number;
    isQuietHoursEnabled: boolean;
    deliveryMode: string;
  };
}

/** 서버로 보내는 report 칸 (진단을 끄면 diagnostics 없음) */
export interface FeedbackReportPayload {
  categoryCode?: string;
  message: string;
  replyEmail?: string;
  installationId: string;
  app: { version: string; buildNumber?: string };
  device: { platform: string; osVersion?: string; model?: string };
  errorCode?: string;
  screenPath?: string;
  diagnostics?: FeedbackDiagnostics;
}

/** 붙인 사진 1장 (줄인 JPEG 기기 파일): 주소, 가로·세로 */
export interface FeedbackImageAttachment {
  uri: string;
  width: number;
  height: number;
}

/** 접수 결과: 제보 번호, 저장한 사진 수 */
export interface FeedbackSubmitResult {
  feedbackId: number;
  storedImageCount: number;
}

/** 보관함 항목 (못 보낸 제보): 기기 안 번호, 보낼 값, 사진, 시도 횟수, 넣은 시각 */
export interface PendingFeedback {
  localId: string;
  report: FeedbackReportPayload;
  images: FeedbackImageAttachment[];
  attemptCount: number;
  queuedAt: string;
}

/** 서버 종류 목록 응답 > 종류 (모양이 틀린 항목은 뺌) */
export function toFeedbackCategories(value: unknown): FeedbackCategory[] {
  if (!Array.isArray(value)) return [];
  return value.flatMap((item) =>
    isObject(item) && typeof item.code === 'string' && typeof item.name === 'string'
      ? [{ code: item.code, name: item.name, description: typeof item.description === 'string' ? item.description : '', isBugReport: item.isBugReport === true }]
      : [],
  );
}

/** 저장된 보관함 > 항목 (깨진 항목은 버림) */
export function toPendingFeedbacks(value: unknown): PendingFeedback[] {
  if (!Array.isArray(value)) return [];
  return value.filter(
    (item): item is PendingFeedback =>
      isObject(item) &&
      typeof item.localId === 'string' &&
      isObject(item.report) &&
      Array.isArray(item.images) &&
      typeof item.attemptCount === 'number' &&
      typeof item.queuedAt === 'string',
  );
}
