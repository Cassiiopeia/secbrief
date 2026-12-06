import { toNonBlankText, isNonArrayObject } from '../mappers/unknown-value-guards';
import { fetchApiData } from './secbrief-api-client';

export interface SecurityGlossaryTerm {
  code: string;
  name: string;
  aliases: string[];
  definition: string;
  sourceUrl: string;
}

const GLOSSARY_PATH = '/api/v1/glossary';

export async function fetchSecurityGlossary(): Promise<SecurityGlossaryTerm[]> {
  const response = await fetchApiData<unknown>(GLOSSARY_PATH);
  return Array.isArray(response) ? response.flatMap(toPublishedGlossaryTerm) : [];
}

/** 풀이와 출처를 함께 받은 항목만 터치 대상으로 써요. */
function toPublishedGlossaryTerm(value: unknown): SecurityGlossaryTerm[] {
  if (!isNonArrayObject(value)) return [];
  const code = toNonBlankText(value.code);
  const name = toNonBlankText(value.name);
  const definition = toNonBlankText(value.definition);
  const sourceUrl = toNonBlankText(value.sourceUrl);
  const aliases = Array.isArray(value.aliases)
    ? value.aliases.map(toNonBlankText).filter((alias): alias is string => alias !== undefined)
    : [];
  if (!code || !name || !definition || !sourceUrl || !/^https:\/\//i.test(sourceUrl) || aliases.length === 0) return [];
  return [{ code, name, definition, aliases, sourceUrl }];
}
