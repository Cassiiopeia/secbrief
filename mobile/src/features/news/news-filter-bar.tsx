import { useMemo, useState } from 'react';

import { SbBottomSheet, SbFilterBar, SbFilterChips, type SbFilterChipOption } from '@/design';

import { toTopicLabel } from '../articles/article-labels';
import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { type NewsCategory, type NewsSelection, type NewsTopicFilter, hasTopicChips, toNewsChipTopics } from './news-feed-filter';

const CATEGORY_OPTIONS: SbFilterChipOption<NewsCategory>[] = [
  { value: 'important', label: '주요만' },
  { value: 'all', label: '전체' },
  { value: 'domestic', label: '국내' },
  { value: 'overseas', label: '해외' },
  { value: 'event', label: '행사' },
];
const ALL_TOPICS_OPTION: SbFilterChipOption<NewsTopicFilter> = { value: 'all', label: '모든 주제' };

/** 주제 칩 (서버 카탈로그 주제 중 이름을 아는 것만, #144) */
function toTopicOptions(): SbFilterChipOption<NewsTopicFilter>[] {
  return [
    ALL_TOPICS_OPTION,
    ...toNewsChipTopics().flatMap((topic) => {
      const topicLabel = toTopicLabel(topic);
      return topicLabel === undefined ? [] : [{ value: topic, label: topicLabel }];
    }),
  ];
}

interface NewsFilterBarProps {
  selection: NewsSelection;
  onCategorySelected: (category: NewsCategory) => void;
  onTopicSelected: (topicFilter: NewsTopicFilter) => void;
}

/**
 * 소식 탭 거르기 막대 한 줄 (#138): (주제 거르기 버튼 > 시트) | 카테고리 칩 | (고른 주제 칩, 누르면 지움)
 * 주제를 고를 수 없는 카테고리(행사)·카탈로그 주제가 없을 때는 버튼 없이 카테고리만
 */
export function NewsFilterBar({ selection, onCategorySelected, onTopicSelected }: NewsFilterBarProps) {
  const [isSheetVisible, setIsSheetVisible] = useState(false);
  // 카탈로그가 오면 주제 칩을 다시 그림
  const catalogIndex = useTagCatalogIndex();
  const topicOptions = useMemo(() => (catalogIndex.topics.length > 0 ? toTopicOptions() : [ALL_TOPICS_OPTION]), [catalogIndex]);
  // 주제를 고를 수 있는 카테고리 + 카탈로그 주제가 있을 때만 버튼 (서버가 주제를 아직 안 주면 빈 시트 대신 버튼 없음)
  const canPickTopic = hasTopicChips(selection.category) && topicOptions.length > 1;
  const isTopicPicked = canPickTopic && selection.topicFilter !== 'all';
  const topicLabel = selection.topicFilter === 'all' ? undefined : toTopicLabel(selection.topicFilter);
  return (
    <>
      <SbFilterBar
        filterButton={
          canPickTopic
            ? {
                label: '주제',
                activeCount: isTopicPicked ? 1 : 0,
                accessibilityLabel: topicLabel === undefined ? '주제 거르기' : `주제 거르기, ${topicLabel} 고름`,
                onPress: () => setIsSheetVisible(true),
              }
            : undefined
        }
        options={CATEGORY_OPTIONS}
        selectedValue={selection.category}
        onSelected={onCategorySelected}
        activeFilters={
          isTopicPicked && topicLabel !== undefined
            ? [{ key: 'topic', label: topicLabel, accessibilityLabel: `${topicLabel} 주제 지우기`, onRemove: () => onTopicSelected('all') }]
            : []
        }
      />
      <SbBottomSheet
        isVisible={isSheetVisible}
        title="주제 거르기"
        dismissAccessibilityLabel="주제 거르기 닫기"
        onDismiss={() => setIsSheetVisible(false)}
        secondaryAction={{ label: '처음대로', onPress: () => onTopicSelected('all') }}
        primaryAction={{ label: '다 골랐어요', onPress: () => setIsSheetVisible(false) }}>
        <SbFilterChips options={topicOptions} selectedValue={selection.topicFilter} onSelected={onTopicSelected} tone="quiet" layout="wrap" />
      </SbBottomSheet>
    </>
  );
}
