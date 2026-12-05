import { type PushDeviceRegistration, type PushDeviceSettings, type SwitchableAlertCategory, toAlertCategories } from '../models/alert-category';
import { type AlertDigestSettings, type AlertInterests, type InterestTag, toAlertDigestSettings, toAlertInterests } from '../models/alert-interest';
import { type AlertEstimate, toAlertEstimate } from '../models/alert-estimate';
import type { PushUnlinkKey } from '../models/push-unlink-key';
import { toQuietHours } from '../models/quiet-hours';
import { postApiData, putApiData, sendApiRequestWithoutResponse } from './secbrief-api-client';

// 서버 응답: 저장된 알림 종류 + 방해 금지 시간·관심 기술·받는 방식 (이 필드들이 생기기 전 서버는 주지 않음)
interface PushDeviceApiResponse {
  enabledAlertCategories: string[];
  quietHours?: unknown;
  interests?: unknown;
  digest?: unknown;
  unlinkKey?: unknown;
}

/** 푸시 기기 등록·갱신: PUT /api/v1/push-devices > 서버에 저장된 설정 */
export async function savePushDevice(registration: PushDeviceRegistration): Promise<PushDeviceSettings> {
  return toPushDeviceSettings(await putApiData<PushDeviceApiResponse>('/api/v1/push-devices', registration));
}

/** 해제 키로 이 기기의 계정 연결 끊기: POST /api/v1/push-devices/unlink (로그인 없이 됨) */
export async function unlinkPushDevice(unlinkKey: PushUnlinkKey): Promise<void> {
  await sendApiRequestWithoutResponse('POST', '/api/v1/push-devices/unlink', unlinkKey);
}

/** 관심 기술 1개 켜기·끄기 요청 (#128): 기기 토큰 + 플랫폼 + 종류·code + 켤지 */
export interface PushDeviceInterestToggle extends InterestTag {
  pushToken: string;
  platform: PushDeviceRegistration['platform'];
  isSubscribed: boolean;
}

/** 관심 기술 1개 켜기·끄기: PUT /api/v1/push-devices/interest > 서버에 저장된 설정 전체 (다른 관심 기술은 그대로) */
export async function savePushDeviceInterest(toggle: PushDeviceInterestToggle): Promise<PushDeviceSettings> {
  return toPushDeviceSettings(await putApiData<PushDeviceApiResponse>('/api/v1/push-devices/interest', toggle));
}

// 기기 등록 응답 > 저장된 설정 (등록·관심 기술 1개 켜기 공통)
function toPushDeviceSettings(response: PushDeviceApiResponse): PushDeviceSettings {
  return {
    enabledAlertCategories: toAlertCategories(response.enabledAlertCategories),
    quietHours: toQuietHours(response.quietHours),
    interests: toAlertInterests(response.interests),
    digest: toAlertDigestSettings(response.digest),
    unlinkKey: typeof response.unlinkKey === 'string' ? response.unlinkKey : undefined,
  };
}

/** 알림 횟수 추정에 보내는 설정 (기기 등록 없이 계산만) */
export interface AlertEstimateRequest {
  enabledAlertCategories: SwitchableAlertCategory[];
  interests: AlertInterests;
  digest: AlertDigestSettings;
  timeZone: string;
}

/** 어제 기준 알림 횟수: POST /api/v1/push-devices/alert-estimate */
export async function fetchAlertEstimate(request: AlertEstimateRequest): Promise<AlertEstimate | undefined> {
  return toAlertEstimate(await postApiData<unknown>('/api/v1/push-devices/alert-estimate', request));
}
