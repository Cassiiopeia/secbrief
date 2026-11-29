import { router } from 'expo-router';

import { INTEREST_TAG_KINDS, type InterestTag } from '@/data/models/alert-interest';

import { APP_ROUTES } from '../navigation/app-routes';

// 시트 경로 조건 이름 (?kind=FIELD&code=…)
export type InterestTagSheetParameters = { kind?: string; code?: string };

/** 분야·생태계 칩 길게 누르기 > 알림 받기 시트 (#128 시안 c) */
export function openInterestTagSheet(tag: InterestTag): void {
  router.push({ pathname: APP_ROUTES.interestTagSheet, params: { kind: tag.kind, code: tag.code } });
}

/** 경로 조건 > 관심 기술 (모르는 종류·빈 code 는 없음) */
export function toInterestTagFromSheetParameters(parameters: InterestTagSheetParameters): InterestTag | undefined {
  const kind = INTEREST_TAG_KINDS.find((candidate) => candidate === parameters.kind);
  const code = parameters.code?.trim();
  return kind === undefined || code === undefined || code === '' ? undefined : { kind, code };
}
