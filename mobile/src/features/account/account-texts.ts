/**
 * 계정·로그인·저장 화면 문구 단일 원본 (#127 §8, 해요체)
 */
import type { AccountProvider } from '@/data/models/account';

export const ACCOUNT_TEXTS = {
  // 더보기 로그인 전 카드
  signInCardTitle: '기기를 바꿔도 이어 봐요',
  signInCardMessage: '저장한 소식과 관심 기술을 계정에 남겨요',
  signInButtonLabel: '로그인',
  // 더보기 묶음 이름
  mySectionTitle: '내 소식',
  accountSectionTitle: '계정',
  accountManagementSectionTitle: '계정 관리',
  savedArticlesRowTitle: '저장한 소식',
  signOutRowTitle: '로그아웃',
  deleteAccountRowTitle: '계정 삭제',
  // 로그인 시트
  signInSheetTitle: '로그인',
  signInSheetMessage: '저장한 소식과 관심 기술이 계정에 남아요',
  saveGateSheetTitle: '로그인하고 저장해요',
  likeGateSheetTitle: '로그인하고 좋아요를 남겨요',
  followGateSheetTitle: '로그인하고 이 사안을 따라가요',
  recentSignInBadgeLabel: '최근 로그인',
  // 옮기기 시트 (§8)
  firstMoveSheetTitle: '이 기기 설정을 계정에 옮길까요?',
  mergeMoveSheetTitle: '계정 설정과 합칠까요?',
  moveInterestsLineLabel: '관심 기술',
  moveDigestLineLabel: '받는 방식·시각',
  moveReadArticlesLineLabel: '최근 본 소식',
  toMoveCountLabel: (count: number) => `${count}개`,
  firstMoveConfirmLabel: '옮기기',
  firstMoveDeclineLabel: '옮기지 않기',
  mergeMoveConfirmLabel: '합치기',
  mergeMoveDeclineLabel: '합치지 않기',
  firstMoveDeclineNotice: '옮기지 않으면 로그아웃할 때 지금 설정으로 돌아와요',
  mergeMoveDeclineNotice: '합치지 않으면 계정 설정을 써요',
  privacyPolicyLinkLabel: '개인정보처리방침',
  sheetDismissAccessibilityLabel: '닫기',
  // 결과 알림
  signedInMessage: '로그인했어요',
  signedOutMessage: '로그아웃했어요. 이 기기의 소식과 알림은 그대로예요',
  // 계정 삭제 확인
  deleteDialogTitle: '계정을 삭제할까요?',
  deleteDialogMessage: '저장한 소식, 관심 기술, 읽은 기록, 좋아요가 계정에서 바로 지워져요. 이 기기에 있는 사본은 남아요.',
  deleteDialogCancelLabel: '취소',
  deleteDialogConfirmLabel: '삭제하기',
  // 계정 삭제 결과
  deletedTitle: '계정을 삭제했어요',
  deletedMessage: '이 기기에 있는 저장한 소식과 관심 기술은 그대로 남아요.',
  deletedAppleOnAndroidNotice: 'Apple ID 설정 > Apple로 로그인에서 시큐브리프 연결을 끊을 수 있어요.',
  deletedConfirmLabel: '확인',
  deleteRetryLabel: '다시 시도',
  // 장기 미사용 정리 취소 안내 (§5, 23개월 지난 계정이 다시 연 경우)
  toDeletionCancelledMessage: (cancelledDeletionOn: string) => `${cancelledDeletionOn}에 정리할 예정이던 계정을 이번 방문으로 유지해요`,
} as const;

// 공급자 > 화면 이름
const PROVIDER_NAMES: Record<AccountProvider, string> = { KAKAO: '카카오', APPLE: 'Apple', GOOGLE: 'Google' };

/** 공급자 > 로그인 버튼 글자 */
export function toSignInButtonLabel(provider: AccountProvider): string {
  return `${PROVIDER_NAMES[provider]}로 계속하기`;
}

/** 공급자 > 계정 행 제목 */
export function toSignedInRowTitle(provider: AccountProvider): string {
  return `${PROVIDER_NAMES[provider]} 계정으로 로그인했어요`;
}

/** 실패 알림: 문구 + 에러 코드 (오류 화면 규칙과 같게 코드를 함께) */
export function toFailureToastMessage(userMessage: string, errorCode: string): string {
  return `${userMessage} (${errorCode})`;
}
