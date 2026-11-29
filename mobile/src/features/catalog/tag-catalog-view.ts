import type { CatalogTag, CatalogTagKind, TagCatalog } from '@/data/models/catalog-tag';

/** 카탈로그 색인: 종류별 목록(순서 그대로) + code 로 찾기 */
export interface TagCatalogIndex {
  version: string;
  topics: CatalogTag[];
  fields: CatalogTag[];
  ecosystems: CatalogTag[];
  productGroups: CatalogTag[];
  products: CatalogTag[];
  findTag: (kind: CatalogTagKind, code: string | undefined) => CatalogTag | undefined;
}

/** 카탈로그 > 색인 (모르는 code 는 찾지 못함: 그 태그는 그리지 않음) */
export function toTagCatalogIndex(catalog: TagCatalog): TagCatalogIndex {
  const tagByKey = new Map(catalog.tags.map((tag) => [`${tag.kind}:${tag.code}`, tag]));
  const ofKind = (kind: CatalogTagKind) => catalog.tags.filter((tag) => tag.kind === kind);
  return {
    version: catalog.version,
    topics: ofKind('TOPIC'),
    fields: ofKind('FIELD'),
    ecosystems: ofKind('ECOSYSTEM'),
    productGroups: ofKind('PRODUCT_GROUP'),
    products: ofKind('PRODUCT'),
    findTag: (kind, code) => (code === undefined ? undefined : tagByKey.get(`${kind}:${code}`)),
  };
}

/** code > 짧은 이름 (모르는 code 는 없음) */
export function toTagShortName(index: TagCatalogIndex, kind: CatalogTagKind, code: string | undefined): string | undefined {
  return index.findTag(kind, code)?.shortName;
}
