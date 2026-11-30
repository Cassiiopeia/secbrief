import { toAbsoluteDate, toCompactDateLabel } from '@/core/format/briefing-date-formatter';
import type { PaperCard, PaperTopic } from '@/data/models/paper';
import type { SbArticleKickerContent, SbArticleSecondaryLine } from '@/design';

import { AI_TRANSLATED_TITLE_ACCESSIBILITY_LABEL } from '../articles/article-labels';

/** 분야 code > 이름 (서버 분야 목록에서 만듦, 앱에 분야 이름을 두지 않음) */
export type PaperTopicNameByCode = ReadonlyMap<string, string>;

// 요약 대기 카드의 제목 아래 줄
export const PAPER_SUMMARY_PENDING_TEXT = '요약을 준비하고 있어요';
// 머리 줄 구분 글자
const KICKER_SEPARATOR = ' · ';

/** 논문 카드 1건 표시 내용 (탭 목록·트렌드 대표 논문·묶음 알림 공통) */
export interface PaperCardView {
  id: string;
  /** 한국어 제목, 없으면 원문 제목 */
  title: string;
  /** 제목 아래 작은 줄: 한 줄 요약 > 요약 대기 안내 > 번역 제목의 원문 제목 > 없음 */
  secondaryLine?: SbArticleSecondaryLine;
  /** 분야 · 학회(없으면 출처) · 짧은 날짜 */
  kicker: SbArticleKickerContent;
  /** 저자 (없으면 줄 없음) */
  footnote?: string;
  translatedMarkLabel?: string;
  accessibilityLabel: string;
}

/** 분야 목록 > code·이름 표 */
export function toPaperTopicNameByCode(topics: PaperTopic[] | undefined): PaperTopicNameByCode {
  return new Map((topics ?? []).map((topic) => [topic.code, topic.name]));
}

/** 카드 > 표시 내용: 제목(번역 우선) > 아래 줄 > 머리 줄 > 저자 > 읽기 도우미 */
export function toPaperCardView(card: PaperCard, topicNameByCode: PaperTopicNameByCode, now: Date): PaperCardView {
  const title = card.translatedTitle ?? card.title;
  const secondaryLine = toPaperSecondaryLine(card);
  const kickerLabel = [toPaperTopicName(card, topicNameByCode), toPaperVenueName(card), toCompactDateLabel(card.publishedAt, now)]
    .filter((part): part is string => part !== undefined && part !== '')
    .join(KICKER_SEPARATOR);
  return {
    id: card.id,
    title,
    secondaryLine,
    kicker: { label: kickerLabel },
    footnote: card.authorNames,
    translatedMarkLabel: card.translatedTitle === undefined ? undefined : AI_TRANSLATED_TITLE_ACCESSIBILITY_LABEL,
    accessibilityLabel: [title, secondaryLine?.text, kickerLabel, card.authorNames].filter((part) => part !== undefined).join(', '),
  };
}

/** 분야 이름 (분야가 없거나 숨긴 분야면 없음) */
export function toPaperTopicName(card: PaperCard, topicNameByCode: PaperTopicNameByCode): string | undefined {
  return card.topicCode === undefined ? undefined : topicNameByCode.get(card.topicCode);
}

/** 학회·학술지 이름, 없으면 출처 이름 */
export function toPaperVenueName(card: PaperCard): string {
  return card.venueName ?? card.sourceName;
}

/** 게시일 > 날짜 (수집일로 짐작한 날짜는 "무렵") */
export function toPaperDateLabel(card: PaperCard): string {
  const dateLabel = toAbsoluteDate(card.publishedAt);
  return card.isPublishedAtEstimated ? `${dateLabel} 무렵` : dateLabel;
}

function toPaperSecondaryLine(card: PaperCard): SbArticleSecondaryLine | undefined {
  if (card.oneLine !== undefined) return { text: card.oneLine, tone: 'summary' };
  if (card.isSummaryPending) return { text: PAPER_SUMMARY_PENDING_TEXT, tone: 'reference' };
  if (card.translatedTitle !== undefined) return { text: card.title, tone: 'reference' };
  return undefined;
}
