import { toMonoHangulWeight, toMonoTextRuns } from '@/design/components/sb-mono-hangul-runs';
import { sbFontFamily, sbTypography } from '@/design/tokens/sb-typography';

describe('고정폭 글자 안 한글 덩어리 (#182)', () => {
  test('숫자·기호는 고정폭, 한글 낱말과 사이 빈칸은 한 덩어리', () => {
    expect(toMonoTextRuns('1시간 전')).toEqual([
      { text: '1', isHangul: false },
      { text: '시간 전', isHangul: true },
    ]);
    expect(toMonoTextRuns('2026.11.30 14:12 · 3일 전')).toEqual([
      { text: '2026.11.30 14:12 · 3', isHangul: false },
      { text: '일 전', isHangul: true },
    ]);
    expect(toMonoTextRuns('08:48')).toEqual([{ text: '08:48', isHangul: false }]);
    expect(toMonoTextRuns('').length).toBe(0);
  });

  test('고정폭 글꼴 글자만 한글 굵기를 고름 (시각 줄은 고정폭)', () => {
    expect(toMonoHangulWeight(sbTypography.timeLabel.fontFamily)).toBe('regular');
    expect(toMonoHangulWeight(sbFontFamily.monoBold)).toBe('bold');
    expect(toMonoHangulWeight(sbTypography.body.fontFamily)).toBeUndefined();
  });
});
