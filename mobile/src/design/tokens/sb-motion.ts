import { Easing } from 'react-native-reanimated';

/**
 * 움직임 토큰 2판 (#140): 지속시간 5단계 · 곡선 3개 · 스프링 3개 > 쓰임별 이름(sbMotion)
 * 애니메이션 값은 여기서만 정한다. 쓰임별 이름은 단계 값만 가리킴 (숫자를 새로 만들지 않음, 규칙 테스트가 검사)
 */

/** 지속시간 5단계 (밀리초): instant 바로, micro 누름·칩 색, short 교차·사라짐, medium 등장·펼침, emphasis 세어 올리기·막대 */
export const sbDuration = {
  instant: 0,
  micro: 120,
  short: 180,
  medium: 280,
  emphasis: 700,
} as const;

/** 곡선 3개: enter 들어옴(빠르게 시작해 부드럽게 멈춤), exit 나감(천천히 시작해 빠르게 사라짐), loop 반복(양끝 부드럽게) */
export const sbEasing = {
  enter: Easing.out(Easing.cubic),
  exit: Easing.in(Easing.quad),
  loop: Easing.inOut(Easing.quad),
} as const;

/** 스프링 3개 (이름으로만 씀): snappy 누름 뗌·새 글 점, gentle 알림 막대·탭 막대·시트, soft 상태 그림·큰 카드 */
export const sbSpring = {
  snappy: { damping: 20, stiffness: 420, mass: 0.6 },
  gentle: { damping: 20, stiffness: 240, mass: 0.9 },
  soft: { damping: 18, stiffness: 180, mass: 1 },
} as const;

/** 반복 움직임 한 번 길이 (밀리초): 단계 밖 값이며 동작 줄이기면 멈춘 그림 */
export const sbLoopDuration = {
  /** 과녁 고리·최신 항목 점 맥박 */
  pulse: 1600,
  /** 로딩 뼈대 한 번 옅어지는 시간 */
  skeleton: 1100,
} as const;

/**
 * 쓰임별 움직임 값 (화면 부품이 읽는 이름)
 */
export const sbMotion = {
  /** 첫 진입 등장 (아래에서 올라오며 나타남) */
  entranceMilliseconds: sbDuration.medium,
  entranceEasing: sbEasing.enter,
  /** 등장 순차 지연 (순번 x 이 값, 최대 entranceListItemCount 건) */
  entranceStaggerMilliseconds: 40,
  /** 등장 시작 위치 (아래로 내려가 있는 거리, 논리 픽셀) */
  entranceOffset: 14,
  /** 목록 등장을 순차로 보여 주는 항목 수 (그 뒤 항목은 바로 보임: 스크롤 중 늦게 뜨지 않게) */
  entranceListItemCount: 8,
  /** 누름 반응 2종: 타일·버튼은 축소, 목록 행·탭은 흐려짐 */
  pressMilliseconds: sbDuration.micro,
  pressEasing: sbEasing.enter,
  pressScale: 0.97,
  pressOpacity: 0.55,
  /** 축소 누름을 뗄 때 제 크기로 돌아오는 스프링 (살짝 탄력) */
  pressReleaseSpring: sbSpring.snappy,
  /** 썸네일 이미지가 커버 그림 위로 나타나는 시간 */
  imageFadeMilliseconds: sbDuration.short,
  /** 반복 맥박 (과녁 고리, 최신 항목 레일 점) */
  pulseMilliseconds: sbLoopDuration.pulse,
  pulseEasing: sbEasing.loop,
  /** 통계 숫자 세어 올리기 (값이 실제로 바뀔 때만) */
  countUpMilliseconds: sbDuration.emphasis,
  /** 비율 막대가 0 에서 제 길이까지 자라는 시간 (동향 주제, CVSS 게이지) */
  barGrowMilliseconds: sbDuration.emphasis,
  /** 탭 전환 (화면 교차 흐림, 칩 색 바뀜) */
  tabSwitchMilliseconds: sbDuration.short,
  tabSwitchEasing: sbEasing.enter,
  /** 탭바 선택 막대 이동·선택 아이콘 커짐 */
  tabIndicatorSpring: sbSpring.gentle,
  tabIconSelectedScale: 1.1,
  /** 로딩 뼈대 깜박임: 한 번 옅어지는 시간, 가장 옅을 때 불투명도 */
  skeletonMilliseconds: sbLoopDuration.skeleton,
  skeletonEasing: sbEasing.loop,
  skeletonDimmestOpacity: 0.45,
  /** 조건부 구역 펼침·접힘 (방해 금지 시각 행, 상태 안내): 나타남, 사라짐, 시작 위치 */
  revealMilliseconds: sbDuration.medium,
  revealEasing: sbEasing.enter,
  concealMilliseconds: sbDuration.short,
  concealEasing: sbEasing.exit,
  revealOffset: 8,
  /** 상태 그림 등장 (빈 상태·오류): 살짝 작게 시작해 부드럽게 제 크기로 */
  illustrationSpring: sbSpring.soft,
  illustrationStartScale: 0.88,
  /** 상태 화면 글이 그림 뒤에 따라 나오는 순번 */
  stateTextOrder: 1,
  /** 새 글 점: 톡 튀어나오고(스프링) 읽으면 줄어들며 사라짐 */
  dotPopSpring: sbSpring.snappy,
  dotHideMilliseconds: sbDuration.short,
  /** 체크 표시 튀어나옴: 시작 크기 */
  checkPopStartScale: 0.6,
  checkPopSpring: sbSpring.snappy,
  /** 알림 막대(저장 확인, 새로고침 결과): 위에서 내려오는 스프링, 보이는 시간, 사라지는 시간, 시작 위치 */
  toastSpring: sbSpring.gentle,
  toastVisibleMilliseconds: 2200,
  // 동작 버튼(되돌리기 등)이 있는 막대는 누를 시간을 더 줌 (#127)
  toastWithActionVisibleMilliseconds: 4000,
  toastHideMilliseconds: sbDuration.short,
  toastOffset: 28,
  /** 아래 시트 (#138 거르기): 올라오는 스프링(가림막도 함께 짙어짐), 내려가는 시간·곡선 (가림막 짙기는 색 토큰 scrim) */
  sheetSpring: sbSpring.gentle,
  sheetHideMilliseconds: sbDuration.short,
  sheetHideEasing: sbEasing.exit,
  /** 잠깐 들어가는 화면(검색) 전환: 밀기 대신 교차 흐림 */
  screenFadeMilliseconds: sbDuration.short,
  /** 내용 교차 (목록·숫자 바뀜): 투명도만이라 동작 줄이기에도 유지 */
  crossFadeMilliseconds: sbDuration.micro,
  crossFadeEasing: sbEasing.enter,
} as const;

/** 동작 줄이기 반영 지속시간 (켜져 있으면 0: 바로 바뀜) */
export function toSbMotionMilliseconds(durationMilliseconds: number, isMotionReduced: boolean): number {
  return isMotionReduced ? sbDuration.instant : durationMilliseconds;
}

/** 동작 줄이기 반영 교차 지속시간 (위치 이동 없는 투명도라 켜져 있어도 micro 까지는 유지) */
export function toSbFadeMilliseconds(durationMilliseconds: number, isMotionReduced: boolean): number {
  return isMotionReduced ? Math.min(durationMilliseconds, sbDuration.micro) : durationMilliseconds;
}

/** 순차 등장 지연 (순번 x 순차 지연, 동작 줄이기면 0) */
export function toSbStaggerDelayMilliseconds(order: number, isMotionReduced: boolean): number {
  return isMotionReduced ? 0 : Math.max(order, 0) * sbMotion.entranceStaggerMilliseconds;
}

/** 목록 항목 순차 등장 여부 (앞쪽 몇 건만: 긴 목록 스크롤 중 늦게 뜨지 않게) */
export function shouldStaggerListItem(itemIndex: number): boolean {
  return itemIndex >= 0 && itemIndex < sbMotion.entranceListItemCount;
}

/** 세어 올리기 진행도 곡선 (0~1 > 0~1, easeOutCubic) */
export function toCountUpProgress(linearProgress: number): number {
  return 1 - Math.pow(1 - linearProgress, 3);
}
