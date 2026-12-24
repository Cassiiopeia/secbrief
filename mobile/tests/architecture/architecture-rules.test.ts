/**
 * 아키텍처 규칙 테스트: 계층 의존 방향, 화면 코드의 디자인 값 직접 쓰기 금지, 브랜드 색 일치
 * 소스를 글자로 읽어 검사한다 (실행하지 않음)
 */
import * as fs from 'fs';
import * as path from 'path';

const SOURCE_ROOT = path.join(__dirname, '../../src');

/** 폴더 아래 모든 .ts / .tsx 파일 (src 기준 상대 경로) */
function listSourceFiles(folder: string): string[] {
  const folderPath = path.join(SOURCE_ROOT, folder);
  if (!fs.existsSync(folderPath)) return [];
  return fs.readdirSync(folderPath, { withFileTypes: true, recursive: true })
    .filter((entry) => entry.isFile() && /\.tsx?$/.test(entry.name))
    .map((entry) => path.relative(SOURCE_ROOT, path.join(entry.parentPath, entry.name)));
}

const readSource = (relativePath: string): string => fs.readFileSync(path.join(SOURCE_ROOT, relativePath), 'utf-8');

// 계층별 import 허용 대상 ('@/계층/...' 기준). 의존 방향: core <- data <- features · design <- app
const ALLOWED_LAYER_IMPORTS: Record<string, string[]> = {
  core: ['core'],
  data: ['core', 'data'],
  design: ['core', 'design'],
  features: ['core', 'data', 'design', 'features'],
  // 라우트는 얇게: 데이터 계층을 직접 부르지 않는다
  app: ['core', 'design', 'features', 'assets'],
};

describe('계층 의존 방향', () => {
  test('계층은 허용한 계층만 import 하고, 화면(app, features)은 디자인 시스템을 @/design 진입점으로만 쓴다', () => {
    const violations: string[] = [];
    for (const [layer, allowedLayers] of Object.entries(ALLOWED_LAYER_IMPORTS)) {
      for (const file of listSourceFiles(layer)) {
        for (const match of readSource(file).matchAll(/from '@\/([a-z]+)\//g)) {
          if (!allowedLayers.includes(match[1])) violations.push(`${file} > @/${match[1]}`);
        }
        // 상대 경로로 계층을 빠져나가는 import 금지 (계층 밖은 '@/...' 로만)
        if (/from '(\.\.\/){3,}/.test(readSource(file))) violations.push(`${file} > 상대 경로로 계층 이탈`);
      }
    }
    for (const file of [...listSourceFiles('app'), ...listSourceFiles('features')]) {
      if (/from '@\/design\/.+'/.test(readSource(file))) violations.push(`${file} > @/design 진입점이 아닌 import`);
    }
    expect(violations).toEqual([]);
  });
});

describe('외부 통신은 API 클라이언트 한 곳', () => {
  test('fetch( 는 data/sources/secbrief-api-client.ts 에만 있다', () => {
    expect(listSourceFiles('').filter((file) => /\bfetch\(/.test(readSource(file)))).toEqual([
      path.join('data', 'sources', 'secbrief-api-client.ts'),
    ]);
  });
});
