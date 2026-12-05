import { isAdSmokeBuild } from '@/core/config/ad-config';

/**
 * 광고 경로 확인 빌드 로그 (#231): 확인 빌드에서만 출력, 일반 빌드는 아무것도 안 함
 * marker: AD_SMOKE_LOG_MARKERS 값, detail: 원인·상태 (오류는 이름·코드·메시지로 풀어 씀)
 */
export function logAdSmoke(marker: string, detail?: unknown): void {
  if (!isAdSmokeBuild) return;
  console.log(detail === undefined ? marker : `${marker} : ${toAdSmokeDetail(detail)}`);
}

function toAdSmokeDetail(detail: unknown): string {
  if (typeof detail === 'string') return detail;
  if (detail instanceof Error) {
    const errorCode = (detail as { code?: unknown }).code;
    return `${detail.name} (code=${String(errorCode)}) ${detail.message}`;
  }
  return JSON.stringify(detail) ?? String(detail);
}
