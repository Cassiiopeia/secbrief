import { router } from 'expo-router';
import { type LayoutChangeEvent, StyleSheet, View } from 'react-native';

import {
  SbBriefCard,
  SbBriefParagraph,
  SbEntrance,
  SbFactTable,
  SbFilledButton,
  SbInlineNotice,
  SbNumberedList,
  SbSectionHeader,
  SbSourceCheckNote,
  sbSpacing,
} from '@/design';

import { useIsAccountFeatureAvailable } from '../account/use-sign-in-options';
import { CveResponseCard } from '../cve-response/cve-response-card';
import { ArticleFollowHeader } from '../article-reactions/article-follow-header';
import { useArticleReactions } from '../article-reactions/use-article-reactions';
import { CveSubscribeHeader } from '../cve-subscription/cve-subscribe-header';
import { ArticleFeedItem } from '../articles/article-feed-item';
import { openOriginalArticle } from '../articles/open-original-article';
import type { ArticleRowView } from '../articles/article-row-view';
import { toBrowseHref } from '../browse/browse-target';
import { goHome } from '../navigation/go-back-or-home';
import { ResponseGuideSections } from '../response-guide/response-guide-sections';
import { StoryArticleSection } from '../story/story-article-section';
import { ArticleBriefingCard } from './article-briefing-card';
import { ORIGINAL_ARTICLE_LINK_LABEL } from './article-briefing-view';
import type { ArticleDetailView, MoreArticlesLink } from './article-detail-view';
import { SOURCE_CHANGE_CARD_TITLE } from './article-source-change-view';

// 등장 순번: AI 구역(브리핑 카드 1개 또는 요약·핵심·대응 카드 3개) > 확인된 정보 > 원문 변경 > 같은 사건 보도 > 대응 모아보기(또는 함께 볼 소식·다른 소식 버튼)
const BRIEFING_CARD_COUNT = 1;
const SUMMARY_ORDER = 0;
const KEY_POINT_ORDER = 1;
const ACTION_GUIDE_ORDER = 2;
const SUMMARY_CARD_COUNT = 3;
// 요약 없이 핵심만 있을 때 요약 카드에 쓰는 글 (요약·핵심 모두 없으면 요약 카드를 숨기고 확인된 정보·원문 보기로, #96)
const KEY_POINTS_ONLY_TEXT = '아래 핵심을 확인해 주세요.';

/**
 * 기사 상세의 브리프 구역 (조회가 끝난 뒤): 철회 안내 > 다시 쓰는 중 안내 > AI 브리핑 카드 > 확인된 정보 > 내 대응 기록 (#243) > 원문 변경 (#153) > 같은 사건 보도(#163) > 대응 모아보기
 * 알림 권한 안내 줄은 따라가기 구역과 CVE 변경 알림 구역 중 한 곳만 (#426)
 * 대응 모아보기가 비면 함께 보면 좋은 소식, 그것도 없으면 다른 소식 보러 가기
 * 브리핑이 없는 기사는 이전 방식 카드 3개(요약·핵심·대응)로, AI 글이 하나도 없으면 요약 카드 없이
 */
export function ArticleDetailBrief({
  detail,
  onResponseGuideLayout,
}: {
  detail: ArticleDetailView;
  /** 대응 모아보기 위치 (브리프 구역 안 기준, 알림 상세에서 들어왔을 때 내려가기용) */
  onResponseGuideLayout?: (event: LayoutChangeEvent) => void;
}) {
  const { briefing } = detail;
  const isAccountFeatureAvailable = useIsAccountFeatureAvailable();
  // 따라가기 구역이 권한 안내 줄을 보이면 CVE 구역은 생략 (한 화면에 한 줄, #426)
  const { isFollowing } = useArticleReactions(detail.article.id, detail.viewer);
  const factOrder = briefing === undefined ? SUMMARY_CARD_COUNT : BRIEFING_CARD_COUNT;
  return (
    <View>
      {detail.withdrawnNotice !== undefined && <SbInlineNotice message={detail.withdrawnNotice} />}
      {detail.briefRefreshNotice !== undefined && <SbInlineNotice message={detail.briefRefreshNotice} />}
      {briefing === undefined ? (
        <SummaryCards detail={detail} />
      ) : (
        <SbEntrance order={SUMMARY_ORDER}>
          <ArticleBriefingCard briefing={briefing} onOpenOriginal={() => void openOriginalArticle(detail.article.originalUrl)} />
        </SbEntrance>
      )}
      {detail.facts.length > 0 && (
        <SbEntrance order={factOrder}>
          <SbBriefCard title="확인된 정보" iconName="fact-check">
            <SbFactTable facts={detail.facts} expandLabel="더 보기" collapseLabel="접기" />
          </SbBriefCard>
        </SbEntrance>
      )}
      {/* 계정 기능이 열려 있고 대표 CVE 가 있을 때만: 상태는 CVE 번호 기준이라 다른 기사에서도 이어짐 (#243) */}
      {detail.cveId !== undefined && isAccountFeatureAvailable && (
        <SbEntrance order={factOrder + 1}>
          <CveResponseCard articleId={detail.article.id} cveId={detail.cveId} />
        </SbEntrance>
      )}
      {detail.sourceChangeFacts.length > 0 && (
        <SbEntrance order={factOrder + 1}>
          <SbBriefCard title={SOURCE_CHANGE_CARD_TITLE} iconName="update">
            <SbFactTable facts={detail.sourceChangeFacts} expandLabel="더 보기" collapseLabel="접기" />
          </SbBriefCard>
        </SbEntrance>
      )}
      {detail.storyArticles.length > 0 && (
        <SbEntrance order={factOrder + 2}>
          <StoryArticleSection articleId={detail.article.id} viewer={detail.viewer} storyArticles={detail.storyArticles} />
        </SbEntrance>
      )}
      {/* 묶음이 없어도 CVE 가 있으면 사안으로 따라갈 수 있음 (#240) */}
      {detail.storyArticles.length === 0 && detail.cveId !== undefined && isAccountFeatureAvailable && (
        <SbEntrance order={factOrder + 2}>
          <ArticleFollowHeader articleId={detail.article.id} viewer={detail.viewer} title={`${detail.cveId} 소식`} />
        </SbEntrance>
      )}
      {/* CVE 기사는 변경 알림을 켤 수 있음 (#327, 계정 기능이 닫혀 있으면 머리가 알아서 숨음) */}
      {detail.cveId !== undefined && (
        <SbEntrance order={factOrder + 2}>
          <CveSubscribeHeader cveId={detail.cveId} hasPermissionNotice={!isFollowing} />
        </SbEntrance>
      )}
      {/* 브리프 구역 바로 아래 자식이라 위치가 브리프 구역 기준 */}
      <View onLayout={detail.responseGuideSections.length > 0 ? onResponseGuideLayout : undefined}>
        <SbEntrance order={factOrder + 3}>{renderRelatedContent()}</SbEntrance>
      </View>
    </View>
  );

  /** 대응 모아보기 > 함께 볼 소식 > 다른 소식 버튼 중 하나 */
  function renderRelatedContent() {
    if (detail.responseGuideSections.length > 0) {
      return <ResponseGuideSections sectionViews={detail.responseGuideSections} />;
    }
    if (detail.moreArticlesLink !== undefined) return <MoreArticlesButton moreArticlesLink={detail.moreArticlesLink} />;
    return <RelatedArticleSection relatedArticles={detail.relatedArticles} />;
  }
}

/**
 * 이전 방식 AI 카드 3개 (브리핑이 없는 기사): 요약 > 핵심 > 이렇게 대응해요 > AI 안내 한 줄 + 원문 보기 (#257)
 * 요약·핵심이 모두 없으면 요약 카드 없음 (대기 중이면 준비 중 안내), 대응은 원문에 있을 때만. AI 가 쓴 경우만 맨 아래 AI 안내
 */
function SummaryCards({ detail }: { detail: ArticleDetailView }) {
  return (
    <View>
      {detail.summaryPendingNotice !== undefined && (
        <SbEntrance order={SUMMARY_ORDER}>
          <SbBriefCard title="요약" iconName="subject">
            <SbBriefParagraph text={detail.summaryPendingNotice.text} />
            {/* 나중에 요약하는 기사 (#252): 아래 고정 줄까지 내려가지 않고 카드 안에서 바로 원문으로 */}
            {detail.summaryPendingNotice.isOriginalLinkSuggested && (
              <View style={styles.pendingOriginalButton}>
                <SbFilledButton
                  label="원문 보기"
                  trailingIconName="open-in-new"
                  tone="quiet"
                  onPress={() => void openOriginalArticle(detail.article.originalUrl)}
                />
              </View>
            )}
          </SbBriefCard>
        </SbEntrance>
      )}
      {!detail.isSummaryMissing && (
        <SbEntrance order={SUMMARY_ORDER}>
          <SbBriefCard title="요약" iconName="subject">
            <SbBriefParagraph text={detail.summary ?? KEY_POINTS_ONLY_TEXT} />
          </SbBriefCard>
        </SbEntrance>
      )}
      {detail.keyPoints.length > 0 && (
        <SbEntrance order={KEY_POINT_ORDER}>
          <SbBriefCard title="핵심" iconName="format-list-numbered">
            <SbNumberedList items={detail.keyPoints} />
          </SbBriefCard>
        </SbEntrance>
      )}
      {detail.actionGuide !== undefined && (
        <SbEntrance order={ACTION_GUIDE_ORDER}>
          <SbBriefCard title="이렇게 대응해요" iconName="verified-user" tone="emphasis">
            <SbBriefParagraph text={detail.actionGuide} />
          </SbBriefCard>
        </SbEntrance>
      )}
      {detail.aiSourceNote !== undefined && !detail.isSummaryMissing && (
        <View style={styles.sourceCheckNote}>
          <SbSourceCheckNote
            message={detail.aiSourceNote}
            action={{ label: ORIGINAL_ARTICLE_LINK_LABEL, onPress: () => void openOriginalArticle(detail.article.originalUrl) }}
          />
        </View>
      )}
    </View>
  );
}

/** 함께 보면 좋은 소식: 모두 조밀한 행 (같은 사건 보도와 같은 모양, 중요도는 머리 줄 상태 배지로만, #247) */
function RelatedArticleSection({ relatedArticles }: { relatedArticles: ArticleRowView[] }) {
  return (
    <View>
      <SbSectionHeader title="함께 보면 좋은 소식" />
      <View role="list">
        {relatedArticles.map((relatedArticle) => (
          <ArticleFeedItem key={relatedArticle.id} rowView={relatedArticle} presentation="compact" />
        ))}
      </View>
    </View>
  );
}

/** 함께 볼 소식이 없을 때의 이동 버튼: 같은 주제 모아 보기, 주제가 일반이면 홈 */
function MoreArticlesButton({ moreArticlesLink }: { moreArticlesLink: MoreArticlesLink }) {
  const { browseKey } = moreArticlesLink;
  return (
    <View style={styles.moreArticles}>
      <SbFilledButton
        label={moreArticlesLink.label}
        trailingIconName="chevron-right"
        tone="quiet"
        onPress={browseKey === undefined ? goHome : () => router.push(toBrowseHref(browseKey))}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  // 카드 3개 아래 안내 줄 (카드와 같은 좌우 여백)
  sourceCheckNote: { paddingHorizontal: sbSpacing.tileHorizontal, paddingBottom: sbSpacing.tileGap },
  moreArticles: { paddingHorizontal: sbSpacing.tileHorizontal, paddingTop: sbSpacing.small },
  pendingOriginalButton: { paddingTop: sbSpacing.compact },
});
