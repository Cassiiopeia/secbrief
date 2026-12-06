import { ALERT_CATEGORIES, type AlertCategory } from '../models/alert-category';
import { INTEREST_TAG_KINDS, type InterestTagKind } from '../models/alert-interest';
import type {
  NotificationFeedbackInterestLink,
  NotificationFeedbackKind,
  NotificationFeedbackReason,
  NotificationFeedbackResult,
} from '../models/notification-feedback';
import { isNonArrayObject, toNonBlankText } from './unknown-value-guards';

/** 사유 목록 응답 > 사유 (code·이름이 빈 행은 버림, 객체가 아니면 없음) */
export function toNotificationFeedbackReasons(value: unknown): NotificationFeedbackReason[] | undefined {
  if (!isNonArrayObject(value) || !Array.isArray(value.reasons)) return undefined;
  return value.reasons.flatMap((reason): NotificationFeedbackReason[] => {
    if (!isNonArrayObject(reason)) return [];
    const code = toNonBlankText(reason.code);
    const label = toNonBlankText(reason.label);
    return code === undefined || label === undefined ? [] : [{ code, label }];
  });
}

/** 피드백 응답 > 결과 (모르는 종류·code 는 버림, 객체가 아니면 없음) */
export function toNotificationFeedbackResult(value: unknown, sentKind: NotificationFeedbackKind): NotificationFeedbackResult | undefined {
  if (!isNonArrayObject(value)) return undefined;
  const interestLinks = Array.isArray(value.interestLinks) ? value.interestLinks.flatMap(toInterestLink) : [];
  const alertCategories = Array.isArray(value.alertCategories)
    ? value.alertCategories.flatMap((category): AlertCategory[] => {
        const knownCategory = ALERT_CATEGORIES.find((candidate) => candidate === category);
        return knownCategory === undefined ? [] : [knownCategory];
      })
    : [];
  return { kind: sentKind, interestLinks, alertCategories };
}

/** 관심 기술 연결 응답 > 연결 (모르는 종류·code 는 버림, 모양이 틀리면 없음, #308) */
export function toNotificationInterestLinks(value: unknown): NotificationFeedbackInterestLink[] | undefined {
  if (!isNonArrayObject(value) || !Array.isArray(value.interestLinks)) return undefined;
  return value.interestLinks.flatMap(toInterestLink);
}

function toInterestLink(value: unknown): NotificationFeedbackInterestLink[] {
  if (!isNonArrayObject(value)) return [];
  const kind: InterestTagKind | undefined = INTEREST_TAG_KINDS.find((candidate) => candidate === value.kind);
  const code = toNonBlankText(value.code);
  if (kind === undefined || code === undefined) return [];
  return [{ kind, code, name: toNonBlankText(value.name) ?? code, isSubscribed: value.isSubscribed === true }];
}
