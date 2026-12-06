// 홈 화면 위젯 plugin (#325): Android 앱 위젯은 항상, iOS WidgetKit 확장은 서명 준비된 빌드에서만 (SECBRIEF_IOS_WIDGET_ENABLED=true)
// 위젯이 서버 공개 API 를 직접 불러 갱신 (설계: docs/superpowers/specs/2026-12-06-home-widget-design.md)
const { withAndroidHomeWidget } = require('./android');
const { withIosHomeWidget } = require('./ios');

// iOS 확장을 넣을지: 확장 번들 ID·프로파일(Apple Developer)이 준비된 빌드만 true 로 켬
const IOS_WIDGET_ENABLED_ENVIRONMENT_NAME = 'SECBRIEF_IOS_WIDGET_ENABLED';
// 앱 API 주소와 같은 값 (src/core/config/api-config.ts)
const API_BASE_URL_ENVIRONMENT_NAME = 'EXPO_PUBLIC_API_BASE_URL';
// 로컬 개발 서버 (api-config.ts DEFAULT_API_BASE_URL 과 같은 값)
const DEFAULT_API_BASE_URL = 'http://10.0.2.2:8080';

/** 옵션 > 설정값: 옵션이 있으면 그 값, 없으면 환경 변수 (tests 가 옵션으로 직접 넣음) */
function resolveWidgetOptions(options = {}, environment = process.env) {
  return {
    apiBaseUrl: options.apiBaseUrl ?? environment[API_BASE_URL_ENVIRONMENT_NAME] ?? DEFAULT_API_BASE_URL,
    isIosEnabled: options.isIosEnabled ?? environment[IOS_WIDGET_ENABLED_ENVIRONMENT_NAME] === 'true',
  };
}

/** 위젯 plugin 진입 (app.config.js 의 plugins) */
function withHomeWidget(config, options) {
  const { apiBaseUrl, isIosEnabled } = resolveWidgetOptions(options);
  const widgetOptions = { apiBaseUrl, appScheme: config.scheme };
  const configWithAndroidWidget = withAndroidHomeWidget(config, widgetOptions);
  return isIosEnabled ? withIosHomeWidget(configWithAndroidWidget, widgetOptions) : configWithAndroidWidget;
}

module.exports = withHomeWidget;
module.exports.resolveWidgetOptions = resolveWidgetOptions;
