import { router } from 'expo-router';

import type { InterestTag } from '@/data/models/alert-interest';

import { toBrowseHref, toInterestTagBrowseKey } from './browse-target';

/** 분야·생태계·제품 모아 보기 열기 (#128: 제품 칩, 길게 누르기 시트) */
export function openInterestTagArticles(tag: InterestTag): void {
  router.push(toBrowseHref(toInterestTagBrowseKey(tag)));
}

/** 제품 칩 > 제품 화면 (모든 출처의 그 제품 소식 + 알림 받기) */
export function openProductArticles(productCode: string): void {
  openInterestTagArticles({ kind: 'PRODUCT', code: productCode });
}
