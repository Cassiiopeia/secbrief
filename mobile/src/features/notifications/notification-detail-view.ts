import { toApiAbsoluteUrl } from '@/core/config/api-config';
import { toAbsoluteDate, toDateTimeLabel } from '@/core/format/briefing-date-formatter';
import type { AlertCategory } from '@/data/models/alert-category';
import type { AppNotificationArticleGuide, AppNotificationDetail } from '@/data/models/app-notification';
import type { BriefingItem } from '@/data/models/briefing-item';
import type { SbBadgeContent } from '@/design';

import { type ArticleRowView, toArticleRowView } from '../articles/article-row-view';
import { RESPONSE_GUIDE_SECTION_TEXTS } from '../response-guide/response-guide-texts';
import { type ResponseGuideRowView, toResponseGuideRowView } from '../response-guide/response-guide-view';
import { ALERT_CATEGORY_TEXTS, type NotificationKindIcon } from './alert-category-texts';
import { toNotificationHeadlineView } from './notification-headline-view';
import { type NoticeCallToActionTarget, toNoticeCallToActionTarget } from '../notice-modal/notice-call-to-action-target';
import { NOTICE_MODAL_TEXTS } from '../notice-modal/notice-modal-texts';

/**
 * 긴급 알림 상세 구역 (화면은 kind 로 그릴 것을 고름)
 * categoryArticles: 알림 종류 하나 + 왜 알렸는지 + 그 기사들(기사마다 대응 안내). 새 구역은 kind 를 더해 붙임
 */
export type AlertDetailBlock = {
  kind: 'categoryArticles';
  key: string;
  alertCategory: AlertCategory;
  /** 예: 악용 중인 취약점 2건 */
  title: string;
  /** 왜 알렸는지 (예: 실제 공격에 쓰인 것이 확인된 취약점이에요 (CISA KEV 등재)) */
  reason: string;
  entries: AlertArticleEntryView[];
};

/**
 * 알린 기사 1건: 기사 행 > 대응 안내 (이렇게 대응해요 > 공식 대응 첫 건 > 대응 모아보기 N건 버튼)
 * 셋 다 없으면 대응 안내 카드 없이 기사 행만 (#123)
 */
export interface AlertArticleEntryView {
  key: string;
  rowView: ArticleRowView;
  /** 원문에 적힌 대응 (AI 브리핑, 없으면 빈 배열) */
  actions: string[];
  leadOfficialRow?: ResponseGuideRowView;
  /** 대응 모아보기 버튼 문구 (모은 자료가 없으면 없음, 예: 대응 모아보기 6건 보기) */
  responseGuideButtonLabel?: string;
  /** 대응 모아보기 버튼 읽기 도우미 문구 (구역별 건수) */
  responseGuideButtonAccessibilityLabel?: string;
  /** 대응 안내 카드 표시 여부 (대응 · 공식 대응 첫 건 · 모아보기 건수 중 하나라도 있을 때) */
  hasResponseGuideCard: boolean;
}

/** 긴급 알림 상세 표시 내용: 머리(종류 아이콘·제목·지표 배지·시각·한 줄 결론, 알림함 행과 같은 값 #124) + 구역들 */
export interface AlertDetailView {
  icon: NotificationKindIcon;
  /** 지표 배지: 종류, 악용 중, 최고 CVSS */
  badges: SbBadgeContent[];
  /** 대표 제품·회사 (+ 외 N건), 없으면 서버 제목 */
  title: string;
  /** 한 줄 결론 > 대표 기사 제목 (없으면 빈 글자) */
  headlineDetail: string;
  /** 예: 2026.11.27 00:51 · 3시간 전 */
  timeLabel: string;
  /** 머리 아래 한 줄 (여러 건을 묶은 알림만) */
  summaryLine?: string;
  blocks: AlertDetailBlock[];
}

/** 공지사항 상세 표시 내용 */
export interface NoticeDetailView {
  title: string;
  /** 예: 2026.11.27 (수정한 공지는 · 2026.11.28 수정) */
  dateLabel: string;
  isPinned: boolean;
  body: string;
  /** 공지 이미지 (#130): 절대 주소, 가로/세로, 화면 읽기 설명 */
  image?: { url: string; aspectRatio: number; accessibilityLabel: string };
  /** 공지 버튼 (#130): 글자 + 열 곳 (이전 서버는 linkUrl > "자세히 보기"), 모르는 경로면 없음 */
  callToAction?: { label: string; target: NoticeCallToActionTarget };
}

// 수정 표시를 붙이는 최소 차이 (작성 직후 고친 것은 수정으로 보지 않음: 10분)
const EDITED_MINIMUM_MILLISECONDS = 10 * 60 * 1000;

/** 상세 > 긴급 알림 표시 내용: 머리(알림함 행과 같은 값) > 종류별 구역(왜 알렸는지) > 기사마다 대응 안내 (기사가 없는 종류는 구역을 만들지 않음) */
export function toAlertDetailView(detail: AppNotificationDetail, now: Date): AlertDetailView {
  const guideByArticleId = new Map(detail.articleGuides.map((guide) => [guide.articleId, guide]));
  const blocks: AlertDetailBlock[] = detail.articleSections.map((section) => ({
    kind: 'categoryArticles',
    key: `category-${section.alertCategory}`,
    alertCategory: section.alertCategory,
    title: `${ALERT_CATEGORY_TEXTS[section.alertCategory].title} ${section.articles.length}건`,
    reason: ALERT_CATEGORY_TEXTS[section.alertCategory].reason,
    entries: section.articles.map((article) => toAlertArticleEntryView(article, guideByArticleId.get(article.id), now)),
  }));
  const articleCount = blocks.reduce((count, block) => count + block.entries.length, 0);
  const headline = toNotificationHeadlineView(detail);
  return {
    icon: headline.icon,
    badges: headline.indicatorBadges,
    title: headline.title,
    headlineDetail: headline.detail,
    timeLabel: toDateTimeLabel(detail.createdAt, now),
    summaryLine: articleCount > 1 ? `긴급 소식 ${articleCount}건을 종류별로 모았어요.` : undefined,
    blocks,
  };
}

/**
 * 알린 기사 1건 > 표시 내용 (대응 안내 요약이 없는 기사: 이전 서버이거나 21번째 이후 기사는 기사 행만)
 * 버튼 건수는 세 구역 합 (공식 대응 · 확인된 취약점 정보 · 관련 기사)
 */
export function toAlertArticleEntryView(article: BriefingItem, guide: AppNotificationArticleGuide | undefined, now: Date): AlertArticleEntryView {
  const actions = guide?.actions ?? [];
  const responseGuideCount = guide === undefined ? 0 : guide.officialCount + guide.factCount + guide.newsCount;
  const leadOfficialRow = guide?.leadOfficialItem && toResponseGuideRowView(guide.leadOfficialItem, now);
  const hasGuide = responseGuideCount > 0;
  return {
    key: `alert-article-${article.id}`,
    rowView: toArticleRowView(article, now),
    actions,
    leadOfficialRow,
    responseGuideButtonLabel: hasGuide ? `대응 모아보기 ${responseGuideCount}건 보기` : undefined,
    responseGuideButtonAccessibilityLabel:
      hasGuide && guide !== undefined
        ? [
            `대응 모아보기 ${responseGuideCount}건 보기`,
            `${RESPONSE_GUIDE_SECTION_TEXTS.OFFICIAL.title} ${guide.officialCount}건`,
            `${RESPONSE_GUIDE_SECTION_TEXTS.FACT.title} ${guide.factCount}건`,
            `${RESPONSE_GUIDE_SECTION_TEXTS.NEWS.title} ${guide.newsCount}건`,
          ].join(', ')
        : undefined,
    hasResponseGuideCard: actions.length > 0 || leadOfficialRow !== undefined || hasGuide,
  };
}

/** 상세 > 공지사항 표시 내용 (이미지·버튼 포함, #130) */
export function toNoticeDetailView(detail: AppNotificationDetail): NoticeDetailView {
  const isEdited = detail.updatedAt.getTime() - detail.createdAt.getTime() >= EDITED_MINIMUM_MILLISECONDS;
  return {
    title: detail.title,
    dateLabel: isEdited ? `${toAbsoluteDate(detail.createdAt)} · ${toAbsoluteDate(detail.updatedAt)} 수정` : toAbsoluteDate(detail.createdAt),
    isPinned: detail.isPinned,
    body: detail.body,
    image:
      detail.image === undefined
        ? undefined
        : {
            url: toApiAbsoluteUrl(detail.image.path),
            aspectRatio: detail.image.width / detail.image.height,
            accessibilityLabel: detail.image.altText ?? NOTICE_MODAL_TEXTS.imageFallbackAccessibilityLabel,
          },
    callToAction: toNoticeDetailCallToAction(detail),
  };
}

// 버튼: 서버 버튼(알려진 경로·주소만) > 이전 서버의 링크
function toNoticeDetailCallToAction(detail: AppNotificationDetail): NoticeDetailView['callToAction'] {
  const target = toNoticeCallToActionTarget(detail.callToAction);
  if (detail.callToAction !== undefined) return target === undefined ? undefined : { label: detail.callToAction.label, target };
  return detail.linkUrl === undefined
    ? undefined
    : { label: NOTICE_MODAL_TEXTS.legacyLinkLabel, target: { kind: 'webUrl', url: detail.linkUrl } };
}
