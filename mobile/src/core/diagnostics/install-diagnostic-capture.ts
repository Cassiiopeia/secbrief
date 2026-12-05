/**
 * 진단 가로채기 설치 (앱 시작 때 1번): console.warn·error > 로그, 전역 JS 오류 > JS 오류 (원래 처리는 그대로 이어 부름)
 * 치명적이지 않은 전역 오류는 크래시 수집에도 보냄. 웹은 window error·unhandledrejection 도 받음
 */
import { recordJsError, recordLog } from './app-diagnostic-recorder';
import { reportNonFatalError } from './crash-reporter';

// React Native 전역 오류 처리기 (ErrorUtils, 타입 선언이 없는 전역)
interface ReactNativeErrorUtils {
  getGlobalHandler(): (error: unknown, isFatal?: boolean) => void;
  setGlobalHandler(handler: (error: unknown, isFatal?: boolean) => void): void;
}

let isInstalled = false;

export function installDiagnosticCapture(): void {
  if (isInstalled) return;
  isInstalled = true;
  wrapConsole('warn');
  wrapConsole('error');
  wrapGlobalErrorHandler();
  listenWebErrors();
}

// 원래 출력은 그대로 + 기록 (인자를 글자로 이어 붙임)
function wrapConsole(level: 'warn' | 'error'): void {
  const originalConsoleMethod = console[level];
  console[level] = (...consoleArguments: unknown[]) => {
    recordLog(level, consoleArguments.map(toLogText).join(' '));
    originalConsoleMethod(...consoleArguments);
  };
}

function wrapGlobalErrorHandler(): void {
  const errorUtils = (globalThis as { ErrorUtils?: ReactNativeErrorUtils }).ErrorUtils;
  if (errorUtils === undefined) return;
  const originalHandler = errorUtils.getGlobalHandler();
  errorUtils.setGlobalHandler((error, isFatal) => {
    recordJsError(error, isFatal === true);
    // 치명적 오류는 Crashlytics SDK 가 크래시로 수집 (두 번 보고하지 않음)
    if (isFatal !== true) reportNonFatalError(error);
    originalHandler(error, isFatal);
  });
}

function listenWebErrors(): void {
  const webWindow = (globalThis as { window?: { addEventListener?: (name: string, listener: (event: unknown) => void) => void } }).window;
  if (webWindow?.addEventListener === undefined) return;
  webWindow.addEventListener('error', (event) => recordJsError((event as { error?: unknown }).error ?? event, false));
  webWindow.addEventListener('unhandledrejection', (event) => recordJsError((event as { reason?: unknown }).reason, false));
}

function toLogText(value: unknown): string {
  if (typeof value === 'string') return value;
  if (value instanceof Error) return `${value.name}: ${value.message}`;
  try {
    return JSON.stringify(value);
  } catch {
    return String(value);
  }
}
