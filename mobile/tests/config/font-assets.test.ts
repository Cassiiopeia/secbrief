/**
 * 글꼴 자산 규격 (#133): 글꼴 이름 = 파일 이름 = PostScript 이름, 내장 목록·웹 목록 일치, 서브셋 크기 상한, OFL 라이선스 동봉
 * 이름이 어긋나면 iOS(PostScript)·Android(파일 이름) 중 한쪽만 기본 글꼴로 보임
 */
import * as fs from 'fs';
import * as path from 'path';

import { sbFontFamily } from '../../src/design/tokens/sb-typography';

const FONT_FOLDER = path.join(__dirname, '../../assets/fonts');
const APP_CONFIG_PATH = path.join(__dirname, '../../app.json');
const WEB_FONT_SOURCES_PATH = path.join(__dirname, '../../src/design/theme/sb-font-sources.web.ts');
const NATIVE_FONT_SOURCES_PATH = path.join(__dirname, '../../src/design/theme/sb-font-sources.ts');
// 서브셋 한 개 최대 크기 (600KB: 원본 2.6MB 의 KS X 1001 서브셋이 약 550KB)
const MAXIMUM_FONT_BYTES = 600 * 1024;
// 글꼴과 함께 배포해야 하는 라이선스 (OFL 1.1)
const LICENSE_FILE_NAMES = ['D2Coding-OFL.txt', 'Pretendard-OFL.txt'];
// OFL 예약 글꼴 이름: 서브셋(수정본) 이름표에 남으면 안 됨
const RESERVED_FONT_NAMES = ['Pretendard', 'D2Coding'];
// 이름표 번호: 6 PostScript 이름, 1 글꼴 묶음 이름
const POSTSCRIPT_NAME_ID = 6;
const FAMILY_NAME_ID = 1;

const fontFileNames = fs.readdirSync(FONT_FOLDER).filter((fileName) => /\.(ttf|otf)$/.test(fileName));
const toFamilyName = (fileName: string) => fileName.replace(/\.(ttf|otf)$/, '');

/** 글꼴 파일 > 이름표 (이름 번호 > 글자 목록). TrueType·OpenType 공통 'name' 표만 읽음 */
function readNameTable(fontBytes: Buffer): Map<number, string[]> {
  const tableCount = fontBytes.readUInt16BE(4);
  const namesById = new Map<number, string[]>();
  for (let tableIndex = 0; tableIndex < tableCount; tableIndex++) {
    const recordOffset = 12 + tableIndex * 16;
    if (fontBytes.toString('ascii', recordOffset, recordOffset + 4) !== 'name') continue;
    const tableOffset = fontBytes.readUInt32BE(recordOffset + 8);
    const nameCount = fontBytes.readUInt16BE(tableOffset + 2);
    const stringOffset = tableOffset + fontBytes.readUInt16BE(tableOffset + 4);
    for (let nameIndex = 0; nameIndex < nameCount; nameIndex++) {
      const nameOffset = tableOffset + 6 + nameIndex * 12;
      const platformId = fontBytes.readUInt16BE(nameOffset);
      const nameId = fontBytes.readUInt16BE(nameOffset + 6);
      const length = fontBytes.readUInt16BE(nameOffset + 8);
      const start = stringOffset + fontBytes.readUInt16BE(nameOffset + 10);
      const raw = fontBytes.subarray(start, start + length);
      // 플랫폼 3(Windows)·0(Unicode)은 UTF-16BE, 1(Mac)은 한 바이트 글자
      const text = platformId === 1 ? raw.toString('latin1') : Buffer.from(raw).swap16().toString('utf16le');
      namesById.set(nameId, [...(namesById.get(nameId) ?? []), text]);
    }
  }
  return namesById;
}

describe('글꼴 자산 (#133)', () => {
  test('글꼴 토큰과 폴더의 글꼴 파일이 같다 (빠진 파일·남는 파일 없음)', () => {
    expect(fontFileNames.map(toFamilyName).sort()).toEqual(Object.values(sbFontFamily).sort());
  });

  test.each(fontFileNames)('%s: PostScript 이름이 파일 이름과 같고 예약 글꼴 이름이 없다', (fileName) => {
    const namesById = readNameTable(fs.readFileSync(path.join(FONT_FOLDER, fileName)));
    expect(new Set(namesById.get(POSTSCRIPT_NAME_ID))).toEqual(new Set([toFamilyName(fileName)]));
    const allNames = [...namesById.values()].flat().join('\n');
    for (const reservedName of RESERVED_FONT_NAMES) expect(allNames).not.toContain(reservedName);
    expect(namesById.get(FAMILY_NAME_ID)?.length).toBeGreaterThan(0);
  });

  test.each(fontFileNames)('%s 는 서브셋 크기 상한(600KB) 이하다', (fileName) => {
    expect(fs.statSync(path.join(FONT_FOLDER, fileName)).size).toBeLessThanOrEqual(MAXIMUM_FONT_BYTES);
  });

  test('네이티브 내장 목록(app.json expo-font)이 글꼴 폴더 전체다', () => {
    const plugins: unknown[] = JSON.parse(fs.readFileSync(APP_CONFIG_PATH, 'utf-8')).expo.plugins;
    const fontPlugin = plugins.find((plugin) => Array.isArray(plugin) && plugin[0] === 'expo-font') as [string, { fonts: string[] }];
    expect(fontPlugin[1].fonts.map((fontPath) => path.basename(fontPath)).sort()).toEqual([...fontFileNames].sort());
  });

  test('웹 목록은 글꼴 폴더 전체, 네이티브 목록은 비어 있다 (내장 글꼴을 번들에 또 담지 않음)', () => {
    const webRequired = [...fs.readFileSync(WEB_FONT_SOURCES_PATH, 'utf-8').matchAll(/require\('@\/assets\/fonts\/([^']+)'\)/g)].map((match) => match[1]);
    expect(webRequired.sort()).toEqual([...fontFileNames].sort());
    expect(fs.readFileSync(NATIVE_FONT_SOURCES_PATH, 'utf-8')).not.toMatch(/require\(/);
  });

  test('OFL 라이선스가 글꼴과 함께 있다', () => {
    for (const licenseFileName of LICENSE_FILE_NAMES) {
      expect(fs.readFileSync(path.join(FONT_FOLDER, licenseFileName), 'utf-8')).toContain('SIL Open Font License, Version 1.1');
    }
  });

  test('글꼴을 기다리며 첫 화면을 막지 않는다 (시작 화면 붙잡기·글꼴 대기 return null 없음)', () => {
    const rootLayoutSource = fs.readFileSync(path.join(__dirname, '../../src/app/_layout.tsx'), 'utf-8');
    expect(rootLayoutSource).not.toMatch(/preventAutoHideAsync|areFontsLoaded|return null/);
  });
});
