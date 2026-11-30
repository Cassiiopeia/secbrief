import { sbFontFamily } from '../tokens/sb-typography';

/** 고정폭 글자 안 한 덩어리: 글, 한글 덩어리인지 (한글은 비례폭 글꼴로 그림) */
export interface SbMonoTextRun {
  text: string;
  isHangul: boolean;
}

// 한글 덩어리: 한글(음절·자모) 낱말 + 사이 빈칸 (예: "시간 전"), 앞뒤 빈칸은 고정폭 쪽에 남김
const HANGUL_RUN_PATTERN = /[가-힣ㄱ-ㅣ]+(?:\s+[가-힣ㄱ-ㅣ]+)*/g;

/** 고정폭 글자 안 한글 글꼴 굵기 2개 (고정폭 글꼴과 같은 굵기의 비례폭) */
export type SbMonoHangulWeight = 'regular' | 'bold';

// 고정폭 글꼴 > 한글 굵기 (D2Coding 한글은 좌우 여백이 커서 "1시간  전"처럼 빈칸이 두 칸으로 보임)
const HANGUL_WEIGHT_BY_MONO_FAMILY: Record<string, SbMonoHangulWeight> = {
  [sbFontFamily.monoRegular]: 'regular',
  [sbFontFamily.monoBold]: 'bold',
};

/** 고정폭 글꼴이면 한글에 쓸 굵기 (고정폭이 아니면 없음) */
export function toMonoHangulWeight(fontFamily: string | undefined): SbMonoHangulWeight | undefined {
  return fontFamily === undefined ? undefined : HANGUL_WEIGHT_BY_MONO_FAMILY[fontFamily];
}

/** 글 > 고정폭·한글 덩어리 (빈 덩어리 없음, 이어 붙이면 원래 글) */
export function toMonoTextRuns(text: string): SbMonoTextRun[] {
  const runs: SbMonoTextRun[] = [];
  let previousEnd = 0;
  for (const match of text.matchAll(HANGUL_RUN_PATTERN)) {
    const start = match.index ?? 0;
    if (start > previousEnd) runs.push({ text: text.slice(previousEnd, start), isHangul: false });
    runs.push({ text: match[0], isHangul: true });
    previousEnd = start + match[0].length;
  }
  if (previousEnd < text.length) runs.push({ text: text.slice(previousEnd), isHangul: false });
  return runs;
}
