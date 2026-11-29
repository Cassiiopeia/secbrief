import { FontDisplay, type FontSource } from 'expo-font';

import { sbFontFamily } from '../tokens';

// 웹 글꼴 표시 방식: 기본 글꼴로 먼저 그리고 받으면 바꿈 (글꼴 대기로 첫 화면이 비지 않게, #133)
const WEB_FONT_DISPLAY = FontDisplay.SWAP;

/** 웹에서 실행 중에 불러올 글꼴: 글꼴 이름 > 서브셋 파일 (brand/generate_font_subsets.py 생성물) */
export const sbRuntimeFontSources: Record<string, FontSource> = {
  [sbFontFamily.sansRegular]: { uri: require('@/assets/fonts/SecBriefSans-Regular.ttf'), display: WEB_FONT_DISPLAY },
  [sbFontFamily.sansMedium]: { uri: require('@/assets/fonts/SecBriefSans-Medium.ttf'), display: WEB_FONT_DISPLAY },
  [sbFontFamily.sansSemiBold]: { uri: require('@/assets/fonts/SecBriefSans-SemiBold.ttf'), display: WEB_FONT_DISPLAY },
  [sbFontFamily.sansBold]: { uri: require('@/assets/fonts/SecBriefSans-Bold.ttf'), display: WEB_FONT_DISPLAY },
  [sbFontFamily.sansExtraBold]: { uri: require('@/assets/fonts/SecBriefSans-ExtraBold.otf'), display: WEB_FONT_DISPLAY },
  [sbFontFamily.monoRegular]: { uri: require('@/assets/fonts/SecBriefMono-Regular.ttf'), display: WEB_FONT_DISPLAY },
  [sbFontFamily.monoBold]: { uri: require('@/assets/fonts/SecBriefMono-Bold.ttf'), display: WEB_FONT_DISPLAY },
};
