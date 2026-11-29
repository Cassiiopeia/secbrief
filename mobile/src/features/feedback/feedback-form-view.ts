/**
 * 의견 보내기 화면 값 (#149): 입력 검증(내용·이메일·사진 수), 진단 정보 펼쳐 보기 줄, 결과 안내 문구
 * 길이·장수 상한은 서버 FeedbackSubmissionPolicy 와 같게
 */
import type { FeedbackDiagnostics } from '@/data/models/feedback';

export const MAXIMUM_FEEDBACK_MESSAGE_LENGTH = 2000;
export const MAXIMUM_REPLY_EMAIL_LENGTH = 254;
export const MAXIMUM_FEEDBACK_IMAGE_COUNT = 3;
// 이메일 모양 (서버와 같은 느슨한 검사)
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** 화면 입력값 */
export interface FeedbackFormInput {
  message: string;
  replyEmail: string;
  imageCount: number;
}

/** 입력 판정: 보낼 수 있는지, 칸별 오류 문구 */
export interface FeedbackFormCheck {
  canSubmit: boolean;
  messageErrorText?: string;
  replyEmailErrorText?: string;
}

export function checkFeedbackForm(input: FeedbackFormInput): FeedbackFormCheck {
  const trimmedMessage = input.message.trim();
  const trimmedEmail = input.replyEmail.trim();
  const isMessageTooLong = trimmedMessage.length > MAXIMUM_FEEDBACK_MESSAGE_LENGTH;
  const isEmailInvalid = trimmedEmail.length > 0 && (!EMAIL_PATTERN.test(trimmedEmail) || trimmedEmail.length > MAXIMUM_REPLY_EMAIL_LENGTH);
  return {
    canSubmit: trimmedMessage.length > 0 && !isMessageTooLong && !isEmailInvalid && input.imageCount <= MAXIMUM_FEEDBACK_IMAGE_COUNT,
    messageErrorText: isMessageTooLong ? `${MAXIMUM_FEEDBACK_MESSAGE_LENGTH}자 안으로 줄여 주세요` : undefined,
    replyEmailErrorText: isEmailInvalid ? '이메일 주소 모양을 확인해 주세요 (예: name@example.com)' : undefined,
  };
}

/** 남은 사진 장수 */
export function toRemainingImageCount(imageCount: number): number {
  return Math.max(0, MAXIMUM_FEEDBACK_IMAGE_COUNT - imageCount);
}

// 알림 권한 값 5개 > 화면 이름 (보내는 값은 원문 그대로)
const PERMISSION_STATUS_LABELS: Record<string, string> = {
  granted: '허용',
  provisional: '조용히 허용',
  denied: '거부',
  undetermined: '묻기 전',
  unavailable: '쓸 수 없음',
};
// 연결 종류 (expo-network NetworkStateType) > 화면 이름, 그 밖은 원문
const NETWORK_TYPE_LABELS: Record<string, string> = {
  WIFI: '와이파이',
  CELLULAR: '모바일 데이터',
  ETHERNET: '유선',
  NONE: '연결 없음',
  UNKNOWN: '알 수 없음',
};

/** 진단 펼쳐 보기 1줄: 이름, 보내는 값 */
export interface DiagnosticsPreviewLine {
  label: string;
  value: string;
}

/** 진단 정보 > 펼쳐 보기 줄 (무엇이 가는지 사람이 읽는 말로) */
export function toDiagnosticsPreviewLines(diagnostics: FeedbackDiagnostics): DiagnosticsPreviewLine[] {
  const { app, device, locale, accessibility, network, notifications } = diagnostics;
  return [
    { label: '앱', value: `${app.version}${app.buildNumber === undefined ? '' : ` (${app.buildNumber})`}` },
    { label: '기기', value: [device.platform, device.osVersion, device.model].filter(Boolean).join(' · ') },
    { label: '언어·시간대', value: [locale.languageTag, locale.timeZone].filter(Boolean).join(' · ') },
    {
      label: '화면 설정',
      value: `글자 ${accessibility.fontScale}배 · ${accessibility.colorScheme === 'dark' ? '어둡게' : '밝게'}${accessibility.isReduceMotionEnabled === true ? ' · 동작 줄이기' : ''}`,
    },
    { label: '네트워크', value: network.type === undefined ? '알 수 없음' : (NETWORK_TYPE_LABELS[network.type] ?? network.type) },
    {
      label: '알림 설정',
      value: `권한 ${PERMISSION_STATUS_LABELS[notifications.permissionStatus] ?? notifications.permissionStatus} · 알림 종류 ${notifications.enabledAlertCategoryCount}개 · 관심 기술 ${notifications.interestCount}개 · 방해 금지 ${notifications.isQuietHoursEnabled ? '켬' : '끔'}`,
    },
    { label: '화면 이동', value: `최근 ${diagnostics.breadcrumbs.length}곳` },
    { label: 'API 호출', value: `최근 ${diagnostics.apiCalls.length}건 (주소·상태·걸린 시간·요청 id, 검색어는 길이만)` },
    { label: '앱 기록', value: `경고·오류 ${diagnostics.logs.length}줄 · JS 오류 ${diagnostics.jsErrors.length}건` },
  ];
}

// 화면 경로 중 이름으로 보여 줄 것 (홈 탭 경로 / 는 사람이 읽기 어려움)
const HOME_SCREEN_PATH = '/';
const HOME_SCREEN_LABEL = '홈';

/** 오류 화면에서 연 제보 안내: 에러 코드·화면을 조사 없이 나눠 씀 (#162, 예: 이 오류 정보를 함께 보내요 · APP_NETWORK · 화면 홈) */
export function toErrorAttachmentNotice(errorCode: string, screenPath?: string): string {
  const screenLabel = screenPath === undefined ? undefined : screenPath === HOME_SCREEN_PATH ? HOME_SCREEN_LABEL : screenPath;
  return ['이 오류 정보를 함께 보내요', errorCode, screenLabel === undefined ? undefined : `화면 ${screenLabel}`].filter(Boolean).join(' · ');
}

/** 진단을 꺼도 늘 가는 값 안내 */
export const ALWAYS_SENT_NOTE = '앱 버전, OS, 에러 코드는 문제를 나누려고 늘 함께 보내요. 푸시 토큰과 검색어는 보내지 않아요.';
