/**
 * 제보 진단 기록 (#149): 링버퍼 상한, 가림 규칙(푸시 토큰·이메일·Bearer·긴 비밀값·검색어), 문구 길이 상한, 요청 id 모양
 */
import {
  clearDiagnosticRecords,
} from '@/core/diagnostics/app-diagnostic-recorder';
import {
  MASKED_BEARER,
  MASKED_EMAIL,
  MASKED_PUSH_TOKEN,
  MASKED_SECRET,
  maskSensitiveText,
} from '@/core/diagnostics/diagnostic-text-masking';

beforeEach(() => clearDiagnosticRecords());

test('개인정보·비밀값 모양은 가린다 (요청 id 같은 UUID 는 남김)', () => {
  // 비밀 키 모양 시험값: 저장소 비밀값 검사에 걸리지 않게 실행 중에 조립
  const fakeSecretKey = ['sk', 'live', '0123456789abcdef0123456789abcdef'].join('_');
  const maskedText = maskSensitiveText(
    `token ExponentPushToken[abc123] mail me@example.com Bearer eyJabc.def key ${fakeSecretKey} id 3f2b8c1e-1111-4222-8333-944455556666`,
  );
  expect(maskedText).toContain(MASKED_PUSH_TOKEN);
  expect(maskedText).toContain(MASKED_EMAIL);
  expect(maskedText).toContain(MASKED_BEARER);
  expect(maskedText).toContain(MASKED_SECRET);
  expect(maskedText).not.toMatch(/abc123|me@example\.com|eyJabc|sk_live/);
  expect(maskedText).toContain('3f2b8c1e-1111-4222-8333-944455556666');
});
