/* global __dirname */
// app.json 을 감싸는 동적 설정: 빌드 환경에 따라 달라지는 값(Firebase 설정 파일 2개, iOS 푸시 권한, Firebase 로그인 plugin)만 더함
// 버전·아이콘 등 고정 값은 app.json 이 원본 (version 워크플로가 app.json 을 직접 고침)
const fs = require('fs');
const path = require('path');

// Firebase 설정 파일 기본 위치 (비밀값이라 커밋하지 않음). 환경 변수가 있으면 그 경로
const DEFAULT_GOOGLE_SERVICES_FILE_PATH = './google-services.json';
const DEFAULT_GOOGLE_SERVICE_INFO_PLIST_PATH = './GoogleService-Info.plist';
const NOTIFICATIONS_PLUGIN_NAME = 'expo-notifications';
// Firebase 설정 파일이 있어야만 prebuild 가 되는 plugin 2개 (없으면 throw)
const FIREBASE_PLUGIN_NAMES = ['@react-native-firebase/app', '@react-native-firebase/auth'];
const GOOGLE_SIGN_IN_PLUGIN_NAME = 'react-native-nitro-google-signin';
// 공개 값: GoogleService-Info.plist 의 REVERSED_CLIENT_ID (plist 없는 로컬 빌드의 Google 로그인 URL 스킴)
const GOOGLE_IOS_URL_SCHEME = 'com.googleusercontent.apps.105680224180-f48b01l7aamd1sciujkhen2oqtupns00';

module.exports = ({ config }) => {
  const androidGoogleServicesFilePath = findPresentFilePath(process.env.GOOGLE_SERVICES_JSON_PATH, DEFAULT_GOOGLE_SERVICES_FILE_PATH);
  const iosGoogleServicesFilePath = findPresentFilePath(process.env.GOOGLE_SERVICE_INFO_PLIST_PATH, DEFAULT_GOOGLE_SERVICE_INFO_PLIST_PATH);
  return {
    ...config,
    android: { ...config.android, ...toGoogleServicesSetting(androidGoogleServicesFilePath) },
    ios: { ...config.ios, ...toGoogleServicesSetting(iosGoogleServicesFilePath) },
    plugins: [
      ...config.plugins.map(toPluginWithIosPushSetting),
      ...toFirebaseSignInPlugins({ isAndroidFilePresent: Boolean(androidGoogleServicesFilePath), isIosFilePresent: Boolean(iosGoogleServicesFilePath) }),
    ],
  };
};

/** 파일이 있으면 그 경로, 없으면 null (환경 변수 경로 > 기본 경로) */
function findPresentFilePath(environmentFilePath, defaultFilePath) {
  const filePath = environmentFilePath || defaultFilePath;
  return fs.existsSync(path.resolve(__dirname, filePath)) ? filePath : null;
}

/** Firebase 설정 파일이 있을 때만 googleServicesFile 설정 (없어도 빌드는 됨, 그 빌드는 푸시·로그인을 못 씀) */
function toGoogleServicesSetting(googleServicesFilePath) {
  return googleServicesFilePath ? { googleServicesFile: googleServicesFilePath } : {};
}

/**
 * Firebase 로그인 plugin: 설정 파일이 하나라도 있을 때만 RNFirebase plugin 2개
 * 워크플로는 플랫폼별 prebuild(--platform)라 그 플랫폼 파일만 있으면 됨. 둘 다 없으면 빼서 로컬 빌드가 되게 함
 * Google 로그인 plugin: plist 가 없으면 공개 URL 스킴 옵션으로 (Android 웹 클라이언트 id 는 google-services.json 에서)
 */
function toFirebaseSignInPlugins({ isAndroidFilePresent, isIosFilePresent }) {
  const firebasePlugins = isAndroidFilePresent || isIosFilePresent ? FIREBASE_PLUGIN_NAMES : [];
  const googleSignInPlugin = isIosFilePresent ? GOOGLE_SIGN_IN_PLUGIN_NAME : [GOOGLE_SIGN_IN_PLUGIN_NAME, { iosUrlScheme: GOOGLE_IOS_URL_SCHEME }];
  return [...firebasePlugins, googleSignInPlugin];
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
