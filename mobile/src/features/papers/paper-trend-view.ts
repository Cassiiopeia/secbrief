import { toDottedMonthDay } from '@/core/format/briefing-date-formatter';
import { toLocalCalendarDate } from '@/data/mappers/unknown-value-guards';
import type { PaperCard, PaperTrend, PaperTrendTopic } from '@/data/models/paper';
import type { SbFilterChipOption, SbRatioChange } from '@/design';

import { toTrendShareRatio } from '../trend/trend-view-state';

/** 트렌드 분야 1개 표시 내용 (탭 카드·트렌드 화면 공통) */
export interface PaperTrendTopicView {
  topicCode: string;
  topicName: string;
  /** 예: 12편 */
  countLabel: string;
  /** 예: 12편 · 지난주보다 3편 늘었어요 */
  detail: string;
  change?: SbRatioChange;
  /** 가장 많은 분야 대비 막대 비율 (0~1) */
  ratio: number;
  trendSummary?: string;
  representativePapers: PaperCard[];
}

/** 트렌드 > 분야별 표시 (서버가 준 논문 많은 순 그대로, 0편 분야는 빈 막대·빈 구역이라 뺌) */
export function toPaperTrendTopicViews(trend: PaperTrend): PaperTrendTopicView[] {
  const countedTopics = trend.topics.filter((topic) => topic.paperCount > 0);
  const maximumPaperCount = Math.max(0, ...countedTopics.map((topic) => topic.paperCount));
  return countedTopics.map((topic) => ({
    topicCode: topic.topicCode,
    topicName: topic.topicName,
    countLabel: `${topic.paperCount}편`,
    detail: `${topic.paperCount}편 · ${toChangeSentence(topic.paperCount, topic.previousWeekCount, NEW_TOPIC_SENTENCE)}`,
    change: toPaperTrendChange(topic),
    ratio: toTrendShareRatio(topic.paperCount, maximumPaperCount),
    trendSummary: topic.trendSummary,
    representativePapers: topic.representativePapers,
  }));
}

/** 지난주 대비 증감 > 표시: 지난주 0편인데 나왔으면 NEW, 늘면 위 화살표 + 편 수, 줄면 아래 화살표, 같으면 줄표 */
export function toPaperTrendChange(topic: Pick<PaperTrendTopic, 'paperCount' | 'previousWeekCount' | 'changeCount'>): SbRatioChange | undefined {
  if (topic.previousWeekCount === 0) return topic.paperCount > 0 ? { direction: 'new', label: 'NEW' } : undefined;
  if (topic.changeCount > 0) return { direction: 'up', label: String(topic.changeCount) };
  if (topic.changeCount < 0) return { direction: 'down', label: String(-topic.changeCount) };
  return { direction: 'flat', label: '' };
}

/** 주 > 기간 글자 (예: 11.23 ~ 11.29, 날짜가 없으면 없음) */
export function toPaperWeekRangeLabel(trend: PaperTrend): string | undefined {
  if (trend.weekStartDate === undefined || trend.weekEndDate === undefined) return undefined;
  return `${toDottedMonthDay(trend.weekStartDate)} ~ ${toDottedMonthDay(trend.weekEndDate)}`;
}

/** 주 전체 > 한 줄 (예: 지난주보다 5편 늘었어요) */
export function toPaperTrendTotalDetail(trend: PaperTrend): string {
  return toChangeSentence(trend.totalPaperCount, trend.previousWeekTotalCount, NO_PREVIOUS_WEEK_SENTENCE);
}

/** 트렌드가 하나도 없는지 (아직 한 주도 정리하지 않음) */
export function isPaperTrendEmpty(trend: PaperTrend): boolean {
  return trend.weekStartDate === undefined || trend.topics.length === 0;
}

/** 주는 있는데 분야가 정해진 논문이 아직 0편인지 (수집·요약 중, #209) */
export function isPaperTrendWeekCollecting(trend: PaperTrend): boolean {
  return !isPaperTrendEmpty(trend) && trend.totalPaperCount === 0;
}

/** 모으는 중인 주 > 한 줄 (예: 11.23 ~ 11.29 논문을 모으고 있어요) */
export function toPaperTrendCollectingMessage(trend: PaperTrend): string {
  const weekRangeLabel = toPaperWeekRangeLabel(trend);
  return weekRangeLabel === undefined ? '이번 주 논문을 모으고 있어요' : `${weekRangeLabel} 논문을 모으고 있어요`;
}

/** 고를 수 있는 주 > 칩 (예: 11.23 주, 최신순) */
export function toPaperWeekChipOptions(availableWeekStartDates: string[]): SbFilterChipOption<string>[] {
  return availableWeekStartDates.flatMap((weekStartDate) => {
    const weekStart = toLocalCalendarDate(weekStartDate);
    return weekStart === undefined ? [] : [{ value: weekStartDate, label: `${toDottedMonthDay(weekStart)} 주` }];
  });
}

// 지난주 0편일 때 문구: 분야는 새 흐름, 주 전체는 지난주 기록 없음
const NEW_TOPIC_SENTENCE = '지난주에는 없던 흐름이에요';
const NO_PREVIOUS_WEEK_SENTENCE = '지난주에는 모은 논문이 없어요';

function toChangeSentence(currentCount: number, previousCount: number, noPreviousSentence: string): string {
  if (previousCount === 0) return noPreviousSentence;
  const changeCount = currentCount - previousCount;
  if (changeCount > 0) return `지난주보다 ${changeCount}편 늘었어요`;
  if (changeCount < 0) return `지난주보다 ${-changeCount}편 줄었어요`;
  return '지난주와 같아요';
}
