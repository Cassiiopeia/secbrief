/**
 * 주제 커버 장 고르기 (#125): 같은 기사면 늘 같은 장, 범위 안, 이웃 기사는 다른 장
 */
import { toSbTopicCoverVariantIndex } from '../../src/design/components/sb-topic-cover-variant';

test('같은 기사 id 면 늘 같은 장', () => {
  expect(toSbTopicCoverVariantIndex('1723', 3)).toBe(toSbTopicCoverVariantIndex('1723', 3));
});

test('장 번호는 0 ~ 개수-1', () => {
  for (let articleId = 1; articleId <= 500; articleId += 1) {
    const variantIndex = toSbTopicCoverVariantIndex(String(articleId), 3);
    expect(variantIndex).toBeGreaterThanOrEqual(0);
    expect(variantIndex).toBeLessThan(3);
  }
});

test('이웃한 기사 id 는 다른 장 (레일에서 같은 주제가 이어져도 그림이 바뀜)', () => {
  expect(new Set(['1700', '1701', '1702'].map((articleId) => toSbTopicCoverVariantIndex(articleId, 3))).size).toBe(3);
});

test('장이 2장인 주제도 고르게 나뉨', () => {
  const variantIndexes = ['1', '2', '3', '4'].map((articleId) => toSbTopicCoverVariantIndex(articleId, 2));
  expect(new Set(variantIndexes)).toEqual(new Set([0, 1]));
});
