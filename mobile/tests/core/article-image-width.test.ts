/**
 * 기사 이미지 요청 폭 (#152): 그려질 폭 > 서버 사본 폭, 주소 조립
 */
import { toArticleImageRequestWidthPixels, toSizedArticleImageUrl } from '@/core/config/article-image-width';

const IMAGE_URL = 'https://api.example.test/api/v1/articles/1703/image';

test.each([
  [1, 240],
  [174, 240],
  [240, 240],
  [241, 480],
  [480, 480],
])('그려질 폭 %ipx > 사본 폭 %ipx (그 이상인 가장 작은 사본)', (displayWidthPixels, expectedWidthPixels) => {
  expect(toArticleImageRequestWidthPixels(displayWidthPixels)).toBe(expectedWidthPixels);
});

test.each([0, -1, Number.NaN, 481, 1200])('사본보다 넓거나 폭을 모르면(%p) 저장본 (폭 없음)', (displayWidthPixels) => {
  expect(toArticleImageRequestWidthPixels(displayWidthPixels)).toBeUndefined();
});

test('목록 썸네일 58pt x 3배 > width=240', () => {
  expect(toSizedArticleImageUrl(IMAGE_URL, 58, 3)).toBe(`${IMAGE_URL}?width=240`);
});

test('중간 카드 150pt x 3배 > width=480, 소수 폭은 올림 (160.2pt x 3 = 481 > 저장본)', () => {
  expect(toSizedArticleImageUrl(IMAGE_URL, 150, 3)).toBe(`${IMAGE_URL}?width=480`);
  expect(toSizedArticleImageUrl(IMAGE_URL, 160.2, 3)).toBe(IMAGE_URL);
});

test('큰 카드·상세(358pt x 2배)는 원래 주소 그대로 (상세와 캐시 공유)', () => {
  expect(toSizedArticleImageUrl(IMAGE_URL, 358, 2)).toBe(IMAGE_URL);
});

test('이미 쿼리가 있는 주소는 & 로 이어 붙임', () => {
  expect(toSizedArticleImageUrl(`${IMAGE_URL}?v=2`, 58, 3)).toBe(`${IMAGE_URL}?v=2&width=240`);
});
