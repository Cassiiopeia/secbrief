/**
 * 계정·로그인·저장 화면 문구 단일 원본 (#127 §8, 해요체)
 */
import { toKoreanMonthDay } from '@/core/format/briefing-date-formatter';
import type { AccountProvider } from '@/data/models/account';

export const ACCOUNT_TEXTS = {
  // 설정의 계정 구역
  accountSectionTitle: '계정',
  signOutRowTitle: '로그아웃',
  deleteAccountRowTitle: '계정 삭제',
  // 로그인 시트
  signInSheetTitle: '로그인',
  signInSheetMessage: '저장한 소식과 관심 기술이 계정에 남아요',
  saveGateSheetTitle: '로그인하고 저장해요',
  likeGateSheetTitle: '로그인하고 좋아요를 남겨요',
  followGateSheetTitle: '로그인하고 이 사안을 따라가요',
  cveGateSheetTitle: '로그인하고 대응 기록을 남겨요',
  cveSubscribeGateSheetTitle: '로그인하고 이 CVE 변경을 받아요',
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
  // 계정 삭제 확인 화면
  deleteScreenTitle: '계정 삭제',
  deleteHeading: '계정을 삭제하면\n아래 기록이 바로 지워져요',
  deleteCaption: '되돌릴 수 없어요. 소식 읽기와 알림은 로그인 없이 계속 쓸 수 있어요.',
  deleteSavedRowTitle: '저장한 소식',
  deleteLikedRowTitle: '좋아요',
  deleteFollowedRowTitle: '관심 사안',
  deleteOthersRowTitle: '계정의 관심 기술·최근 본 소식',
  toDeleteCountLabel: (count: number) => `${count}건`,
  deleteAgreementLabel: '위 내용을 확인했어요',
  deleteConfirmLabel: '계정 삭제하기',
  deletingLabel: '삭제하고 있어요',
  // 계정 삭제 결과
  deletedTitle: '계정을 삭제했어요',
  deletedMessage: '소식과 알림은 지금처럼 받을 수 있어요.',
  deletedAppleOnAndroidNotice: 'Apple ID 설정 > Apple로 로그인에서 시큐브리프 연결을 끊을 수 있어요.',
  deletedConfirmLabel: '확인',
  backAccessibilityLabel: '뒤로',
  // 장기 미사용 정리 취소 안내 (§5, 23개월 지난 계정이 다시 연 경우)
  // 알림 막대는 한 줄이라 짧게 (길면 잘림, #299). 시각을 붙여 기기 날짜로 읽음 (날짜만 주면 UTC 자정)
  toDeletionCancelledMessage: (cancelledDeletionOn: string) =>
    `${toKoreanMonthDay(new Date(`${cancelledDeletionOn}T00:00:00`))} 계정 정리를 취소했어요`,
} as const;

// 공급자 > 화면 이름
const PROVIDER_NAMES: Record<AccountProvider, string> = { KAKAO: '카카오', APPLE: 'Apple', GOOGLE: 'Google' };

/** 공급자 > 로그인 버튼 글자 */
export function toSignInButtonLabel(provider: AccountProvider): string {
  return `${PROVIDER_NAMES[provider]}로 계속하기`;
}

/** 공급자 > 계정 머리 제목 */
export function toAccountTitle(provider: AccountProvider): string {
  return `${PROVIDER_NAMES[provider]} 계정`;
}

/** 실패 알림: 문구 + 에러 코드 (오류 화면 규칙과 같게 코드를 함께) */
export function toFailureToastMessage(userMessage: string, errorCode: string): string {
  return `${userMessage} (${errorCode})`;
}
