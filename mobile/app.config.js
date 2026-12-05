/* global __dirname */
// app.json 을 감싸는 동적 설정: 푸시 설정 2개(Firebase 설정 파일, iOS 푸시 권한) + Android 릴리스 keep 규칙 파일
// 버전·아이콘 등 고정 값은 app.json 이 원본 (version 워크플로가 app.json 을 직접 고침)
const fs = require('fs');
const path = require('path');

// Firebase 설정 파일 기본 위치 (비밀값이라 커밋하지 않음). GOOGLE_SERVICES_JSON_PATH 가 있으면 그 경로
const DEFAULT_GOOGLE_SERVICES_FILE_PATH = './google-services.json';
const NOTIFICATIONS_PLUGIN_NAME = 'expo-notifications';
const BUILD_PROPERTIES_PLUGIN_NAME = 'expo-build-properties';
// R8 keep 규칙 원본 (주석을 쓸 수 있어 app.json 대신 파일로 둠)
const ANDROID_RELEASE_KEEP_RULES_FILE_PATH = './android-release/proguard-keep-rules.pro';

module.exports = ({ config }) => ({
  ...config,
  android: { ...config.android, ...toGoogleServicesSetting() },
  plugins: [...config.plugins.map(toPluginWithIosPushSetting), toBuildPropertiesPlugin()],
});

/** 릴리스 R8 keep 규칙 파일 > expo-build-properties 플러그인 (prebuild 가 android/app/proguard-rules.pro 에 붙임) */
function toBuildPropertiesPlugin() {
  const keepRules = fs.readFileSync(path.resolve(__dirname, ANDROID_RELEASE_KEEP_RULES_FILE_PATH), 'utf8');
  return [BUILD_PROPERTIES_PLUGIN_NAME, { android: { extraProguardRules: keepRules } }];
}

/** Firebase 설정 파일이 있을 때만 googleServicesFile 설정 (없어도 빌드는 됨, 그 빌드는 Android 푸시를 못 받음) */
function toGoogleServicesSetting() {
  const googleServicesFilePath = process.env.GOOGLE_SERVICES_JSON_PATH || DEFAULT_GOOGLE_SERVICES_FILE_PATH;
  const isGoogleServicesFilePresent = fs.existsSync(path.resolve(__dirname, googleServicesFilePath));
  return isGoogleServicesFilePresent ? { googleServicesFile: googleServicesFilePath } : {};
}

/**
 * expo-notifications 플러그인에 iOS 푸시 권한 더하기 (IOS_PUSH_APS_ENVIRONMENT: development | production, 비어 있으면 권한 없음)
 * 수동 서명 프로파일에 Push Notifications 가 없는데 권한을 넣으면 archive 실패
 */
function toPluginWithIosPushSetting(plugin) {
  if (!Array.isArray(plugin) || plugin[0] !== NOTIFICATIONS_PLUGIN_NAME) return plugin;
  const apsEnvironment = process.env.IOS_PUSH_APS_ENVIRONMENT;
  const iosPushSetting = apsEnvironment
    ? { enableRemoteNotifications: true, mode: apsEnvironment }
    : { enableRemoteNotifications: false };
  return [plugin[0], { ...plugin[1], ...iosPushSetting }];
}
