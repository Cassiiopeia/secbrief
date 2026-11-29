/**
 * 알림 상세 머리 (#124): 알림함 행과 같은 종류 아이콘·제목·지표·한 줄 결론
 */
import type { AppNotificationDetail } from '@/data/models/app-notification';
import { toAlertDetailView } from '@/features/notifications/notification-detail-view';
import { toNotificationInboxRowView } from '@/features/notifications/notification-inbox-view';

const NOW = new Date(2026, 10, 29, 15, 30);
const CREATED_AT = new Date(2026, 10, 29, 15, 4);

const DETAIL: AppNotificationDetail = {
  id: 77,
  kind: 'ALERT',
  alertCategory: 'CRITICAL_CVE',
  alertCategories: ['CRITICAL_CVE'],
  title: '긴급 보안 소식 2건이 들어왔어요',
  body: 'D-Link DIR-629 취약점 외 1건',
  leadArticleId: 1721,
  leadArticleTitle: 'D-Link DIR-629 취약점',
  articleCount: 2,
  isPinned: false,
  createdAt: CREATED_AT,
  updatedAt: CREATED_AT,
  highlight: { leadSubjectName: 'D-Link DIR-629', maximumCvssScore: 9.8, hasExploitedArticle: false },
  articleSections: [],
  articleGuides: [],
};

test('상세 머리는 알림함 행과 같은 아이콘·제목·지표, 한 줄 결론이 없으면 대표 기사 제목', () => {
  const detailView = toAlertDetailView(DETAIL, NOW);
  const rowView = toNotificationInboxRowView(DETAIL, { seenUpToId: 100, openedNotificationIds: new Set<number>() }, NOW);

  expect(detailView).toMatchObject({
    icon: rowView.icon,
    title: 'D-Link DIR-629 외 1건',
    badges: rowView.badges,
    headlineDetail: 'D-Link DIR-629 취약점',
  });
  expect(detailView.badges.map((badge) => badge.label)).toEqual(['고위험', 'CVSS 9.8']);
});

test('이전 서버(목록용 요약 없음)는 서버 제목과 대표 기사 제목 + 외 N건', () => {
  const detailView = toAlertDetailView({ ...DETAIL, highlight: undefined }, NOW);

  expect(detailView).toMatchObject({ title: '긴급 보안 소식 2건이 들어왔어요', headlineDetail: 'D-Link DIR-629 취약점 외 1건' });
});
