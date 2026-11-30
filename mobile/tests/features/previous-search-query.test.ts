
import { toPreviousSearchQuery } from '@/features/search/previous-search-query';

// 앞 검색어 고르기: 30초 안 + 다른 검색어일 때만 보냄 (#166)
describe('toPreviousSearchQuery', () => {
  const previousSearch = { query: '웹 로직', searchedAtMilliseconds: 1_000 };

  it('30초 안 다른 검색어면 앞 검색어를 돌려줘요', () => {
    expect(toPreviousSearchQuery(previousSearch, 'weblogic', 31_000)).toBe('웹 로직');
  });

  it('30초가 지났거나 같은 검색어거나 첫 검색이면 보내지 않아요', () => {
    expect(toPreviousSearchQuery(previousSearch, 'weblogic', 31_001)).toBeUndefined();
    expect(toPreviousSearchQuery(previousSearch, '웹 로직', 2_000)).toBeUndefined();
    expect(toPreviousSearchQuery(undefined, 'weblogic', 2_000)).toBeUndefined();
  });
});
