import type { SecurityGlossaryTerm } from '@/data/sources/security-glossary-source';

export interface GlossaryMatch {
  offset: number;
  text: string;
  term: SecurityGlossaryTerm;
}

const ASCII_WORD = /[a-z0-9_]/i;
const REGEX_SPECIAL_CHARACTERS = /[.*+?^${}()|[\]\\]/g;

export function createGlossaryMatcher(terms: SecurityGlossaryTerm[]): (text: string) => GlossaryMatch[] {
  const termByAlias = new Map<string, SecurityGlossaryTerm>();
  for (const term of terms) {
    for (const alias of term.aliases) {
      const normalized = alias.trim().toLowerCase();
      if (normalized !== '' && !termByAlias.has(normalized)) termByAlias.set(normalized, term);
    }
  }
  if (termByAlias.size === 0) return () => [];

  // 영문 약어는 영문 단어 내부에서 무시하고, 한글 조사는 붙어 있어도 읽어요.
  const aliases = [...termByAlias.keys()].sort((left, right) => right.length - left.length)
    .map((alias) => alias.replace(REGEX_SPECIAL_CHARACTERS, '\\$&'));
  const pattern = new RegExp(aliases.join('|'), 'gi');
  return (text) => {
    const matches: GlossaryMatch[] = [];
    for (const match of text.matchAll(pattern)) {
      const label = match[0];
      const offset = match.index;
      if (ASCII_WORD.test(label[0] ?? '') && ASCII_WORD.test(text[offset - 1] ?? '')) continue;
      if (ASCII_WORD.test(label.at(-1) ?? '') && ASCII_WORD.test(text[offset + label.length] ?? '')) continue;
      const term = termByAlias.get(label.toLowerCase());
      if (term !== undefined) matches.push({ offset, text: label, term });
    }
    return matches;
  };
}
