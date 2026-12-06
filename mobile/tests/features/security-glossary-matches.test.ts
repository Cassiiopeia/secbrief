import type { SecurityGlossaryTerm } from '@/data/sources/security-glossary-source';
import { createGlossaryMatcher } from '@/features/article-detail/security-glossary-matches';

function term(code: string, aliases: string[]): SecurityGlossaryTerm {
  return { code, name: code, aliases, definition: '예시 설명', sourceUrl: 'https://example.org/' };
}

describe('기사 인라인 용어', () => {
  it('긴 별칭을 먼저 찾고 한글 조사가 붙은 약어도 찾는다', () => {
    const find = createGlossaryMatcher([term('kev', ['KEV']), term('cisa-kev', ['CISA KEV'])]);
    expect(find('CISA KEV와 kev를 봐요').map((match) => [match.text, match.term.code, match.offset]))
      .toEqual([['CISA KEV', 'cisa-kev', 0], ['kev', 'kev', 10]]);
  });

  it('영문 단어 내부를 건너뛰고 정규식 문자가 들어간 별칭을 그대로 비교한다', () => {
    const find = createGlossaryMatcher([term('rce', ['RCE']), term('literal', ['C++'])]);
    expect(find('source rce2 RCE를 C++에서 봐요').map((match) => match.text)).toEqual(['RCE', 'C++']);
  });

  it('사전이 비었으면 원문에 표시를 추가하지 않는다', () => {
    expect(createGlossaryMatcher([])('권한 상승과 RCE')).toEqual([]);
  });
});
