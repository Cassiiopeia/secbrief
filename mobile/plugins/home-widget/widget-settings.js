/* global __dirname */
// 홈 화면 위젯 설정 원본: 서버 경로·갱신 주기·누름 링크·팔레트 (Android·iOS 생성 코드가 모두 여기서 읽음)
const fs = require('fs');
const path = require('path');

// 서버 GET /api/v1/widget/summary (공개, 위젯이 직접 부름)
const SUMMARY_API_PATH = '/api/v1/widget/summary';
// 위젯 갱신 주기 (단위: 분, Android 는 OS 최소값 30분)
const REFRESH_INTERVAL_MINUTES = 30;
// 서버 요청 제한 시간 (단위: 초, Android goAsync 응답 한도 10초 안에 연결+읽기가 끝나야 함)
const REQUEST_TIMEOUT_SECONDS = 4;
// 공유 링크 경로 앞부분 (src/core/config/share-link-config.ts SHARED_ARTICLE_PATH_PREFIX 와 같아야 함, tests/config 가 확인)
const ARTICLE_PATH_PREFIX = '/a/';
// 앱 스킴 링크 기본 스킴 (app.json expo.scheme)
const FALLBACK_APP_SCHEME = 'secbrief';
// 브랜드 색 원본 (레포 루트 brand/)
const BRAND_COLORS_PATH = path.resolve(__dirname, '../../../brand/brand-colors.json');
// 흐린 글자: 본문 글자색에 이 투명도를 곱함 (0~255, 0x99 = 60%)
const SECONDARY_TEXT_ALPHA_HEX = '99';

/** API 기본 주소 + 요약 경로 > 위젯이 부를 주소 (끝 / 는 정리) */
function toSummaryEndpointUrl(apiBaseUrl) {
  return `${String(apiBaseUrl).replace(/\/+$/, '')}${SUMMARY_API_PATH}`;
}

/** 앱 스킴 > 기사 링크 앞부분 (예: secbrief:///a/), 뒤에 기사 번호를 붙여 씀 */
function toArticleLinkPrefix(appScheme) {
  return `${appScheme || FALLBACK_APP_SCHEME}://${ARTICLE_PATH_PREFIX}`;
}

/** 앱 스킴 > 앱만 여는 링크 (기사가 없을 때) */
function toAppHomeLink(appScheme) {
  return `${appScheme || FALLBACK_APP_SCHEME}:///`;
}

/** 브랜드 색 JSON > 위젯 팔레트 (라이트·다크 각각, #RRGGBB): 바탕, 본문 글자, 흐린 글자, 숫자, 긴급 딱지 바탕·글자 */
function readWidgetPalette(brandColorsPath = BRAND_COLORS_PATH) {
  const brandColors = JSON.parse(fs.readFileSync(brandColorsPath, 'utf8'));
  const toPalette = (mode) => ({
    background: brandColors.background[mode],
    primaryText: brandColors.label[mode],
    // 라이트는 보라(feature), 다크는 민트(accent): 바탕 대비가 가장 큼
    countText: mode === 'dark' ? brandColors.accent[mode] : brandColors.feature[mode],
    badgeBackground: brandColors.accent[mode],
    badgeText: brandColors.onAccent[mode],
    secondaryText: `#${SECONDARY_TEXT_ALPHA_HEX}${brandColors.label[mode].slice(1)}`,
  });
  return { light: toPalette('light'), dark: toPalette('dark') };
}

module.exports = {
  ARTICLE_PATH_PREFIX,
  REFRESH_INTERVAL_MINUTES,
  REQUEST_TIMEOUT_SECONDS,
  SUMMARY_API_PATH,
  readWidgetPalette,
  toAppHomeLink,
  toArticleLinkPrefix,
  toSummaryEndpointUrl,
};
