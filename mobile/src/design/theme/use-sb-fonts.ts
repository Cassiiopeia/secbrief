import { useFonts } from 'expo-font';

import { sbRuntimeFontSources } from './sb-font-sources';

/**
 * 앱 글꼴 준비: 화면을 막지 않음 (결과를 기다리지 않고 바로 그림)
 * 네이티브는 내장이라 할 일 없음, 웹은 받는 동안 기본 글꼴 > 받으면 바뀜 (font-display swap, #133)
 */
export function useSbFonts(): void {
  useFonts(sbRuntimeFontSources);
}
