import type { PaperDetail } from '@/data/models/paper';
import type { SbFact } from '@/design';

import { toOriginalTitleAccessibilityLabel } from '../articles/article-labels';
import { type PaperTopicNameByCode, toPaperDateLabel, toPaperTopicName, toPaperVenueName } from './paper-card-view';

// 주 버튼 (공식 출판처: 유료 결제·구독 페이지일 수 있음)
export const PAPER_LANDING_BUTTON_LABEL = '공식 출판처에서 보기';
// AI 요약 안내 (요약 칸 아래)
export const PAPER_AI_SUMMARY_NOTICE = 'AI가 초록을 요약했어요. 정확한 내용은 원문에서 확인해요';
// 요약이 없는 논문 안내 (요약 실패·초록 없음)
export const PAPER_SUMMARY_UNAVAILABLE_NOTICE = '이 논문은 요약이 없어요. 공식 출판처에서 내용을 확인해요';
// 요약 대기 안내
export const PAPER_SUMMARY_PENDING_NOTICE = '요약을 준비하고 있어요. 잠시 후 다시 열어 주세요';

/**
 * 요약 칸 3가지: summary 한 줄·핵심(DONE), pending 대기 안내, unavailable 제목·출판처 링크만(FAILED·NO_ABSTRACT, 서비스 원칙 5)
 */
export type PaperSummarySection =
  | { kind: 'summary'; oneLine?: string; keyPointFacts: SbFact[] }
  | { kind: 'pending' }
  | { kind: 'unavailable' };

/** 논문 상세 표시 내용 */
export interface PaperDetailView {
  title: string;
  /** 번역 제목일 때 원문 제목 */
  originalTitle?: string;
  /** 원문 제목 줄 읽기 도우미 문구 (번역 제목일 때만) */
  originalTitleAccessibilityLabel?: string;
  topicName?: string;
  /** 저자 (예: 김민수, 이서연, 박지훈 외 2명) */
  authorLabel?: string;
  /** 학회 · 날짜 (예: IEEE S&P · 2026.11.28) */
  venueDateLabel: string;
  /** 출처 이름 (예: arXiv cs.CR, 학회 이름과 같으면 없음) */
  sourceLabel?: string;
  summarySection: PaperSummarySection;
  /** 출판본 보기 행 (프리프린트의 출판본이 있을 때) */
  publishedVersion?: { url: string; title: string };
  landingUrl: string;
}

/** 상세 > 표시 내용: 제목(번역 우선)·원문 제목 > 분야 > 저자 > 학회·날짜 > 출처 > 요약 칸 > 출판본 */
export function toPaperDetailView(detail: PaperDetail, topicNameByCode: PaperTopicNameByCode): PaperDetailView {
  const isTranslated = detail.translatedTitle !== undefined;
  return {
    title: detail.translatedTitle ?? detail.title,
    originalTitle: isTranslated ? detail.title : undefined,
    originalTitleAccessibilityLabel: isTranslated ? toOriginalTitleAccessibilityLabel(detail.title) : undefined,
    topicName: toPaperTopicName(detail, topicNameByCode),
    authorLabel: detail.authorNames,
    venueDateLabel: `${toPaperVenueName(detail)} · ${toPaperDateLabel(detail)}`,
    sourceLabel: detail.sourceName === '' || detail.sourceName === toPaperVenueName(detail) ? undefined : detail.sourceName,
    summarySection: toPaperSummarySection(detail),
    publishedVersion:
      detail.publishedVersion === undefined
        ? undefined
        : { url: detail.publishedVersion.url, title: detail.publishedVersion.venueName ?? detail.publishedVersion.url },
    landingUrl: detail.landingUrl,
  };
}

/** 요약 상태 > 요약 칸 (DONE 이어도 한 줄·핵심이 모두 비면 제목·링크만) */
export function toPaperSummarySection(detail: PaperDetail): PaperSummarySection {
  if (detail.summaryStatus === 'PENDING') return { kind: 'pending' };
  if (detail.summaryStatus !== 'DONE') return { kind: 'unavailable' };
  const keyPointFacts: SbFact[] =
    detail.keyPoints === undefined
      ? []
      : [
          { label: '문제', value: detail.keyPoints.problem },
          { label: '방법', value: detail.keyPoints.approach },
          { label: '결과', value: detail.keyPoints.result },
        ];
  if (detail.oneLine === undefined && keyPointFacts.length === 0) return { kind: 'unavailable' };
  return { kind: 'summary', oneLine: detail.oneLine, keyPointFacts };
}
