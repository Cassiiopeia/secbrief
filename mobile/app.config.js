/* global __dirname */
// app.json 을 감싸는 동적 설정: Firebase 설정 파일 2개와 plugin, 로그인 plugin, iOS 푸시 권한, 네이티브 빌드 속성(Android keep 규칙·Kotlin, iOS 동적 framework)
// 버전·아이콘 등 고정 값은 app.json 이 원본 (version 워크플로가 app.json 을 직접 고침)
const fs = require('fs');
const path = require('path');

// Firebase 설정 파일 기본 위치 2개 (비밀값이라 커밋하지 않음). GOOGLE_SERVICES_JSON_PATH·GOOGLE_SERVICE_INFO_PLIST_PATH 가 있으면 그 경로
const DEFAULT_GOOGLE_SERVICES_FILE_PATH = './google-services.json';
const DEFAULT_GOOGLE_SERVICE_INFO_PLIST_PATH = './GoogleService-Info.plist';
const NOTIFICATIONS_PLUGIN_NAME = 'expo-notifications';
const BUILD_PROPERTIES_PLUGIN_NAME = 'expo-build-properties';
// R8 keep 규칙 원본 (주석을 쓸 수 있어 app.json 대신 파일로 둠)
const ANDROID_RELEASE_KEEP_RULES_FILE_PATH = './android-release/proguard-keep-rules.pro';
// React Native Firebase iOS 요구 설정 (SPM 의존성은 동적 framework)
const IOS_FRAMEWORK_LINKAGE = 'dynamic';
// Google 로그인 라이브러리(nitro)가 요구하는 Kotlin 버전
const ANDROID_KOTLIN_VERSION = '2.3.21';
// Firebase 설정 파일이 있어야만 prebuild 가 되는 plugin 3개 (없으면 throw)
const FIREBASE_PLUGIN_NAMES = ['@react-native-firebase/app', '@react-native-firebase/auth', '@react-native-firebase/crashlytics'];
const GOOGLE_SIGN_IN_PLUGIN_NAME = 'react-native-nitro-google-signin';
// 공개 값: GoogleService-Info.plist 의 REVERSED_CLIENT_ID (plist 없는 로컬 빌드의 Google 로그인 URL 스킴)
const GOOGLE_IOS_URL_SCHEME = 'com.googleusercontent.apps.105680224180-f48b01l7aamd1sciujkhen2oqtupns00';

module.exports = ({ config }) => {
  const androidGoogleServicesFilePath = findPresentFilePath(process.env.GOOGLE_SERVICES_JSON_PATH, DEFAULT_GOOGLE_SERVICES_FILE_PATH);
  const iosGoogleServicesFilePath = findPresentFilePath(process.env.GOOGLE_SERVICE_INFO_PLIST_PATH, DEFAULT_GOOGLE_SERVICE_INFO_PLIST_PATH);
  // 워크플로는 플랫폼별 prebuild(--platform)라 그 플랫폼 파일만 있으면 됨. 둘 다 없으면 빼서 로컬 prebuild 가 되게 함(그 빌드는 푸시·크래시 수집·로그인 없음)
  const firebasePlugins = androidGoogleServicesFilePath || iosGoogleServicesFilePath ? FIREBASE_PLUGIN_NAMES : [];
  return {
    ...config,
    android: { ...config.android, ...toGoogleServicesSetting(androidGoogleServicesFilePath) },
    ios: { ...config.ios, ...toGoogleServicesSetting(iosGoogleServicesFilePath) },
    plugins: [
      ...config.plugins.map(toPluginWithIosPushSetting),
      toBuildPropertiesPlugin(),
      ...firebasePlugins,
      toGoogleSignInPlugin(Boolean(iosGoogleServicesFilePath)),
    ],
  };
};

/** 네이티브 빌드 속성 3개 > expo-build-properties 플러그인: Android 릴리스 keep 규칙(android/app/proguard-rules.pro 에 붙음)·Kotlin 버전, iOS framework 연결 방식 */
function toBuildPropertiesPlugin() {
  const keepRules = fs.readFileSync(path.resolve(__dirname, ANDROID_RELEASE_KEEP_RULES_FILE_PATH), 'utf8');
  return [
    BUILD_PROPERTIES_PLUGIN_NAME,
    { android: { extraProguardRules: keepRules, kotlinVersion: ANDROID_KOTLIN_VERSION }, ios: { useFrameworks: IOS_FRAMEWORK_LINKAGE } },
  ];
}

/** Google 로그인 plugin: plist 가 없으면 공개 URL 스킴 옵션으로 (Android 웹 클라이언트 id 는 google-services.json 에서) */
function toGoogleSignInPlugin(isIosFilePresent) {
  return isIosFilePresent ? GOOGLE_SIGN_IN_PLUGIN_NAME : [GOOGLE_SIGN_IN_PLUGIN_NAME, { iosUrlScheme: GOOGLE_IOS_URL_SCHEME }];
}

/** 파일이 있으면 그 경로, 없으면 null (환경 변수 경로 > 기본 경로) */
function findPresentFilePath(environmentFilePath, defaultFilePath) {
  const filePath = environmentFilePath || defaultFilePath;
  return fs.existsSync(path.resolve(__dirname, filePath)) ? filePath : null;
}

/** Firebase 설정 파일이 있을 때만 googleServicesFile 설정 */
function toGoogleServicesSetting(googleServicesFilePath) {
  return googleServicesFilePath ? { googleServicesFile: googleServicesFilePath } : {};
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
