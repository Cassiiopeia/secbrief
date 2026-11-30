import Constants from 'expo-constants';
import { Platform } from 'react-native';

/** 앱 정보: 버전은 app.json 의 expo.version (못 읽으면 알 수 없음), 빌드 번호는 플랫폼별 app.json 값 (제보 진단, #149) */
export const appInfo = {
  version: Constants.expoConfig?.version ?? '알 수 없음',
  buildNumber: Platform.OS === 'ios' ? Constants.expoConfig?.ios?.buildNumber : Constants.expoConfig?.android?.versionCode?.toString(),
} as const;
