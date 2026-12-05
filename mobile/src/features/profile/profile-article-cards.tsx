import type { BriefingItem } from '@/data/models/briefing-item';

import { ArticleFeedItem } from '../articles/article-feed-item';
import { toArticleRowView } from '../articles/article-row-view';
import { useTagCatalogIndex } from '../catalog/use-tag-catalog';

/** 프로필의 기사 목록 (저장·좋아요·최근 본 소식 공통): 소식 목록과 같은 중간 카드 */
export function ProfileArticleCards({ items, isReadDimmed = true }: { items: BriefingItem[]; isReadDimmed?: boolean }) {
  const catalogIndex = useTagCatalogIndex();
  const now = new Date();
  return (
    <>
      {items.map((item) => (
        <ArticleFeedItem key={item.id} rowView={toArticleRowView(item, now, catalogIndex)} presentation="card" isReadDimmed={isReadDimmed} />
      ))}
    </>
  );
}
