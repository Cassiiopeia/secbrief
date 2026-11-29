/**
 * 기사 이미지 요청 폭 (#152): 그려질 폭 > 서버가 만들어 두는 폭 중 하나 (서버 ArticleImageWidthPolicy 와 같은 값, server-contract.test 가 비교)
 * 허용 폭으로만 요청해 서버 사본·기기 디스크 캐시 키가 늘지 않음
 */
// 서버 작은 사본 폭 2개 (픽셀, 작은 순): 목록 썸네일 240, 중간 카드 480
export const ARTICLE_IMAGE_NARROWED_WIDTHS_PIXELS: readonly number[] = [240, 480];
// 서버 이미지 주소의 폭 쿼리 이름 (GET /api/v1/articles/{id}/image?width=)
const ARTICLE_IMAGE_WIDTH_QUERY_NAME = 'width';

/** 그려질 폭(픽셀) > 요청할 사본 폭 (그 이상인 가장 작은 사본, 사본보다 크거나 폭을 모르면 없음 = 저장본) */
export function toArticleImageRequestWidthPixels(displayWidthPixels: number): number | undefined {
  if (!(displayWidthPixels > 0)) return undefined;
  return ARTICLE_IMAGE_NARROWED_WIDTHS_PIXELS.find((narrowedWidthPixels) => narrowedWidthPixels >= displayWidthPixels);
}

/** 이미지 주소 + 그려질 폭(pt) x 픽셀 밀도 > 폭을 붙인 주소 (사본보다 넓으면 원래 주소 = 저장본 800px, 상세 화면과 캐시 공유) */
export function toSizedArticleImageUrl(imageUrl: string, displayWidthPoints: number, pixelRatio: number): string {
  const requestWidthPixels = toArticleImageRequestWidthPixels(Math.ceil(displayWidthPoints * pixelRatio));
  if (requestWidthPixels === undefined) return imageUrl;
  const separator = imageUrl.includes('?') ? '&' : '?';
  return `${imageUrl}${separator}${ARTICLE_IMAGE_WIDTH_QUERY_NAME}=${requestWidthPixels}`;
}
