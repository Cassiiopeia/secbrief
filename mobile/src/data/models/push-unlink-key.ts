/** 푸시 기기의 계정 연결을 로그인 토큰 없이 푸는 키 (#238): 서버가 연결할 때마다 새로 내줌 */
export interface PushUnlinkKey {
  pushToken: string;
  unlinkKey: string;
}
