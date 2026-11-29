/** 주제 커버 장 고르기 (순수 함수, #125) */

// 문자열 해시 곱수·나머지 (자바 String.hashCode 계열, 양수 범위 유지)
const VARIANT_HASH_MULTIPLIER = 31;
const VARIANT_HASH_MODULUS = 2147483647;

/** 고르기 값(기사 id) > 그림 번호 0..개수-1 (같은 값이면 늘 같은 번호, 이웃 id 는 다른 번호) */
export function toSbTopicCoverVariantIndex(variantSeed: string, variantCount: number): number {
  let hash = 0;
  for (const character of variantSeed) hash = (hash * VARIANT_HASH_MULTIPLIER + character.charCodeAt(0)) % VARIANT_HASH_MODULUS;
  return hash % variantCount;
}
