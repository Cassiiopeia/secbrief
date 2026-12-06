/**
 * 주제 커버 자산 규격 (#125): 목록 파일과 폴더 일치, 주제마다 2~3장, WebP 2:1, 크기 상한, 불러오는 곳은 한 곳
 */
import * as fs from 'fs';
import * as path from 'path';

const COVER_FOLDER = path.join(__dirname, '../../assets/topic-covers');
const SOURCES_FILE = path.join(__dirname, '../../src/design/components/sb-topic-cover-sources.ts');
const SOURCE_ROOT = path.join(__dirname, '../../src');
// 커버 한 장 최대 크기 (60KB: 45장 합쳐 2.7MB 안쪽)
const MAXIMUM_COVER_BYTES = 60 * 1024;
// 커버 한 장 픽셀 크기 (2:1, 큰 카드 그림 자리 3배 안팎)
const COVER_WIDTH_PIXELS = 960;
const COVER_HEIGHT_PIXELS = 480;
// 주제 하나당 장 수 범위 (이웃 기사끼리 같은 그림이 겹치지 않게)
const MINIMUM_VARIANTS_PER_TOPIC = 2;
const MAXIMUM_VARIANTS_PER_TOPIC = 3;
// 주제 수 (기존 9개 + 신규 6개, #318)
const TOPIC_COUNT = 15;

const sourcesFileText = fs.readFileSync(SOURCES_FILE, 'utf-8');
const requiredFileNames = [...sourcesFileText.matchAll(/require\('@\/assets\/topic-covers\/([^']+)'\)/g)].map((match) => match[1]);

/** VP8X 확장 WebP 머리 > 너비·높이 (각 24비트, 1 을 뺀 값으로 저장됨) */
function readWebpCanvasSize(fileBytes: Buffer): { width: number; height: number } {
  return { width: fileBytes.readUIntLE(24, 3) + 1, height: fileBytes.readUIntLE(27, 3) + 1 };
}

describe('주제 커버 자산', () => {
  test('목록에 적힌 그림과 폴더의 그림이 같다 (빠진 파일·남는 파일 없음)', () => {
    expect([...requiredFileNames].sort()).toEqual(fs.readdirSync(COVER_FOLDER).sort());
  });

  test('주제마다 2~3장이고 같은 그림을 두 번 적지 않는다', () => {
    const topicBlocks = [...sourcesFileText.matchAll(/^ {2}(\w+): \[([\s\S]*?)\],$/gm)];
    expect(topicBlocks).toHaveLength(TOPIC_COUNT);
    for (const [, , blockText] of topicBlocks) {
      const fileCount = [...blockText.matchAll(/require\(/g)].length;
      expect(fileCount).toBeGreaterThanOrEqual(MINIMUM_VARIANTS_PER_TOPIC);
      expect(fileCount).toBeLessThanOrEqual(MAXIMUM_VARIANTS_PER_TOPIC);
    }
    expect(new Set(requiredFileNames).size).toBe(requiredFileNames.length);
  });

  test.each(requiredFileNames)('%s 는 투명 WebP 960x480 이고 60KB 이하다', (fileName) => {
    const fileBytes = fs.readFileSync(path.join(COVER_FOLDER, fileName));
    expect(fileBytes.subarray(0, 4).toString('ascii')).toBe('RIFF');
    expect(fileBytes.subarray(8, 12).toString('ascii')).toBe('WEBP');
    // 투명 판정: 확장 머리(VP8X)의 알파 비트
    expect(fileBytes.subarray(12, 16).toString('ascii')).toBe('VP8X');
    expect(fileBytes[20] & 0x10).toBe(0x10);
    expect(readWebpCanvasSize(fileBytes)).toEqual({ width: COVER_WIDTH_PIXELS, height: COVER_HEIGHT_PIXELS });
    expect(fileBytes.length).toBeLessThanOrEqual(MAXIMUM_COVER_BYTES);
  });

  test('커버 폴더는 sb-topic-cover-sources.ts 한 곳에서만 불러온다', () => {
    const requiringFiles = fs
      .readdirSync(SOURCE_ROOT, { withFileTypes: true, recursive: true })
      .filter((entry) => entry.isFile() && /\.tsx?$/.test(entry.name))
      .map((entry) => path.join(entry.parentPath, entry.name))
      .filter((filePath) => fs.readFileSync(filePath, 'utf-8').includes('assets/topic-covers/'));
    expect(requiringFiles).toEqual([SOURCES_FILE]);
  });
});
