/**
 * 소식 그림 규칙: 실제 대표 이미지 우선, 없음·실패면 큰 카드는 주제 커버(#125) · 목록 행은 글만(제목 전체), 기사 자리에 납작한 커버 도형 금지
 */
import * as fs from 'fs';
import * as path from 'path';

import { toSbArticleTitleMaximumLines, toSbShownArticleImageUrl } from '../../src/design/components/sb-article-image-layout';

const SOURCE_ROOT = path.join(__dirname, '../../src');
// 기사 한 건을 그림과 함께 보여 주는 부품·화면 (납작한 커버 도형 SbCoverArt 금지)
const ARTICLE_IMAGE_SOURCE_PATHS = [
  'design/components/sb-article-image.tsx',
  'design/components/sb-article-row.tsx',
  'design/components/sb-headline-card.tsx',
  'design/components/sb-stream-rail.tsx',
  'design/components/sb-urgent-tile.tsx',
  'features/article-detail/article-detail-screen.tsx',
];
// 큰 카드 2종: 그림 자리를 늘 SbArticleCover 로 채움 (이미지 > 주제 커버)
const BIG_CARD_SOURCE_PATHS = ['design/components/sb-headline-card.tsx', 'design/components/sb-urgent-tile.tsx'];
// 목록 행·상세 머리: 주제 커버 없이 실제 이미지만
const IMAGE_ONLY_SOURCE_PATHS = [
  'design/components/sb-article-row.tsx',
  'design/components/sb-stream-rail.tsx',
  'features/article-detail/article-detail-screen.tsx',
];

const readSource = (relativePath: string): string => fs.readFileSync(path.join(SOURCE_ROOT, relativePath), 'utf-8');

test('보일 이미지: 주소가 없거나 불러오기 실패한 주소면 없음, 주소가 바뀌면 다시 보임', () => {
  expect(toSbShownArticleImageUrl(undefined, undefined)).toBeUndefined();
  expect(toSbShownArticleImageUrl('https://example.com/a.webp', undefined)).toBe('https://example.com/a.webp');
  expect(toSbShownArticleImageUrl('https://example.com/a.webp', 'https://example.com/a.webp')).toBeUndefined();
  expect(toSbShownArticleImageUrl('https://example.com/b.webp', 'https://example.com/a.webp')).toBe('https://example.com/b.webp');
});

test('제목 줄 수: 이미지가 있으면 배치 제한, 없으면 제한 없음 (제목 전체)', () => {
  expect(toSbArticleTitleMaximumLines(true, 3)).toBe(3);
  expect(toSbArticleTitleMaximumLines(false, 3)).toBeUndefined();
});

test.each(ARTICLE_IMAGE_SOURCE_PATHS)('%s: 기사 그림 자리에 납작한 커버 도형을 쓰지 않음', (relativePath) => {
  expect(readSource(relativePath)).not.toMatch(/SbCoverArt|sb-cover-art|coverKind/);
});

test('큰 카드 그림 자리: 실제 이미지가 없으면(불러오기 실패 포함) 주제 커버', () => {
  const articleImageSource = readSource('design/components/sb-article-image.tsx');
  expect(articleImageSource).toMatch(/shownImageUrl === undefined \? <SbTopicCover/);
});

test.each(BIG_CARD_SOURCE_PATHS)('%s: 그림 자리를 늘 SbArticleCover 로 채움 (글만 있는 배치 없음)', (relativePath) => {
  const source = readSource(relativePath);
  expect(source).toMatch(/<SbArticleCover imageUrl=\{\w+\} topicCover=\{topicCover\} \/>/);
  expect(source).not.toMatch(/useSbArticleImageState|toSbArticleTitleMaximumLines/);
});

test.each(IMAGE_ONLY_SOURCE_PATHS)('%s: 주제 커버를 쓰지 않음 (이미지 없으면 글만)', (relativePath) => {
  const source = readSource(relativePath);
  expect(source).not.toMatch(/SbTopicCover|SbArticleCover|topicCover/);
  expect(source).toMatch(/useSbArticleImageState/);
});
