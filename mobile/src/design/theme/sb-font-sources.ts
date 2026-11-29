import type { FontSource } from 'expo-font';

/**
 * 실행 중에 불러올 글꼴 (네이티브: 없음, app.json expo-font 플러그인이 앱에 내장해 첫 화면부터 씀, #133)
 * 웹은 sb-font-sources.web.ts (플랫폼별 파일: 네이티브 번들에 글꼴 사본이 또 담기지 않게)
 */
export const sbRuntimeFontSources: Record<string, FontSource> = {};
