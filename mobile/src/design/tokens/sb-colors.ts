/**
 * 앱 전체 색 토큰 (E 스트림 테마). 화면은 hex 값이 아니라 이 의미 이름으로만 색을 고른다
 * 원본 brand/brand-colors.json 과 함께 바꾼다 (값 일치는 tests/architecture 가 검사)
 */
export interface SbColors {
  /** 바탕 / 표면 2단 (카드, 한 단 올라온 타일) */
  background: string;
  surface: string;
  surfaceRaised: string;
  /** 글자 3단 (본문, 보조, 흐린 라벨) */
  label: string;
  secondaryLabel: string;
  tertiaryLabel: string;
  /** 읽은 소식 제목 (본문보다 흐리되 다크에서도 읽히는 밝기) */
  readLabel: string;
  separator: string;
  /** 배지·꼬리표 테두리 (판 선보다 한 단 진함) */
  outline: string;
  /** 고른 칸 바탕 (세그먼트) */
  selected: string;
  /** 1위·강조 통계 앞 상태 점 (보라, 다크에서는 읽히게 밝게) */
  featureDot: string;
  /** 새 알림 행 바탕 (바탕에 긴급 표시 색 6% 를 섞은 값, #124) */
  unreadRowBackground: string;
  /** 로딩 뼈대 블록 (바탕과 구분되는 밝기) */
  skeleton: string;
  /** 대화상자(공지 모달) 뒤를 덮는 반투명 막 (#130) */
  scrim: string;
  /** 민트 강조 (채움 버튼, 스위치) 와 그 위 글자 */
  accent: string;
  onAccent: string;
  /** 보라 강조 (비율 막대, 확인 체크, 입력 초점) 와 그 위 글자 */
  feature: string;
  onFeature: string;
  /** 긴급 표시 (레일 점, 속보 라벨). 바탕과 대비되는 쪽을 테마별로 고름 */
  urgent: string;
  /** 주제 커버 판 그라데이션 (왼쪽 위 > 오른쪽 아래, #125): 이미지 없는 큰 카드의 그림 자리 */
  topicCoverPanelStart: string;
  topicCoverPanelEnd: string;
  /** 알림 막대(본문색 알약) 위 확인 아이콘: 먹색 알약엔 민트, 흰 알약엔 보라 */
  toastIcon: string;
  /** 취약점 심각도 4단계 (CVSS: 9.0 이상, 7.0 이상, 4.0 이상, 그 미만) */
  severityCritical: string;
  severityHigh: string;
  severityMedium: string;
  severityLow: string;
  /** 경보 단계 색 5개 (사이버위기 경보 정상·관심·주의·경계·심각, 해외 지표 green·blue·yellow·orange·red 공용) */
  alertLevelGreen: string;
  alertLevelBlue: string;
  alertLevelYellow: string;
  alertLevelOrange: string;
  alertLevelRed: string;
  /** 위험 동작 채움 버튼(계정 삭제하기) 위 글자, 바탕은 severityCritical (#127) */
  onDestructive: string;
  /** 로그인 버튼 (#127, 각 사 가이드): Apple 바탕·글자(라이트 검정, 다크 흰색), Google 바탕·테두리·글자 */
  /** 카카오 로그인 버튼 (#239, 카카오 가이드): 바탕·글자·말풍선 심볼, 라이트·다크 같음 */
  brandKakaoBackground: string;
  brandKakaoLabel: string;
  brandKakaoSymbol: string;
  appleSignInBackground: string;
  appleSignInLabel: string;
  googleSignInBackground: string;
  googleSignInBorder: string;
  googleSignInLabel: string;
}

/** Google 로고 색 4개 (#127, Google 로그인 가이드: 테마와 상관없이 고정) */
export const sbGoogleLogoColors = { blue: '#4285F4', green: '#34A853', yellow: '#FBBC05', red: '#EA4335' } as const;

export const sbLightColors: SbColors = {
  background: '#F4F4F0',
  surface: '#FFFFFF',
  surfaceRaised: '#E9E9E4',
  label: '#131313',
  secondaryLabel: '#2D2D2D',
  tertiaryLabel: '#6B6B6B',
  readLabel: '#6B6B6B',
  separator: '#D6D6D0',
  outline: '#C4C4BE',
  selected: '#E9E9E4',
  featureDot: '#5200FF',
  unreadRowBackground: '#EAE5F1',
  skeleton: '#DFDFD9',
  scrim: '#13131366',
  accent: '#3CFFD0',
  onAccent: '#131313',
  feature: '#5200FF',
  onFeature: '#FFFFFF',
  urgent: '#5200FF',
  topicCoverPanelStart: '#ECE6FF',
  topicCoverPanelEnd: '#E2FBF4',
  toastIcon: '#3CFFD0',
  severityCritical: '#D92D20',
  severityHigh: '#C2570C',
  severityMedium: '#9A7500',
  severityLow: '#51627D',
  alertLevelGreen: '#1F9D55',
  alertLevelBlue: '#2F6FED',
  alertLevelYellow: '#B98900',
  alertLevelOrange: '#E0620B',
  alertLevelRed: '#D92D20',
  onDestructive: '#FFFFFF',
  brandKakaoBackground: '#FEE500',
  brandKakaoLabel: 'rgba(0, 0, 0, 0.85)',
  brandKakaoSymbol: '#000000',
  appleSignInBackground: '#000000',
  appleSignInLabel: '#FFFFFF',
  googleSignInBackground: '#FFFFFF',
  googleSignInBorder: '#747775',
  googleSignInLabel: '#1F1F1F',
};

export const sbDarkColors: SbColors = {
  background: '#151515',
  surface: '#1F1F1F',
  surfaceRaised: '#2A2A2A',
  label: '#FFFFFF',
  secondaryLabel: '#E9E9E9',
  tertiaryLabel: '#949494',
  readLabel: '#B4B4B4',
  separator: '#2C2C2C',
  outline: '#484848',
  selected: '#343434',
  featureDot: '#8A5CFF',
  unreadRowBackground: '#16211E',
  skeleton: '#343434',
  scrim: '#000000A6',
  accent: '#3CFFD0',
  onAccent: '#131313',
  feature: '#5200FF',
  onFeature: '#FFFFFF',
  urgent: '#3CFFD0',
  topicCoverPanelStart: '#2A1F4A',
  topicCoverPanelEnd: '#1B1730',
  toastIcon: '#5200FF',
  severityCritical: '#FF6B5E',
  severityHigh: '#FFA24A',
  severityMedium: '#F2CF4A',
  severityLow: '#8FA3C2',
  alertLevelGreen: '#4ADE80',
  alertLevelBlue: '#6EA8FF',
  alertLevelYellow: '#F2CF4A',
  alertLevelOrange: '#FFA24A',
  alertLevelRed: '#FF6B5E',
  onDestructive: '#131313',
  brandKakaoBackground: '#FEE500',
  brandKakaoLabel: 'rgba(0, 0, 0, 0.85)',
  brandKakaoSymbol: '#000000',
  appleSignInBackground: '#FFFFFF',
  appleSignInLabel: '#000000',
  googleSignInBackground: '#131314',
  googleSignInBorder: '#8E918F',
  googleSignInLabel: '#E3E3E3',
};

/** 심각도 색조 4단계 (CVSS 구간) */
export type SbSeverityTone = 'critical' | 'high' | 'medium' | 'low';

/** 심각도 색조 > 색 토큰 값 */
export function toSbSeverityColor(colors: SbColors, tone: SbSeverityTone): string {
  switch (tone) {
    case 'critical':
      return colors.severityCritical;
    case 'high':
      return colors.severityHigh;
    case 'medium':
      return colors.severityMedium;
    case 'low':
      return colors.severityLow;
  }
}

/** 경보 단계 색조 5개 (낮은 단계부터) */
export type SbAlertLevelTone = 'green' | 'blue' | 'yellow' | 'orange' | 'red';

/** 경보 단계 색조 > 색 토큰 값 */
export function toSbAlertLevelColor(colors: SbColors, tone: SbAlertLevelTone): string {
  switch (tone) {
    case 'green':
      return colors.alertLevelGreen;
    case 'blue':
      return colors.alertLevelBlue;
    case 'yellow':
      return colors.alertLevelYellow;
    case 'orange':
      return colors.alertLevelOrange;
    case 'red':
      return colors.alertLevelRed;
  }
}

/** 소식 제목 글자색: 읽은 소식은 흐리게 */
export function toSbArticleTitleColor(colors: SbColors, isRead: boolean): string {
  return isRead ? colors.readLabel : colors.label;
}
