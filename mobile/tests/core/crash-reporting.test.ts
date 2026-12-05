/**
 * 크래시 수집 연결 (#268): 치명적이지 않은 전역 오류만 보고, 오류 글은 가림, 보고 실패는 삼킴
 */
import { recordError } from '@react-native-firebase/crashlytics';

import { reportNonFatalError } from '@/core/diagnostics/crash-reporter';
import { MASKED_EMAIL } from '@/core/diagnostics/diagnostic-text-masking';

jest.mock('@react-native-firebase/crashlytics', () => ({ getCrashlytics: jest.fn(() => ({})), recordError: jest.fn() }));

const recordErrorMock = jest.mocked(recordError);

beforeEach(() => recordErrorMock.mockReset());

test('오류 글의 이메일은 가려서 보고한다', () => {
  reportNonFatalError(new Error('failed for someone@example.com'));
  expect(recordErrorMock.mock.calls[0][1].message).toBe(`failed for ${MASKED_EMAIL}`);
});

test('전역 처리기: 치명적이지 않은 오류만 보고하고 원래 처리기는 항상 부른다', () => {
  const originalHandler = jest.fn();
  let installedHandler: (error: unknown, isFatal?: boolean) => void = originalHandler;
  (globalThis as { ErrorUtils?: unknown }).ErrorUtils = {
    getGlobalHandler: () => originalHandler,
    setGlobalHandler: (handler: typeof installedHandler) => {
      installedHandler = handler;
    },
  };
  jest.isolateModules(() => {
    require('@/core/diagnostics/install-diagnostic-capture').installDiagnosticCapture();
    const isolatedRecordError = jest.mocked(require('@react-native-firebase/crashlytics').recordError);
    installedHandler(new Error('minor'), false);
    installedHandler(new Error('fatal'), true);
    expect(isolatedRecordError).toHaveBeenCalledTimes(1);
  });
  expect(originalHandler).toHaveBeenCalledTimes(2);
});

test('보고가 실패해도 예외를 내지 않는다', () => {
  recordErrorMock.mockImplementation(() => {
    throw new Error('no firebase app');
  });
  expect(() => reportNonFatalError('boom')).not.toThrow();
});
