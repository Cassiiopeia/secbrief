/** 프로필·최근 본 소식 문구 단일 원본 (#241, 해요체) */
export const PROFILE_TEXTS = {
  screenTitle: '프로필',
  settingsAccessibilityLabel: '설정',
  // 로그아웃 상태 안내 카드
  signInCardTitle: '로그인하면 이렇게 써요',
  signInBenefits: ['저장한 소식을 어느 기기에서나 봐요', '관심 있는 사안에 새 소식이 오면 알려요', '관심 기술·알림 설정이 이어져요'],
  // 숫자 3칸·세그먼트
  savedLabel: '저장',
  likedLabel: '좋아요',
  followedLabel: '관심 사안',
  unknownCountLabel: '-',
  toNewsBadgeLabel: (count: number) => `새 소식 ${count}`,
  // 목록
  moreLabel: '더 보기',
  likedEmptyTitle: '좋아요한 소식이 없어요',
  likedEmptyDescription: '소식 아래 좋아요를 누르면 여기에 모여요',
  followedEmptyTitle: '따라가는 사안이 없어요',
  followedEmptyDescription: '소식에서 관심 있어요를 누르면 여기에 모여요',
  followedAlertTitle: '새 소식 알림',
  followedAlertDetail: '따라가는 사안에 새 소식이 오면 하루 한 번 알려요',
  // 알림 권한이 꺼진 기기 (#426)
  followedAlertBlockedDetail: '알림 권한이 있어야 새 소식을 알려요',
  // 최근 본 소식
  recentTitle: '최근 본 소식',
  recentAllLabel: '모두 보기',
  recentAllAccessibilityLabel: '최근 본 소식 모두 보기',
  recentEmptyTitle: '최근 본 소식이 없어요',
  recentEmptyActionLabel: '소식 보러 가기',
  recentEmptyDescription: '소식을 열어 보면 여기에 모여요',
  backAccessibilityLabel: '뒤로',
} as const;
