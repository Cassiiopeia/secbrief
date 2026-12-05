/**
 * 크래시 수집(Firebase Crashlytics) 단일 지점: 치명적이지 않은 JS 오류 > 가린 글로 보고
 * 네이티브 크래시·치명적 JS 오류는 SDK 가 스스로 수집. 개발 빌드는 수집 끔(firebase.json), 사용자 식별값은 넣지 않음
 */
import { getCrashlytics, recordError } from '@react-native-firebase/crashlytics';

import { MAXIMUM_ERROR_STACK_LENGTH, toSafeDiagnosticText } from './diagnostic-text-masking';

export function reportNonFatalError(error: unknown): void {
  try {
    recordError(getCrashlytics(), toMaskedError(error));
  } catch {
    // Firebase 설정 없는 빌드: 보고 실패가 앱 오류를 더 만들지 않게
  }
}

// 오류 문구·스택의 이메일·토큰 가림
function toMaskedError(error: unknown): Error {
  const original = error instanceof Error ? error : new Error(String(error));
  const masked = new Error(toSafeDiagnosticText(original.message));
  masked.name = toSafeDiagnosticText(original.name);
  masked.stack = toSafeDiagnosticText(original.stack ?? '', MAXIMUM_ERROR_STACK_LENGTH);
  return masked;
}
