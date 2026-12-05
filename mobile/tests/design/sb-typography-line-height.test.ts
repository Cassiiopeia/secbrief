/**
 * 글자 잘림 방지 규칙 (#244): 글자 토큰 줄높이 >= 글꼴 기본 줄높이, 줄높이·글자 크기는 글자 토큰 한 곳에서만
 * 줄높이가 글꼴 기본값보다 낮으면 iOS 는 글자 위, Android 는 글자 아래가 칸 밖으로 나가 잘림
 */
import * as fs from 'fs';
import * as path from 'path';

import { sbTypography } from '../../src/design/tokens/sb-typography';

const FONT_FOLDER = path.join(__dirname, '../../assets/fonts');
const SOURCE_ROOT = path.join(__dirname, '../../src');
// 줄높이·글자 크기를 정해도 되는 유일한 파일 (src 기준)
const TYPOGRAPHY_TOKEN_FILE = 'design/tokens/sb-typography.ts';
// 예외 목록: 파일 > 이유. 비어 있는 것이 정상이며 추가할 때 이유를 적는다
const LINE_HEIGHT_DEFINITION_EXCEPTIONS: Record<string, string> = {};

/** 글꼴 파일 > 표 이름별 시작 위치 (TrueType·OpenType 공통 표 목록) */
function readTableOffsets(fontBytes: Buffer): Map<string, number> {
  const tableCount = fontBytes.readUInt16BE(4);
  const offsetByTag = new Map<string, number>();
  for (let tableIndex = 0; tableIndex < tableCount; tableIndex++) {
    const recordOffset = 12 + tableIndex * 16;
    offsetByTag.set(fontBytes.toString('ascii', recordOffset, recordOffset + 4), fontBytes.readUInt32BE(recordOffset + 8));
  }
  return offsetByTag;
}

/**
 * 글꼴 파일 > 기본 줄높이 배율 (em): (ascent + descent + lineGap) / unitsPerEm
 * iOS UIFont.lineHeight·Android 글꼴 높이와 같은 hhea 값
 */
function readNaturalLineHeightRatio(fontFileName: string): number {
  const fontBytes = fs.readFileSync(path.join(FONT_FOLDER, fontFileName));
  const offsetByTag = readTableOffsets(fontBytes);
  const headOffset = offsetByTag.get('head')!;
  const hheaOffset = offsetByTag.get('hhea')!;
  // head: unitsPerEm 는 18바이트 뒤, hhea: ascender 4 · descender 6 · lineGap 8 바이트 뒤
  const unitsPerEm = fontBytes.readUInt16BE(headOffset + 18);
  const ascender = fontBytes.readInt16BE(hheaOffset + 4);
  const descender = fontBytes.readInt16BE(hheaOffset + 6);
  const lineGap = fontBytes.readInt16BE(hheaOffset + 8);
  return (ascender - descender + lineGap) / unitsPerEm;
}

/** 글꼴 이름 > 파일 이름 (글꼴 이름 = 파일 이름, .ttf 또는 .otf) */
function toFontFileName(fontFamily: string): string {
  const fileName = fs.readdirSync(FONT_FOLDER).find((name) => name.replace(/\.(ttf|otf)$/, '') === fontFamily);
  if (fileName === undefined) throw new Error(`글꼴 파일 없음: ${fontFamily}`);
  return fileName;
}

/** 폴더 아래 모든 .ts / .tsx 파일 (src 기준 상대 경로) */
function listSourceFiles(): string[] {
  return fs.readdirSync(SOURCE_ROOT, { withFileTypes: true, recursive: true })
    .filter((entry) => entry.isFile() && /\.tsx?$/.test(entry.name))
    .map((entry) => path.relative(SOURCE_ROOT, path.join(entry.parentPath, entry.name)));
}

describe('글자 잘림 방지 (#244)', () => {
  // 기기 글자 확대는 글자 크기·줄높이를 같은 배율로 키움 > 기본 크기 비율만 보면 확대 한도에서도 같음
  test.each(Object.entries(sbTypography))('%s: 줄높이가 글꼴 기본 줄높이 이상이다', (_, typography) => {
    const naturalLineHeightRatio = readNaturalLineHeightRatio(toFontFileName(typography.fontFamily));
    expect(typography.lineHeight).toBeGreaterThanOrEqual(typography.fontSize * naturalLineHeightRatio);
  });

  test('줄높이·글자 크기 값은 글자 토큰 파일에서만 정한다 (읽어 쓰는 sbTypography.x.lineHeight 는 허용)', () => {
    const violations = listSourceFiles()
      .filter((file) => file !== TYPOGRAPHY_TOKEN_FILE && !(file in LINE_HEIGHT_DEFINITION_EXCEPTIONS))
      .filter((file) =>
        fs.readFileSync(path.join(SOURCE_ROOT, file), 'utf-8')
          .split('\n')
          .some((line) => !line.trim().startsWith('//') && /\b(lineHeight|fontSize)\s*:/.test(line)),
      );
    expect(violations).toEqual([]);
  });
});
