import { useState } from 'react';

import { SbBottomSheet, SbFilterBar, SbFilterChips, type SbFilterChipOption } from '@/design';

import { toTopicLabel } from '../articles/article-labels';
import { NEWS_CHIP_TOPICS, type NewsCategory, type NewsSelection, type NewsTopicFilter, hasTopicChips } from './news-feed-filter';

const CATEGORY_OPTIONS: SbFilterChipOption<NewsCategory>[] = [
  { value: 'important', label: '주요만' },
  { value: 'all', label: '전체' },
  { value: 'domestic', label: '국내' },
  { value: 'overseas', label: '해외' },
  { value: 'event', label: '행사' },
];
const TOPIC_OPTIONS: SbFilterChipOption<NewsTopicFilter>[] = [
  { value: 'all', label: '모든 주제' },
  ...NEWS_CHIP_TOPICS.map((topic) => ({ value: topic, label: toTopicLabel(topic) })),
];

interface NewsFilterBarProps {
  selection: NewsSelection;
  onCategorySelected: (category: NewsCategory) => void;
  onTopicSelected: (topicFilter: NewsTopicFilter) => void;
}

/**
 * 소식 탭 거르기 막대 한 줄 (#138): (주제 거르기 버튼 > 시트) | 카테고리 칩 | (고른 주제 칩, 누르면 지움)
 * 주제를 고를 수 없는 카테고리(행사)는 버튼 없이 카테고리만
 */
export function NewsFilterBar({ selection, onCategorySelected, onTopicSelected }: NewsFilterBarProps) {
  const [isSheetVisible, setIsSheetVisible] = useState(false);
  const canPickTopic = hasTopicChips(selection.category);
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
        <SbFilterChips options={TOPIC_OPTIONS} selectedValue={selection.topicFilter} onSelected={onTopicSelected} tone="quiet" layout="wrap" />
      </SbBottomSheet>
    </>
  );
}
