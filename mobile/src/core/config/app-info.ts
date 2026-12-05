import * as Application from 'expo-application';
import Constants from 'expo-constants';
import { Platform } from 'react-native';

// 버전을 못 읽었을 때 표시
const UNKNOWN_VERSION_LABEL = '알 수 없음';

/**
 * 앱 정보: 설치된 앱의 네이티브 값 우선 (스토어 빌드와 같음), 웹·못 읽으면 app.json 값 (제보 진단 #149, 더보기 앱 정보 #230)
 * 버전 = expo.version, 빌드 = iOS buildNumber · Android versionCode
 */
export const appInfo = {
  version: Application.nativeApplicationVersion ?? Constants.expoConfig?.version ?? UNKNOWN_VERSION_LABEL,
  buildNumber:
    Application.nativeBuildVersion ??
    (Platform.OS === 'ios' ? Constants.expoConfig?.ios?.buildNumber : Constants.expoConfig?.android?.versionCode?.toString()),
} as const;

/** 버전 + 빌드 > 표시 글 ("0.15.0 (빌드 33)", 빌드 없으면 버전만) */
export function toAppVersionLabel(version: string, buildNumber: string | undefined): string {
  return buildNumber === undefined || buildNumber === '' ? version : `${version} (빌드 ${buildNumber})`;
}
