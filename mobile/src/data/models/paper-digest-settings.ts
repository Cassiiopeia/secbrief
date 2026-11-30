import { isNonArrayObject } from '../mappers/unknown-value-guards';
import { isTimeOfDay } from './quiet-hours';

/**
 * 논문 묶음 알림 설정 (#193): 주기, 구독 분야(빈 목록 = 모든 분야), 요일, 시각
 * 기본은 꺼짐. 저장은 PUT /api/v1/push-devices/paper-digest (기존 기기 등록 PUT 은 이 설정을 건드리지 않음)
 */
// 주기 2개: OFF 받지 않음, WEEKLY 주간 묶음 (서버 PaperDigestCadence)
export const PAPER_DIGEST_CADENCES = ['OFF', 'WEEKLY'] as const;
export type PaperDigestCadence = (typeof PAPER_DIGEST_CADENCES)[number];

// 요일 7개 (서버 java.time.DayOfWeek, 월요일부터)
export const PAPER_DIGEST_DAYS_OF_WEEK = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const;
export type PaperDigestDayOfWeek = (typeof PAPER_DIGEST_DAYS_OF_WEEK)[number];

export interface PaperDigestSettings {
  cadence: PaperDigestCadence;
  /** paper_topic.code (빈 목록 = 모든 분야) */
  topicCodes: string[];
  dayOfWeek: PaperDigestDayOfWeek;
  /** "HH:mm" (24시간) */
  deliveryTime: string;
}

// 서버 기본값과 같음: 꺼짐, 모든 분야, 월요일 09:00
export const DEFAULT_PAPER_DIGEST_SETTINGS: PaperDigestSettings = {
  cadence: 'OFF',
  topicCodes: [],
  dayOfWeek: 'MONDAY',
  deliveryTime: '09:00',
};

/** 저장값·서버 응답 > 설정 (모르는 값은 기본값으로, 객체가 아니면 없음) */
export function toPaperDigestSettings(value: unknown): PaperDigestSettings | undefined {
  if (!isNonArrayObject(value)) return undefined;
  const cadence = PAPER_DIGEST_CADENCES.find((knownCadence) => knownCadence === value.cadence) ?? DEFAULT_PAPER_DIGEST_SETTINGS.cadence;
  const dayOfWeek = PAPER_DIGEST_DAYS_OF_WEEK.find((knownDay) => knownDay === value.dayOfWeek) ?? DEFAULT_PAPER_DIGEST_SETTINGS.dayOfWeek;
  const topicCodes = Array.isArray(value.topicCodes) ? value.topicCodes.filter((code): code is string => typeof code === 'string') : [];
  const deliveryTime = isTimeOfDay(value.deliveryTime) ? value.deliveryTime : DEFAULT_PAPER_DIGEST_SETTINGS.deliveryTime;
  return { cadence, topicCodes, dayOfWeek, deliveryTime };
}
