import { toKoreanClockTime } from '@/core/format/notification-date-formatter';
import type { PaperTopic } from '@/data/models/paper';
import {
  PAPER_DIGEST_DAYS_OF_WEEK,
  type PaperDigestDayOfWeek,
  type PaperDigestSettings,
} from '@/data/models/paper-digest-settings';
import type { SbFilterChipOption, SbPickOption } from '@/design';

import type { PaperDigestSaveResult } from './paper-digest-service';

/**
 * 논문 묶음 알림 (#193) 문구·상태 변환 단일 원본: 더보기 구역과 논문 탭 알약이 함께 씀
 * 구독 분야가 빈 목록이면 모든 분야 (서버 계약)
 */

/** 더보기 구역 제목·스위치 문구 */
export const PAPER_DIGEST_TEXTS = {
  sectionTitle: '새 논문 묶음',
  sectionCaption: '고른 분야의 새 논문을 일주일에 한 번 모아 드려요',
  switchTitle: '새 논문 묶음 받기',
  topicTitle: '받을 분야',
  topicCaption: '고르지 않으면 모든 분야를 모아 드려요',
  dayTitle: '받는 요일',
  timeTitle: '받는 시각',
} as const;

/** 논문 탭 알약 글자 (#128 알림 받기 알약과 같은 말) */
export const PAPER_DIGEST_PILL_LABELS = { off: '알림 받기', on: '알림 받는 중' } as const;

// 요일 이름 (서버 java.time.DayOfWeek 순서)
const DAY_OF_WEEK_LABELS: Record<PaperDigestDayOfWeek, string> = {
  MONDAY: '월요일',
  TUESDAY: '화요일',
  WEDNESDAY: '수요일',
  THURSDAY: '목요일',
  FRIDAY: '금요일',
  SATURDAY: '토요일',
  SUNDAY: '일요일',
};

/** 받는 요일 칩 7개 (월요일부터, 칩 글자는 한 글자: 월) */
export function toPaperDigestDayOptions(): SbFilterChipOption<PaperDigestDayOfWeek>[] {
  return PAPER_DIGEST_DAYS_OF_WEEK.map((dayOfWeek) => ({ value: dayOfWeek, label: DAY_OF_WEEK_LABELS[dayOfWeek].charAt(0) }));
}

/** 분야 목록 > 고르기 칩 (서버 분야 이름 그대로) */
export function toPaperDigestTopicOptions(topics: PaperTopic[]): SbPickOption[] {
  return topics.map((topic) => ({ value: topic.code, label: topic.name }));
}

/** 받는 때 (예: 월요일 오전 9:00) */
export function toPaperDigestScheduleLabel(settings: PaperDigestSettings): string {
  return `${DAY_OF_WEEK_LABELS[settings.dayOfWeek]} ${toKoreanClockTime(settings.deliveryTime)}`;
}

/** 스위치 아래 줄: 켜짐 매주 언제 · 몇 분야, 꺼짐 기본 안내 */
export function toPaperDigestSwitchDetail(settings: PaperDigestSettings, topicNameByCode: ReadonlyMap<string, string>): string {
  if (settings.cadence === 'OFF') return '받지 않아요';
  return `매주 ${toPaperDigestScheduleLabel(settings)} · ${toPaperDigestTopicSummary(settings, topicNameByCode)}`;
}

/** 구독 분야 요약: 빈 목록 모든 분야, 1개 이름, 여러 개 첫 이름 외 N개 (지금 보이지 않는 code 는 셈하지 않음) */
export function toPaperDigestTopicSummary(settings: PaperDigestSettings, topicNameByCode: ReadonlyMap<string, string>): string {
  const topicNames = settings.topicCodes.flatMap((code) => topicNameByCode.get(code) ?? []);
  if (topicNames.length === 0) return '모든 분야';
  if (topicNames.length === 1) return topicNames[0];
  return `${topicNames[0]} 외 ${topicNames.length - 1}개`;
}

/** 이 분야 묶음을 받는지 (켜져 있고 분야 목록이 비었거나 들어 있음) */
export function isPaperTopicSubscribed(settings: PaperDigestSettings, topicCode: string): boolean {
  return settings.cadence === 'WEEKLY' && (settings.topicCodes.length === 0 || settings.topicCodes.includes(topicCode));
}

/** 모든 분야 묶음을 받는지 (켜져 있고 분야를 고르지 않음) */
export function isAllPaperTopicsSubscribed(settings: PaperDigestSettings): boolean {
  return settings.cadence === 'WEEKLY' && settings.topicCodes.length === 0;
}

/**
 * 논문 탭 분야 알약 누름 > 다음 설정
 * 켜기: 꺼져 있으면 이 분야만 켬, 켜져 있으면 목록에 더함. 끄기: 모든 분야였으면 나머지 보이는 분야로, 마지막 분야면 묶음 끔
 */
export function toPaperDigestWithTopic(
  settings: PaperDigestSettings,
  topicCode: string,
  isSubscribed: boolean,
  visibleTopicCodes: string[],
): PaperDigestSettings {
  if (isSubscribed) {
    const topicCodes = settings.cadence === 'OFF' ? [topicCode] : toSortedUniqueCodes([...settings.topicCodes, topicCode]);
    return { ...settings, cadence: 'WEEKLY', topicCodes };
  }
  const subscribedCodes = settings.topicCodes.length === 0 ? visibleTopicCodes : settings.topicCodes;
  const remainingCodes = subscribedCodes.filter((code) => code !== topicCode);
  if (remainingCodes.length === 0) return { ...settings, cadence: 'OFF', topicCodes: [] };
  return { ...settings, topicCodes: toSortedUniqueCodes(remainingCodes) };
}

/** 더보기 분야 칩 누름 > 다음 설정 (켜짐 유지, 모두 빼면 빈 목록 = 모든 분야) */
export function toPaperDigestWithToggledTopic(settings: PaperDigestSettings, topicCode: string): PaperDigestSettings {
  const topicCodes = settings.topicCodes.includes(topicCode)
    ? settings.topicCodes.filter((code) => code !== topicCode)
    : toSortedUniqueCodes([...settings.topicCodes, topicCode]);
  return { ...settings, topicCodes };
}

/** 저장 결과 > 알림 막대 문구 (켬·끔·바꿈 한 줄, 받는 때·분야는 화면에 보임. 알림을 못 쓰는 기기면 앱 안내를 붙임) */
export function toPaperDigestSavedMessage(previousSettings: PaperDigestSettings, saveResult: PaperDigestSaveResult): string {
  const deviceOnlySuffix = saveResult.outcome === 'deviceOnly' ? '. 알림은 앱에서 받을 수 있어요' : '';
  if (saveResult.settings.cadence === 'OFF') return `새 논문 묶음을 껐어요${deviceOnlySuffix}`;
  const verb = previousSettings.cadence === 'OFF' ? '켰어요' : '바꿨어요';
  return `새 논문 묶음을 ${verb}${deviceOnlySuffix}`;
}

/** 저장 실패 알림 막대 문구 (에러 코드 함께, 화면은 이전 값으로 돌아감) */
export function toPaperDigestFailedMessage(errorCode: string): string {
  return `새 논문 묶음을 저장하지 못했어요. 다시 눌러 주세요 (${errorCode})`;
}

// 서버가 돌려주는 순서(글자순)와 같게 맞춤
function toSortedUniqueCodes(codes: string[]): string[] {
  return [...new Set(codes)].sort();
}
