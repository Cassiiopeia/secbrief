import type { AppNotificationSummary } from '@/data/models/app-notification';
import type { SbBadgeContent } from '@/design';

import { EXPLOITED_BADGE_LABEL, toCvssSeverityTone } from '../articles/article-badges';
import { ALERT_CATEGORY_TEXTS, NOTIFICATION_KIND_ICONS, type NotificationKindIcon } from './alert-category-texts';

/**
 * 알림 1건의 "무엇이 왔는지" 머리 (알림함 행·알림 상세 머리 공용, #124)
 * 종류 아이콘 > 제목(대표 제품·회사 + 외 N건) > 설명(한 줄 결론 > 대표 기사 제목) > 지표 배지(종류, 악용 중, 최고 CVSS)
 */
export interface NotificationHeadlineView {
  icon: NotificationKindIcon;
  title: string;
  /** 없으면 빈 글자 */
  detail: string;
  /** 종류 배지 > (종류에 없으면) 악용 중 > 최고 CVSS */
  indicatorBadges: SbBadgeContent[];
}

// 최고 CVSS 배지 앞 글자 (예: CVSS 9.8)
const CVSS_BADGE_PREFIX = 'CVSS';

/**
 * 알림 1건 > 머리
 * 제목 2단계: 대표 제품·회사 이름(+ 외 N건) > 서버 제목. 설명 3단계: 한 줄 결론 > 대표 기사 제목(이름이 없으면 + 외 N건) > 푸시 본문
 */
export function toNotificationHeadlineView(summary: AppNotificationSummary): NotificationHeadlineView {
  if (summary.kind === 'NOTICE') {
    return { icon: NOTIFICATION_KIND_ICONS.NOTICE, title: summary.title, detail: summary.body, indicatorBadges: [] };
  }
  const highlight = summary.highlight;
  const leadSubjectName = highlight?.leadSubjectName;
  return {
    icon: summary.kind === 'DIGEST' || summary.alertCategory === undefined
      ? NOTIFICATION_KIND_ICONS.DIGEST
      : ALERT_CATEGORY_TEXTS[summary.alertCategory].icon,
    title: leadSubjectName === undefined ? summary.title : withOtherCount(leadSubjectName, summary.articleCount),
    detail: highlight?.leadOneLine ?? toLeadArticleDetail(summary, leadSubjectName === undefined),
    indicatorBadges: toIndicatorBadges(summary),
  };
}

// 이름 + 외 N건 (1건이면 이름만)
function withOtherCount(name: string, articleCount: number): string {
  return articleCount > 1 ? `${name} 외 ${articleCount - 1}건` : name;
}

// 대표 기사 제목 (제목에 건수가 없을 때만 + 외 N건), 제목이 없으면 푸시 본문
function toLeadArticleDetail(summary: AppNotificationSummary, shouldAppendOtherCount: boolean): string {
  if (summary.leadArticleTitle === undefined) return summary.body;
  return shouldAppendOtherCount ? withOtherCount(summary.leadArticleTitle, summary.articleCount) : summary.leadArticleTitle;
}

// 종류 배지 > 악용 중(종류에 KEV 가 없는데 악용 중 기사가 있을 때) > 최고 CVSS (점수 원문 값 그대로)
function toIndicatorBadges(summary: AppNotificationSummary): SbBadgeContent[] {
  const badges: SbBadgeContent[] = summary.alertCategories.map((category) => ({
    label: ALERT_CATEGORY_TEXTS[category].badgeLabel,
    tone: ALERT_CATEGORY_TEXTS[category].badgeTone,
  }));
  if (summary.highlight?.hasExploitedArticle === true && !summary.alertCategories.includes('KEV')) {
    badges.push({ label: EXPLOITED_BADGE_LABEL, tone: 'exploited' });
  }
  const maximumCvssScore = summary.highlight?.maximumCvssScore;
  if (maximumCvssScore !== undefined) {
    badges.push({ label: `${CVSS_BADGE_PREFIX} ${maximumCvssScore.toFixed(1)}`, tone: toCvssSeverityTone(maximumCvssScore) });
  }
  return badges;
}
