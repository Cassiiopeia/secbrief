/**
 * 기기 저장소 공통: 저장 키 목록, JSON 읽기(실패 시 기본값)·쓰기
 * AsyncStorage 는 이 파일에서만 부름 (tests/architecture 가 확인)
 */
import AsyncStorage from '@react-native-async-storage/async-storage';

// 기기 저장소 키 18개 (값은 JSON, 관심 기술·받는 방식은 기기 등록 때 서버에도 보냄)
// 보안 저장소(SecureStore) 키: 영문·숫자·. - _ 만 가능
export const SECURE_STORAGE_KEYS = {
  currentPushUnlinkKey: 'secbrief.push-unlink.current',
  pendingPushUnlinkKeys: 'secbrief.push-unlink.pending',
} as const;

export const DEVICE_STORAGE_KEYS = {
  // 방해 금지 시간 (예: {"isEnabled":true,"startTime":"22:00","endTime":"08:00","timeZone":"Asia/Seoul"})
  quietHours: 'secbrief.quietHours',
  // 켠 알림 종류 (배열, 예: ["KEV","CRITICAL_CVE"])
  enabledAlertCategories: 'secbrief.enabledAlertCategories',
  // 알림함 읽음 기록 (예: {"seenUpToIdByKind":{"ALERT":42},"openedNotificationIds":[40,42]})
  notificationReadState: 'secbrief.notificationReadState',
  // 읽은 기사 ID (배열, 최근에 읽은 것이 뒤)
  readArticleIds: 'secbrief.readArticleIds',
  // 서버 분류 태그 카탈로그 사본 (예: {"version":"a1b2","tags":[{"kind":"FIELD","code":"os",...}]})
  tagCatalog: 'secbrief.tagCatalog',
  // 관심 기술 code (예: {"productCodes":["fortinet"],"fieldCodes":[],"ecosystemCodes":["maven"]})
  alertInterests: 'secbrief.alertInterests',
  // 관심 소식 받는 방식 (예: {"deliveryMode":"DIGEST","digestTime":"08:00"})
  alertDigest: 'secbrief.alertDigest',
  // 관심 기술 처음 안내를 닫았는지 (true 면 다시 안 보임)
  interestPromptDismissed: 'secbrief.interestPromptDismissed',
  // 분야·생태계·제품을 본 기록 (#128 한 번 안내, 예: {"viewedAtListByTagKey":{"FIELD:network":["2026-11-29T01:00:00.000Z"]},"dismissedTagKeys":[],"lastPromptDayKey":"2026-11-29"})
  tagViewHistory: 'secbrief.tagViewHistory',
  // 공지 모달 "일주일간 보지 않기" ("번호:판" > 다시 보일 시각, 예: {"41:2":"2026-12-06T09:00:00.000Z"}, #130)
  noticeModalSnoozes: 'secbrief.noticeModalSnoozes',
  // 앱 설치 id (제보 속도 제한·같은 기기 묶기용 임의 UUID, 서버는 해시만 저장, #149)
  installationId: 'secbrief.installationId',
  // 못 보낸 제보 보관함 (최대 5건, 예: [{"localId":"…","report":{…},"images":[{"uri":"file:…"}],"attemptCount":1,"queuedAt":"…"}])
  feedbackOutbox: 'secbrief.feedbackOutbox',
  // 논문 묶음 알림 설정 (#193, 예: {"cadence":"WEEKLY","topicCodes":["AI_SECURITY"],"dayOfWeek":"MONDAY","deliveryTime":"09:00"})
  paperDigest: 'secbrief.paperDigest',
  // 첫 실행 서울 날짜 (재방문 코호트 시작, #127, 예: "2026-11-20")
  firstOpenedOn: 'secbrief.firstOpenedOn',
  // 앱 열림을 마지막으로 보낸 서울 날짜 (하루 1번, 예: "2026-12-01")
  lastAppOpenReportedOn: 'secbrief.lastAppOpenReportedOn',
  // 저장한 소식 (최신 저장이 앞, 최대 300, 로그인하면 계정 값의 사본, 예: [{"articleId":"12","savedAt":"2026-12-01T01:00:00.000Z"}])
  // 마지막으로 로그인한 공급자 (로그아웃 뒤에도 남김, 계정 삭제 때 지움, 예: "KAKAO", #239)
  lastSignInProvider: 'secbrief.lastSignInProvider',
  // 기기 값 옮기기 답을 기다리는 중 (true 면 계정 값으로 기기를 덮어쓰지 않음, #239)
  isDeviceStateDecisionPending: 'secbrief.isDeviceStateDecisionPending',
  // 첫 로그인에서 옮기지 않은 기기 값 (로그아웃하면 되돌림, 예: {"interests":{…},"digest":{…},"savedArticles":[],"readArticleIds":["12"]}, #239)
  deviceStateBackup: 'secbrief.deviceStateBackup',
  // 마지막 스토어 평점 요청 (#345, 예: {"requestedOn":"2026-12-07","appVersion":"0.22.0"})
  storeReviewRequest: 'secbrief.storeReviewRequest',
} as const;

export type DeviceStorageKey = (typeof DEVICE_STORAGE_KEYS)[keyof typeof DEVICE_STORAGE_KEYS];

/** 저장값 읽기: 없음·읽기 실패·깨진 JSON·변환 실패 > fallbackValue, 있으면 toStoredValue(파싱한 값) */
export async function readStoredJson<T>(
  storageKey: DeviceStorageKey,
  toStoredValue: (parsedValue: unknown) => T,
  fallbackValue: T,
): Promise<T> {
  try {
    const storedText = await AsyncStorage.getItem(storageKey);
    return storedText === null ? fallbackValue : toStoredValue(JSON.parse(storedText));
  } catch {
    return fallbackValue;
  }
}

/** 저장값 있음 여부 (읽기 실패는 그대로 던짐: 있는 값을 덮어쓰지 않아야 할 때) */
export async function hasStoredValue(storageKey: DeviceStorageKey): Promise<boolean> {
  return (await AsyncStorage.getItem(storageKey)) !== null;
}

/** 값 저장 (JSON 글자로) */
export async function saveStoredJson(storageKey: DeviceStorageKey, value: unknown): Promise<void> {
  await AsyncStorage.setItem(storageKey, JSON.stringify(value));
}
