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
