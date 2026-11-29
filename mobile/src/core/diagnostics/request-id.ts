/**
 * 요청 id: 앱이 API 요청마다 만들어 X-Request-Id 로 보냄 > 서버 로그 [요청 id] 와 제보 진단을 이어 줌 (#149)
 * 모양: UUID v4 (서버 RequestIdFilter 가 받는 영숫자·- 8~64자 안)
 */
export const REQUEST_ID_HEADER = 'X-Request-Id';

const HEX_DIGITS = '0123456789abcdef';
// UUID v4 틀: x 는 임의 16진수, y 는 8·9·a·b 중 하나
const UUID_TEMPLATE = 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx';

/** 새 요청 id (보안 용도가 아니라 이어 찾기용이라 Math.random 으로 충분) */
export function createRequestId(): string {
  return UUID_TEMPLATE.replace(/[xy]/g, (placeholder) => {
    const randomDigit = Math.floor(Math.random() * HEX_DIGITS.length);
    return HEX_DIGITS[placeholder === 'x' ? randomDigit : (randomDigit % 4) + 8];
  });
}
