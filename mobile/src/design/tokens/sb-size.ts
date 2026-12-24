/** 크기 토큰 (단위: 논리 픽셀) */
export const sbSize = {
  /** 누를 수 있는 것의 최소 높이·너비 (접근성 기준 44) */
  minimumTouchTarget: 44,
  /** 소식 목록 행 썸네일 */
  articleThumbnail: 72,
  /** 조밀한 행 썸네일 */
  compactThumbnail: 56,
  /** 큰 카드: 가로 레일 안 카드 너비, 그림 높이(레일 / 화면 너비 카드) */
  railCardWidth: 264,
  railCoverHeight: 124,
  wideCoverHeight: 172,
  /** CVSS 게이지 너비 */
  cvssGauge: 60,
  /** 주제 바로가기 그림 */
  shortcutArt: 56,
  /** 오늘 탭 스트림 썸네일 */
  streamThumbnail: 68,
  /** 빈 상태·오류 그림 (정사각, 원본은 3배 크기 WebP) */
  stateIllustration: 136,
  /** 행·입력창 안 아이콘 (돋보기, 지우기, 오른쪽 화살표) */
  rowIcon: 20,
  /** 상태 점 지름 */
  statusDot: 8,
  /** 설정 줄 앞 선 아이콘 */
  leadingRowIcon: 22,
  /** 카드 머리 줄 높이 (오른쪽 끝 버튼이 있을 때, 상태 배지 높이) */
  metaLine: 22,
  /** 가운데 안내의 그림 판 한 변 / 안 아이콘 (#241 프로필 안내, 계정 삭제 결과) */
  emblem: 96,
  emblemIcon: 40,
  /** 계정 머리의 공급자 로고 원 / 안 로고 (#241) */
  providerAvatar: 64,
  providerAvatarLogo: 28,
  /** 확인 체크 칸 한 변 */
  checkBox: 24,
  /** 안 본 글 점 (알림 종, 알림함 칸·줄), 한 줄 행 심각도 점 */
  unreadDot: 8,
  /** 오늘 새 소식 띠의 건수 타일 너비·최소 높이 (#93) */
  countTileWidth: 148,
  countTileMinimumHeight: 104,
  /** 고르기 알약 높이·체크 아이콘 (#93 관심 기술) */
  pickHeight: 36,
  pickIcon: 16,
  /** 경보 단계 막대 두께: 큰 막대 칸 / 그중 지금 단계 칸 / 작은 막대 (해외 지표) */
  levelGaugeBar: 8,
  levelGaugeCurrentBar: 14,
  levelGaugeCompactBar: 6,
  /** 알림 종류 아이콘 타일 (알림함 행·알림 상세 머리, #124): 타일 한 변 / 안 아이콘 */
  kindIconTile: 40,
  kindIcon: 22,
  /** 네이티브 광고 앱 아이콘 (#231, 알림 종류 타일과 같은 한 변 > 목록 결 맞춤) */
  adIcon: 40,
  /** 네이티브 광고 AdChoices 표시가 올라앉는 오른쪽 위 자리 (SDK 가 그림, 정책 최소 15) */
  adChoicesInset: 24,
  /** 대화상자(공지 모달) 최대 너비 (태블릿·웹에서 휴대폰 모양 유지, #130) */
  dialogMaximumWidth: 420,
  /** 제보 사진 썸네일 한 변 / 지우기 버튼 아이콘 (#149) */
  attachmentThumbnail: 88,
  attachmentRemoveIcon: 18,
  /** 여러 줄 입력칸 최소 높이 (#149 제보 내용) */
  multilineInputMinimumHeight: 140,
} as const;

/** 비율(0~1) > 너비 % 로 바꿀 때 곱하는 값 (비율 막대) */
export const sbFullWidthPercent = 100;
