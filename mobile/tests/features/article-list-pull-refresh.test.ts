/**
 * 새로고침 결과 알림 (#140): 새로 들어온 건수 세기, 새 글이 있을 때만 문구
 */
import { countNewArticleIds, toRefreshResultMessage } from '../../src/features/articles/use-article-list-pull-refresh';

// 디자인 시스템 전체(네이티브 부품)를 불러오지 않게 알림 막대만 흉내 냄 (jest 가 import 보다 먼저 올림)
jest.mock('@/design', () => ({ showSbToast: jest.fn(), playSbHaptic: jest.fn() }));

describe('새로고침 결과', () => {
  test('새로고침 뒤 처음 보이는 id 만 센다 (순서가 바뀐 것은 새 글 아님)', () => {
    expect(countNewArticleIds(['a', 'b', 'c'], ['x', 'y', 'a', 'b', 'c'])).toBe(2);
    expect(countNewArticleIds(['a', 'b'], ['b', 'a'])).toBe(0);
  });

  test('새 글이 있을 때만 문구 (해요체)', () => {
    expect(toRefreshResultMessage(0)).toBeUndefined();
    expect(toRefreshResultMessage(3)).toBe('새 소식 3건을 가져왔어요');
  });
});
