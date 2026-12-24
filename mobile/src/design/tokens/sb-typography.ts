import type { TextStyle } from 'react-native';

/**
 * 글꼴 이름 (굵기마다 따로, Android 는 fontWeight 로 굵기를 못 고름) = 파일 이름 = PostScript 이름 (app.json expo-font·sb-font-sources.web.ts 와 같은 목록)
 * SecBriefSans·Mono = Pretendard·D2Coding 서브셋 (OFL 예약 이름이라 이름만 바꿈, brand/generate_font_subsets.py, #133)
 */
export const sbFontFamily = {
  sansRegular: 'SecBriefSans-Regular',
  sansMedium: 'SecBriefSans-Medium',
  sansSemiBold: 'SecBriefSans-SemiBold',
  sansBold: 'SecBriefSans-Bold',
  sansExtraBold: 'SecBriefSans-ExtraBold',
  monoRegular: 'SecBriefMono-Regular',
  monoBold: 'SecBriefMono-Bold',
} as const;

/**
 * 글자 토큰 (E 스트림 테마). 색은 넣지 않고 쓰는 곳에서 SbColors 로 입힌다
 * 자간은 시안의 em 값 x 글자 크기, 줄높이는 시안 배수 x 글자 크기 (단위: 논리 픽셀)
 * 줄높이 하한 = 글꼴 기본 줄높이 (SecBriefSans 1.194em, SecBriefMono 1.16em). 낮으면 iOS 는 위, Android 는 아래가 잘림 (#244, tests/design/sb-typography-line-height.test.ts)
 */
export const sbTypography = {
  /** 화면 머리 한 줄 제목 (SECBRIEF, 소식): 26 / 800 / -0.05em (#244 시안 B) */
  masthead: { fontFamily: sbFontFamily.sansExtraBold, fontSize: 26, lineHeight: 32, letterSpacing: -1.3 },
  /** 경보단계 화면의 지금 단계 이름 (주의): 34 / 800 */
  levelValue: { fontFamily: sbFontFamily.sansExtraBold, fontSize: 34, lineHeight: 41, letterSpacing: -1.2 },
  /** 긴급 타일 제목: 19 / 800 */
  tileTitle: { fontFamily: sbFontFamily.sansExtraBold, fontSize: 19, lineHeight: 26, letterSpacing: -0.4 },
  /** 통계 타일의 큰 값 (랜섬웨어, 12일): 26 / 800 / -0.04em */
  statValue: { fontFamily: sbFontFamily.sansExtraBold, fontSize: 26, lineHeight: 32, letterSpacing: -1.04 },
  /** 스트림 항목 제목: 16 / 700 / -0.025em */
  streamTitle: { fontFamily: sbFontFamily.sansBold, fontSize: 16, lineHeight: 21, letterSpacing: -0.4 },
  /** 빈 상태·오류 화면 제목 */
  headline: { fontFamily: sbFontFamily.sansBold, fontSize: 18, lineHeight: 24, letterSpacing: -0.45 },
  /** 구역 제목 (국내 공지, 알림): 15 / 700 */
  sectionTitle: { fontFamily: sbFontFamily.sansBold, fontSize: 15, lineHeight: 20, letterSpacing: -0.3 },
  /** 묶음 머리 라벨 (알림, 최신 소식): 13 / 700, 흐린 색 */
  sectionLabel: { fontFamily: sbFontFamily.sansBold, fontSize: 13, lineHeight: 18 },
  /** 설정·목록 행 제목: 15 / 600 */
  rowTitle: { fontFamily: sbFontFamily.sansSemiBold, fontSize: 15, lineHeight: 21, letterSpacing: -0.2 },
  /** CVSS 게이지 점수 (고정폭 굵게) */
  gaugeValue: { fontFamily: sbFontFamily.monoBold, fontSize: 20, lineHeight: 24 },
  /** 기사 상세의 긴 글 (요약·핵심): 15 / 400, 줄 간격 넉넉히 */
  reading: { fontFamily: sbFontFamily.sansRegular, fontSize: 15, lineHeight: 24 },
  /** 확인된 정보 값 (버전·날짜 등 원문 값): 고정폭 13 */
  factValue: { fontFamily: sbFontFamily.monoRegular, fontSize: 13, lineHeight: 19 },
  /** 기사 상세 AI 브리핑의 한 줄 결론: 19 / 800 (제목 22 보다 작고 본문 15 보다 큼) */
  briefLead: { fontFamily: sbFontFamily.sansExtraBold, fontSize: 19, lineHeight: 27, letterSpacing: -0.5 },
  /** 기사 상세 제목: 22 / 800 */
  detailTitle: { fontFamily: sbFontFamily.sansExtraBold, fontSize: 22, lineHeight: 29, letterSpacing: -0.6 },
  body: { fontFamily: sbFontFamily.sansRegular, fontSize: 14, lineHeight: 21 },
  /** 타일 안 보조 설명: 12 / 500 */
  caption: { fontFamily: sbFontFamily.sansMedium, fontSize: 12, lineHeight: 17 },
  button: { fontFamily: sbFontFamily.sansBold, fontSize: 14, lineHeight: 17 },
  /** 소식 머리 줄 (분류 · 출처 · 시간, #137): 12 / 500. 한글이 섞여 고정폭·자간 없이 */
  kicker: { fontFamily: sbFontFamily.sansMedium, fontSize: 12, lineHeight: 17 },
  /** 배지 글자 (악용 중, 긴급, 분류): 11 / 700. 한글 낱자가 벌어지지 않게 자간 없음 (#137) */
  badgeLabel: { fontFamily: sbFontFamily.sansBold, fontSize: 11, lineHeight: 16 },
  /** 대문자 고정폭 라벨 (CVSS 9.8, 에러 코드): 10.5 / 700 / 0.12em */
  capsLabel: { fontFamily: sbFontFamily.monoBold, fontSize: 10.5, lineHeight: 16, letterSpacing: 1.26 },
  /** 스트림 시간 라벨 (09:12 · KISA): 10.5 / 400 / 0.08em */
  timeLabel: { fontFamily: sbFontFamily.monoRegular, fontSize: 10.5, lineHeight: 16, letterSpacing: 0.84 },
  /** 아이콘 옆 숫자 (상세 아래 줄 좋아요 수, #127): 13 / 700 고정폭 (숫자가 바뀌어도 자리가 흔들리지 않게) */
  countLabel: { fontFamily: sbFontFamily.monoBold, fontSize: 13, lineHeight: 17 },
  /** 하단 탭 글자 (선택 시 굵은 쪽) */
  tabLabel: { fontFamily: sbFontFamily.sansMedium, fontSize: 10.5, lineHeight: 14 },
  tabLabelSelected: { fontFamily: sbFontFamily.sansBold, fontSize: 10.5, lineHeight: 14 },
} as const satisfies Record<string, TextStyle>;

export type SbTextVariant = keyof typeof sbTypography;

/**
 * 기기 글자 크기 확대 한도 (배율): 본문은 넉넉히, 자리가 고정된 글자(머리·탭·고정폭 라벨)는 조금만
 */
export const sbMaximumFontScale = { text: 1.6, compact: 1.25 } as const;

// 자리가 고정돼 크게 키우면 깨지는 글자 토큰
const COMPACT_SCALE_VARIANTS: SbTextVariant[] = ['masthead', 'capsLabel', 'badgeLabel', 'timeLabel', 'tabLabel', 'tabLabelSelected', 'statValue', 'gaugeValue', 'countLabel'];

/** 글자 토큰 > 확대 한도 */
export function toSbMaximumFontScale(variant: SbTextVariant): number {
  return COMPACT_SCALE_VARIANTS.includes(variant) ? sbMaximumFontScale.compact : sbMaximumFontScale.text;
}

/** 기기 글자 배율 + 글자 토큰 > 실제로 그려지는 배율 (토큰 확대 한도에서 멈춤, SbText maxFontSizeMultiplier 와 같은 규칙) */
export function toSbEffectiveFontScale(deviceFontScale: number, variant: SbTextVariant): number {
  return Math.min(deviceFontScale, toSbMaximumFontScale(variant));
}
