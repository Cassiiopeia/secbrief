import { useLocalSearchParams } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import { type LayoutChangeEvent, Platform, ScrollView, type ScrollViewInstance, Share, StyleSheet, View } from 'react-native';

import { RESOURCE_NOT_FOUND_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import {
  SbArticleImage,
  SbBadgeRow,
  SbBottomActionBar,
  SbCvssGauge,
  SbEmptyState,
  SbErrorState,
  SbFilledButton,
  SbHashtagChips,
  SbIconButton,
  SbLoadingSkeleton,
  SbScreen,
  SbScreenHeader,
  SbText,
  SbOriginalTitleLine,
  sbRadius,
  sbSize,
  sbSpacing,
  useSbArticleImageState,
  useSbFontScale,
  useSbTheme,
} from '@/design';

import { toOriginalTitleAccessibilityLabel } from '../articles/article-labels';
import { type ArticleRowView, toBadgesWithoutImplied } from '../articles/article-row-view';
import { useIsAccountFeatureAvailable } from '../account/use-sign-in-options';
import { ArticleLikeButton, ArticleSaveButton } from '../article-reactions/article-reaction-buttons';
import { copyOriginalArticleLink } from '../articles/copy-original-article-link';
import { openOriginalArticle } from '../articles/open-original-article';
import { useMarkArticleRead } from '../articles/use-read-articles';
import { toHashtagAccessibilityLabel } from '../keywords/keyword-view-state';
import { openKeywordArticles } from '../keywords/open-keyword-articles';
import { ARTICLE_DETAIL_FOCUSES, type ArticleDetailFocus } from '../navigation/app-routes';
import { goBackOrHome } from '../navigation/go-back-or-home';
import { NotFoundState } from '../navigation/not-found-state';
import { ArticleDetailBrief } from './article-detail-brief';
import { ORIGINAL_ARTICLE_LINK_LABEL } from './article-briefing-view';
import { toArticleShareContent, toOriginalButtonAccessibilityLabel, toOriginalButtonLabel } from './article-detail-view';
import { useArticleDetail } from './use-article-detail';

const BACK_ACCESSIBILITY_LABEL = '뒤로';
// 내려간 구역 머리가 화면 맨 위에 딱 붙지 않게 남기는 여백
const FOCUS_SCROLL_TOP_INSET = sbSpacing.medium;

/**
 * 기사 상세 화면 (탭 밖, 앱 안 브리프): (실제 대표 이미지) > 배지·CVSS > 제목 > 출처·게시일 > 브리프(AI 브리핑·확인된 정보·대응 모아보기)
 * 아래 고정 줄: 원문 보기 > 원문 링크 복사 > 공유(시큐브리프 공유 링크). 조회가 실패해도 넘겨받은 기본 정보와 원문 보기는 남음
 * ?focus=responseGuide 로 열면 대응 모아보기가 그려진 뒤 한 번 그 위치로 내려감 (알림 상세에서 들어옴)
 */
export function ArticleDetailScreen() {
  const { articleId, focus } = useLocalSearchParams<{ articleId: string; focus?: string }>();
  const { detailQuery, article } = useArticleDetail(articleId ?? '');
  const markArticleRead = useMarkArticleRead();
  const { scrollViewRef, onBriefLayout, onTargetLayout } = useFocusScroll(toArticleDetailFocus(focus));
  // 큰 글자면 원문 버튼 문구를 더 일찍 줄임 (#119)
  const originalButtonFontScale = useSbFontScale('button');
  // 계정 기능이 열려 있으면 아래 줄은 원문 보기·좋아요·저장·공유, 원문 링크 복사는 머리의 출처 줄로 (#240)
  const isAccountFeatureAvailable = useIsAccountFeatureAvailable();

  // 화면을 연 것으로 읽음 처리 (기기에만 저장)
  useEffect(() => {
    if (articleId) markArticleRead(articleId);
  }, [articleId, markArticleRead]);

  return (
    <SbScreen>
      <SbScreenHeader title={article?.kindLabel} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <ScrollView ref={scrollViewRef} contentContainerStyle={styles.content}>
        {article !== undefined && <ArticleDetailHeading article={article} hasLinkCopyButton={isAccountFeatureAvailable} />}
        <View onLayout={onBriefLayout}>{renderBrief()}</View>
      </ScrollView>
      {article !== undefined && (
        <SbBottomActionBar
          primaryAction={
            <SbFilledButton
              label={isAccountFeatureAvailable ? ORIGINAL_ARTICLE_LINK_LABEL : toOriginalButtonLabel(article, originalButtonFontScale)}
              accessibilityLabel={toOriginalButtonAccessibilityLabel(article)}
              trailingIconName="open-in-new"
              onPress={() => openOriginalArticle(article.originalUrl)}
            />
          }
          secondaryAction={
            <>
              {isAccountFeatureAvailable ? (
                <>
                  <ArticleLikeButton articleId={article.id} likeCount={detailQuery.data?.likeCount} viewer={detailQuery.data?.viewer} />
                  <ArticleSaveButton articleId={article.id} />
                </>
              ) : (
                <LinkCopyButton originalUrl={article.originalUrl} />
              )}
              <SbIconButton
                iconName="ios-share"
                accessibilityLabel="공유하기"
                onPress={() =>
                  void Share.share(toArticleShareContent(article, Platform.OS, detailQuery.data?.briefing?.oneLine)).catch(() => undefined)
                }
              />
            </>
          }
        />
      )}
    </SbScreen>
  );

  /** 브리프 구역: 로딩 뼈대(넘겨받은 머리가 없으면 머리 자리까지) / 찾지 못함(돌아가기·홈으로) / 오류(에러 코드, 원문 보기는 아래 줄에 계속) / 브리프 */
  function renderBrief() {
    if (detailQuery.isPending) return <SbLoadingSkeleton variant={article === undefined ? 'articleDetail' : 'briefCards'} />;
    if (detailQuery.isError) {
      const failure = toAppFailure(detailQuery.error);
      if (failure.errorCode === RESOURCE_NOT_FOUND_ERROR_CODE) {
        return <NotFoundState title="소식을 찾지 못했어요" description="지워졌거나 주소가 바뀌었을 수 있어요." errorCode={failure.errorCode} />;
      }
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => detailQuery.refetch()} />;
    }
    if (article === undefined) return <SbEmptyState title="소식을 찾지 못했어요" description="이전 화면에서 다시 골라 주세요." />;
    return <ArticleDetailBrief detail={detailQuery.data} onResponseGuideLayout={onTargetLayout} />;
  }
}

/** ?focus= 값 > 내려갈 구역 (모르는 값은 없음) */
function toArticleDetailFocus(focus: string | undefined): ArticleDetailFocus | undefined {
  return ARTICLE_DETAIL_FOCUSES.find((knownFocus) => knownFocus === focus);
}

/**
 * 구역으로 한 번 내려가기: 브리프 구역 위치 + 구역 안 위치 > 스크롤 (둘 다 잰 뒤 1회, 다시 그려져도 반복하지 않음)
 * focus 가 없으면 아무것도 하지 않음
 */
function useFocusScroll(focus: ArticleDetailFocus | undefined) {
  const scrollViewRef = useRef<ScrollViewInstance>(null);
  const hasScrolledRef = useRef(false);
  const [briefOffset, setBriefOffset] = useState<number>();
  const [targetOffset, setTargetOffset] = useState<number>();

  useEffect(() => {
    if (focus === undefined || hasScrolledRef.current || briefOffset === undefined || targetOffset === undefined) return;
    hasScrolledRef.current = true;
    scrollViewRef.current?.scrollTo({ y: Math.max(briefOffset + targetOffset - FOCUS_SCROLL_TOP_INSET, 0), animated: true });
  }, [focus, briefOffset, targetOffset]);

  return {
    scrollViewRef,
    onBriefLayout: (event: LayoutChangeEvent) => setBriefOffset(event.nativeEvent.layout.y),
    onTargetLayout: (event: LayoutChangeEvent) => setTargetOffset(event.nativeEvent.layout.y),
  };
}

/**
 * 상세 머리: (대표 이미지 + CVSS 게이지) > 배지(종류는 화면 제목에 있어 생략) > 제목 > (원문 제목) > 출처·게시일 > 해시태그
 * 이미지가 없거나 못 불러오면 그림 자리 없이 배지부터 (CVSS 게이지는 배지 위)
 */
function ArticleDetailHeading({ article, hasLinkCopyButton }: { article: ArticleRowView; hasLinkCopyButton: boolean }) {
  const { colors } = useSbTheme();
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(article.imageUrl);
  return (
    <View>
      {shownImageUrl !== undefined && (
        <View style={styles.cover}>
          <SbArticleImage imageUrl={shownImageUrl} onImageFailed={onImageFailed} />
          {article.cvss !== undefined && (
            <View style={styles.gauge}>
              <SbCvssGauge value={article.cvss} isBoxed />
            </View>
          )}
        </View>
      )}
      <View style={styles.heading}>
        {shownImageUrl === undefined && article.cvss !== undefined && <SbCvssGauge value={article.cvss} />}
        <SbBadgeRow badges={toBadgesWithoutImplied(article.badges, article.kindLabel)} />
        <View accessibilityRole="header">
          <SbText variant="detailTitle" color={colors.label}>
            {article.title}
          </SbText>
        </View>
        {article.originalTitle !== undefined && (
          <SbOriginalTitleLine originalTitle={article.originalTitle} accessibilityLabel={toOriginalTitleAccessibilityLabel(article.originalTitle)} />
        )}
        <View style={styles.metaRow}>
          <View style={styles.metaText}>
            <SbText variant="timeLabel" color={colors.tertiaryLabel}>
              {article.metaLabel}
            </SbText>
          </View>
          {hasLinkCopyButton && <LinkCopyButton originalUrl={article.originalUrl} />}
        </View>
        <SbHashtagChips hashtags={article.hashtags} toAccessibilityLabel={toHashtagAccessibilityLabel} onHashtagPress={openKeywordArticles} />
      </View>
    </View>
  );
}

function LinkCopyButton({ originalUrl }: { originalUrl: string }) {
  return <SbIconButton iconName="link" accessibilityLabel="원문 링크 복사" onPress={() => void copyOriginalArticleLink(originalUrl)} />;
}

const styles = StyleSheet.create({
  // 링크 복사 버튼(터치 영역 44)이 줄 간격을 벌리지 않게 위아래 상쇄
  metaRow: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
  metaText: { flex: 1 },
  // 오류 안내가 남은 높이 가운데에 오도록
  content: { flexGrow: 1, paddingBottom: sbSpacing.large },
  cover: {
    height: sbSize.wideCoverHeight,
    marginHorizontal: sbSpacing.tileHorizontal,
    borderRadius: sbRadius.tile,
    overflow: 'hidden',
  },
  gauge: { position: 'absolute', left: sbSpacing.compact, bottom: sbSpacing.compact },
  heading: { gap: sbSpacing.small, paddingHorizontal: sbSpacing.pageHorizontal, paddingVertical: sbSpacing.medium },
});
