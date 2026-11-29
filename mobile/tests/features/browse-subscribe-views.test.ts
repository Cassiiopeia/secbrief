/**
 * 모아 보기 편의 기능 (#128): 묶음 키(분야·생태계·제품), 빠른 거르기, 요약 줄, 빈 상태, 모두 읽음, 영향 대상 알약 자리, 취약점 탭 고른 태그, 시트 경로
 */
import { toStartOfLocalWeek } from '@/core/format/briefing-date-formatter';
import type { CatalogTag } from '@/data/models/catalog-tag';
import { toProductTargetIndex } from '@/features/article-detail/article-briefing-view';
import { READ_ARTICLE_MAXIMUM_COUNT, toReadArticleIdsWithAll } from '@/features/articles/read-article-ids';
import { toBrowseEmptyView, toBrowseFilter, toBrowseSummaryView } from '@/features/browse/browse-list-view';
import { toBrowseTarget, toInterestTagBrowseKey } from '@/features/browse/browse-target';
import { toTagCatalogIndex } from '@/features/catalog/tag-catalog-view';
import { toInterestTagFromSheetParameters } from '@/features/interests/open-interest-tag-sheet';
import { toSelectedInterestTag, toTagChipInterestTag, toTagNewCount } from '@/features/vulnerability/vulnerability-chip-view';
import { DEFAULT_VULNERABILITY_FEED_SELECTION } from '@/features/vulnerability/vulnerability-feed-selection';

import { kisaItem } from './briefing-item-fixtures';

const productTag: CatalogTag = { kind: 'PRODUCT', code: 'sample-product', name: 'Sample Product Suite', shortName: 'Sample', displayOrder: 1, isWidelyUsed: false };
const catalogIndex = toTagCatalogIndex({ version: 'v1', tags: [productTag] });

describe('묶음 키 (분야·생태계·제품)', () => {
  test('제품 키 > 카탈로그 이름 + 모든 출처의 그 제품 조건 + 관심 기술', () => {
    const browseKey = toInterestTagBrowseKey({ kind: 'PRODUCT', code: 'sample-product' });
    expect(browseKey).toBe('product-sample-product');
    expect(toBrowseTarget(browseKey, catalogIndex)).toEqual({
      title: 'Sample Product Suite',
      filter: { interestCodes: { productCodes: ['sample-product'], fieldCodes: [], ecosystemCodes: [] } },
      interestTag: { kind: 'PRODUCT', code: 'sample-product' },
    });
  });

  test('분야·생태계 키 > 태그 조건, 카탈로그를 못 받았으면 빈 제목', () => {
    expect(toBrowseTarget('field-sample-field')).toEqual({ title: '', filter: { fieldCode: 'sample-field' }, interestTag: { kind: 'FIELD', code: 'sample-field' } });
    expect(toBrowseTarget('ecosystem-sample')?.filter).toEqual({ ecosystemCode: 'sample' });
    expect(toBrowseTarget('field-')).toBeUndefined();
  });

  test('기존 키는 그대로 (관심 기술 없음)', () => {
    expect(toBrowseTarget('urgent')?.interestTag).toBeUndefined();
  });
});

describe('빠른 거르기 > 목록 조건', () => {
  const weekStart = new Date(2026, 10, 23);
  test('이번 주는 수집 시각, 악용 중만은 KEV, 모든 날짜는 그대로', () => {
    expect(toBrowseFilter({ sourceCode: 'KISA' }, 'thisWeek', weekStart)).toEqual({ sourceCode: 'KISA', collectedSince: weekStart });
    expect(toBrowseFilter({ sourceCode: 'KISA' }, 'exploitedOnly', weekStart)).toEqual({ sourceCode: 'KISA', isKev: true });
    expect(toBrowseFilter({ sourceCode: 'KISA' }, 'allDates', weekStart)).toEqual({ sourceCode: 'KISA' });
  });

  test('이번 주 시작은 월요일 0시', () => {
    expect(toStartOfLocalWeek(new Date(2026, 10, 29, 15, 0))).toEqual(new Date(2026, 10, 23));
    expect(toStartOfLocalWeek(new Date(2026, 10, 23, 0, 0))).toEqual(new Date(2026, 10, 23));
  });
});

describe('요약 줄 (이번 주 N건 · 새 N건)', () => {
  const weekStart = new Date(2026, 10, 23);
  const thisWeek = (id: string) => ({ ...kisaItem, id, publishedAt: new Date(2026, 10, 25) });
  const lastWeek = (id: string) => ({ ...kisaItem, id, publishedAt: new Date(2026, 10, 20) });

  test('이번 주 건수와 안 읽은 건수, 모두 읽음 대상은 불러온 안 읽은 것 전부', () => {
    const summary = toBrowseSummaryView([thisWeek('1'), thisWeek('2'), lastWeek('3')], new Set(['2']), weekStart, true);
    expect(summary).toEqual({ weekCountLabel: '이번 주 2건', newCountLabel: '새 1건', unreadArticleIds: ['1', '3'] });
  });

  test('다음 쪽이 남았고 아직 이번 주 안이면 "이상", 모두 읽었으면 새 건수 없음', () => {
    const summary = toBrowseSummaryView([thisWeek('1')], new Set(['1']), weekStart, true);
    expect(summary).toEqual({ weekCountLabel: '이번 주 1건 이상', newCountLabel: undefined, unreadArticleIds: [] });
  });

  test('소식이 없으면 요약 줄 없음', () => {
    expect(toBrowseSummaryView([], new Set(), weekStart, false)).toBeUndefined();
  });
});

describe('빈 상태', () => {
  test('관심 기술 묶음이고 안 켰으면 알림 받기 권유', () => {
    expect(toBrowseEmptyView('AI 도구', 'thisWeek', { isSubscribable: true, isSubscribed: false })).toEqual({
      title: '이번 주는 조용해요',
      description: 'AI 도구 소식은 여기에 없어요. 새 소식이 오면 알려 드릴까요?',
      action: 'subscribe',
      actionLabel: '알림 받기',
    });
  });

  test('이미 켰으면 거르기를 풀 버튼, 거르지 않았으면 버튼 없음', () => {
    expect(toBrowseEmptyView('AI 도구', 'exploitedOnly', { isSubscribable: true, isSubscribed: true }).action).toBe('showAllDates');
    expect(toBrowseEmptyView('KISA 보안공지', 'allDates', { isSubscribable: false, isSubscribed: false }).action).toBeUndefined();
  });
});

test('모두 읽음: 이미 읽은 것은 그대로, 중복 없이 뒤에, 한도 유지', () => {
  expect(toReadArticleIdsWithAll(['1', '2'], ['2', '3', '3'])).toEqual(['1', '2', '3']);
  const many = Array.from({ length: READ_ARTICLE_MAXIMUM_COUNT }, (_, index) => String(index));
  expect(toReadArticleIdsWithAll(many, ['new'])).toHaveLength(READ_ARTICLE_MAXIMUM_COUNT);
});

test('영향 대상 알약 자리: 제품 이름이 든 첫 줄 (대소문자 무시), 없으면 -1', () => {
  const targets = [
    { target: '다른 앱', accessibilityLabel: '다른 앱' },
    { target: 'sample firewall OS', accessibilityLabel: 'sample firewall OS' },
  ];
  expect(toProductTargetIndex(targets, ['Sample Product Suite', 'Sample'])).toBe(1);
  expect(toProductTargetIndex(targets, ['Unrelated'])).toBe(-1);
});

describe('취약점 탭 고른 태그', () => {
  test('모든 출처의 분야 칩, 오픈소스의 생태계 칩, 악용 중·전체 칩은 없음', () => {
    expect(toSelectedInterestTag({ ...DEFAULT_VULNERABILITY_FEED_SELECTION, fieldCode: 'f' })).toEqual({ kind: 'FIELD', code: 'f' });
    expect(toSelectedInterestTag({ ...DEFAULT_VULNERABILITY_FEED_SELECTION, sourceGroup: 'openSource', ecosystemCode: 'e' })).toEqual({ kind: 'ECOSYSTEM', code: 'e' });
    expect(toSelectedInterestTag({ ...DEFAULT_VULNERABILITY_FEED_SELECTION, segment: 'exploited', fieldCode: 'f' })).toBeUndefined();
    expect(toTagChipInterestTag(DEFAULT_VULNERABILITY_FEED_SELECTION, 'all')).toBeUndefined();
  });

  test('새 건수는 칩 +N 과 같은 값 (0 이면 없음)', () => {
    const counts = {
      since: new Date(),
      totalCount: 3,
      exploitedCount: 0,
      kisaCount: 0,
      newsCount: 0,
      fieldCounts: [{ code: 'f', count: 3, sampleNames: [] }, { code: 'z', count: 0, sampleNames: [] }],
      ecosystemCounts: [],
      countBySourceCode: {},
    };
    expect(toTagNewCount({ kind: 'FIELD', code: 'f' }, counts)).toBe(3);
    expect(toTagNewCount({ kind: 'FIELD', code: 'z' }, counts)).toBeUndefined();
  });
});

test('시트 경로 조건 > 관심 기술 (모르는 종류·빈 code 는 없음)', () => {
  expect(toInterestTagFromSheetParameters({ kind: 'FIELD', code: 'f' })).toEqual({ kind: 'FIELD', code: 'f' });
  expect(toInterestTagFromSheetParameters({ kind: 'PRODUCT_GROUP', code: 'g' })).toBeUndefined();
  expect(toInterestTagFromSheetParameters({ kind: 'FIELD', code: ' ' })).toBeUndefined();
});
