import fs from 'fs';
import path from 'path';

import type { CatalogTag } from '@/data/models/catalog-tag';
import { replaceTopicCatalog } from '@/features/catalog/topic-catalog';

// 서버 주제 시드 (단일 원본): 운영과 같은 주제 code·이름으로 시험
const TOPIC_SEED_MIGRATION_PATH = path.join(
  __dirname,
  '../../../server/SB-Web/src/main/resources/db/migration/V0.11.0__add_topic_catalog_and_tag_proposal.sql',
);
// ('CODE', '이름', '짧은 이름', 순서, ...
const TOPIC_SEED_ROW_PATTERN = /\('([A-Z][A-Z0-9_]*)', '([^']+)', '([^']+)', (\d+),/g;

/** 시드 주제 > 카탈로그 TOPIC 항목 (순서대로) */
export function readSeedTopicTags(): CatalogTag[] {
  const migrationSql = fs.readFileSync(TOPIC_SEED_MIGRATION_PATH, 'utf-8');
  return [...migrationSql.matchAll(TOPIC_SEED_ROW_PATTERN)]
    .map(([, code, name, shortName, displayOrder]) => ({
      kind: 'TOPIC' as const,
      code,
      name,
      shortName,
      displayOrder: Number(displayOrder),
      isWidelyUsed: false,
    }))
    .sort((left, right) => left.displayOrder - right.displayOrder);
}

/** 주제 이름 조회를 시드 주제로 채움 (앱이 카탈로그를 받은 상태) */
export function loadSeedTopicCatalog(): void {
  replaceTopicCatalog(readSeedTopicTags());
}
