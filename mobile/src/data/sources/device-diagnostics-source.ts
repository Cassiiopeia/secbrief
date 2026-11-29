/**
 * 제보 진단 모으기 (#149, schemaVersion 1): 앱·기기·언어·화면 설정·네트워크·알림 설정 요약(개수·켬 여부만) + 메모리 기록 4종
 * 빼는 것: 푸시 토큰, 관심 기술 이름, 방해 금지 시각, IP, 기기 이름 / 항목별 실패는 빈 값 (제보는 보냄)
 */
import * as Device from 'expo-device';
import { getNetworkStateAsync } from 'expo-network';
import { AccessibilityInfo, Appearance, Dimensions, PixelRatio, Platform } from 'react-native';

import { appInfo } from '@/core/config/app-info';
import { readDiagnosticRecords } from '@/core/diagnostics/app-diagnostic-recorder';

import { countAlertInterests } from '../models/alert-interest';
import type { FeedbackDiagnostics } from '../models/feedback';
import { readEnabledAlertCategories } from './alert-category-storage';
import { readStoredAlertDigestSettings, readStoredAlertInterests } from './alert-interest-storage';
import { readPushPermissionStatusText } from './device-notification-client';
import { readStoredQuietHours } from './quiet-hours-storage';

/** 서버로 보내는 플랫폼 이름 (IOS, ANDROID, WEB) */
export function toFeedbackPlatform(): string {
  return Platform.OS.toUpperCase();
}

/** OS 버전 (expo-device 가 못 주면 Platform.Version) */
export function toOsVersion(): string | undefined {
  return Device.osVersion ?? (Platform.OS === 'web' ? undefined : String(Platform.Version));
}

export async function collectFeedbackDiagnostics(): Promise<FeedbackDiagnostics> {
  const screenSize = Dimensions.get('window');
  const resolvedDateTimeOptions = Intl.DateTimeFormat().resolvedOptions();
  const [network, notifications, isReduceMotionEnabled, isScreenReaderEnabled] = await Promise.all([
    readNetworkSummary(),
    readNotificationSummary(),
    AccessibilityInfo.isReduceMotionEnabled().catch(() => undefined),
    AccessibilityInfo.isScreenReaderEnabled().catch(() => undefined),
  ]);
  return {
    schemaVersion: 1,
    collectedAt: new Date().toISOString(),
    app: { version: appInfo.version, buildNumber: appInfo.buildNumber, isDevelopmentBuild: __DEV__ },
    device: {
      platform: toFeedbackPlatform(),
      osVersion: toOsVersion(),
      model: Device.modelName ?? undefined,
      manufacturer: Device.manufacturer ?? undefined,
      isPhysicalDevice: Device.isDevice,
      screenWidthPoints: Math.round(screenSize.width),
      screenHeightPoints: Math.round(screenSize.height),
      pixelRatio: PixelRatio.get(),
    },
    locale: { languageTag: resolvedDateTimeOptions.locale, timeZone: resolvedDateTimeOptions.timeZone },
    accessibility: {
      fontScale: PixelRatio.getFontScale(),
      colorScheme: Appearance.getColorScheme() ?? undefined,
      isReduceMotionEnabled,
      isScreenReaderEnabled,
    },
    network,
    notifications,
    ...readDiagnosticRecords(),
  };
}

async function readNetworkSummary(): Promise<FeedbackDiagnostics['network']> {
  try {
    const networkState = await getNetworkStateAsync();
    return {
      type: networkState.type,
      isConnected: networkState.isConnected ?? undefined,
      isInternetReachable: networkState.isInternetReachable ?? undefined,
    };
  } catch {
    return {};
  }
}

// 알림 설정은 개수·켬 여부·받는 방식만 (관심 기술 이름·방해 금지 시각은 보내지 않음)
async function readNotificationSummary(): Promise<FeedbackDiagnostics['notifications']> {
  const [permissionStatus, enabledAlertCategories, interests, quietHours, digestSettings] = await Promise.all([
    readPushPermissionStatusText(),
    readEnabledAlertCategories(),
    readStoredAlertInterests(),
    readStoredQuietHours(),
    readStoredAlertDigestSettings(),
  ]);
  return {
    permissionStatus,
    enabledAlertCategoryCount: enabledAlertCategories.length,
    interestCount: countAlertInterests(interests),
    isQuietHoursEnabled: quietHours.isEnabled,
    deliveryMode: digestSettings.deliveryMode,
  };
}
