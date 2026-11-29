// 이번 실행에서 모달 공지를 이미 골랐는지 (앱을 다시 켜면 초기화: 같은 실행에서 1번만)
let hasClaimedNoticeModalThisSession = false;

/** 이번 실행 첫 호출만 true (화면 스택이 다시 그려져도 모달을 두 번 띄우지 않게) */
export function claimNoticeModalSession(): boolean {
  if (hasClaimedNoticeModalThisSession) return false;
  hasClaimedNoticeModalThisSession = true;
  return true;
}

/** 테스트 전용: 새 실행처럼 되돌림 */
export function resetNoticeModalSessionForTest(): void {
  hasClaimedNoticeModalThisSession = false;
}
