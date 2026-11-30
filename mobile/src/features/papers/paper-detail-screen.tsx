import { useLocalSearchParams } from 'expo-router';
import { ScrollView, StyleSheet, View } from 'react-native';

import { RESOURCE_NOT_FOUND_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import {
  SbBadgeRow,
  SbBottomActionBar,
  SbBriefCard,
  SbBriefParagraph,
  SbErrorState,
  SbFactTable,
  SbFilledButton,
  SbInlineNotice,
  SbListRow,
  SbLoadingSkeleton,
  SbScreen,
  SbScreenHeader,
  SbText,
  SbTranslatedMark,
  sbSpacing,
  useSbTheme,
} from '@/design';

import { AI_SUMMARY_NOTICE_LABEL } from '../article-detail/article-briefing-view';
import { goBackOrHome } from '../navigation/go-back-or-home';
import { NotFoundState } from '../navigation/not-found-state';
import { toPaperTopicNameByCode } from './paper-card-view';
import {
  PAPER_AI_SUMMARY_NOTICE,
  PAPER_LANDING_BUTTON_LABEL,
  PAPER_SUMMARY_PENDING_NOTICE,
  PAPER_SUMMARY_UNAVAILABLE_NOTICE,
  type PaperDetailView,
  type PaperSummarySection,
  toPaperDetailView,
} from './paper-detail-view';
import { openPaperLanding } from './open-paper-landing';
import { usePaperDetail, usePaperTopics } from './use-paper-queries';

const SCREEN_TITLE = '논문';
const BACK_ACCESSIBILITY_LABEL = '뒤로';

/**
 * 논문 상세 (탭 밖, #193): 분야 배지 > 한국어 제목 > (번역 아이콘 + 원문 제목) > 저자 > 학회·날짜 · 출처 > 요약 칸(한 줄·핵심 / 대기 / 제목·링크만) > (출판본 보기)
 * 아래 고정 줄: 공식 출판처에서 보기 (외부 브라우저). 초록 원문·PDF 는 보여 주지 않음
 */
export function PaperDetailScreen() {
  const { paperId } = useLocalSearchParams<{ paperId: string }>();
  const paperDetailQuery = usePaperDetail(paperId ?? '');
  const topicNameByCode = toPaperTopicNameByCode(usePaperTopics().data);
  const detailView = paperDetailQuery.data === undefined ? undefined : toPaperDetailView(paperDetailQuery.data, topicNameByCode);

  return (
    <SbScreen>
      <SbScreenHeader title={SCREEN_TITLE} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <ScrollView contentContainerStyle={styles.content}>{renderContent()}</ScrollView>
      {detailView !== undefined && (
        <SbBottomActionBar
          primaryAction={
            <SbFilledButton
              label={PAPER_LANDING_BUTTON_LABEL}
              accessibilityLabel={`${PAPER_LANDING_BUTTON_LABEL}, 외부 브라우저로 열어요`}
              trailingIconName="open-in-new"
              onPress={() => void openPaperLanding(detailView.landingUrl)}
            />
          }
        />
      )}
    </SbScreen>
  );

  /** 본문: 로딩 뼈대 / 찾지 못함(돌아가기·홈으로) / 오류(에러 코드·다시 시도) / 상세 */
  function renderContent() {
    if (paperDetailQuery.isPending) return <SbLoadingSkeleton variant="articleDetail" />;
    if (paperDetailQuery.isError) {
      const failure = toAppFailure(paperDetailQuery.error);
      if (failure.errorCode === RESOURCE_NOT_FOUND_ERROR_CODE) {
        return <NotFoundState title="논문을 찾지 못했어요" description="숨겨졌거나 주소가 바뀌었을 수 있어요." errorCode={failure.errorCode} />;
      }
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => paperDetailQuery.refetch()} />;
    }
    if (detailView === undefined) return null;
    return (
      <View>
        <PaperDetailHeading detailView={detailView} />
        <PaperSummaryContent summarySection={detailView.summarySection} />
        {detailView.publishedVersion !== undefined && (
          <SbListRow
            title="출판본 보기"
            detail={detailView.publishedVersion.title}
            trailingIconName="open-in-new"
            accessibilityLabel={`출판본 보기, ${detailView.publishedVersion.title}`}
            onPress={() => detailView.publishedVersion !== undefined && void openPaperLanding(detailView.publishedVersion.url)}
          />
        )}
      </View>
    );
  }
}

/** 상세 머리: 분야 배지 > 제목 > (번역 아이콘 + 원문 제목) > 저자 > 학회·날짜 > 출처 */
function PaperDetailHeading({ detailView }: { detailView: PaperDetailView }) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.heading}>
      {detailView.topicName !== undefined && <SbBadgeRow badges={[{ label: detailView.topicName, tone: 'subject' }]} />}
      <View accessibilityRole="header">
        <SbText variant="detailTitle" color={colors.label}>
          {detailView.title}
        </SbText>
      </View>
      {detailView.originalTitle !== undefined && (
        <View style={styles.originalTitle}>
          {detailView.translatedMarkLabel !== undefined && <SbTranslatedMark accessibilityLabel={detailView.translatedMarkLabel} />}
          <View style={styles.originalTitleText}>
            <SbText variant="caption" color={colors.tertiaryLabel}>
              {detailView.originalTitle}
            </SbText>
          </View>
        </View>
      )}
      {detailView.authorLabel !== undefined && (
        <SbText variant="caption" color={colors.secondaryLabel}>
          {detailView.authorLabel}
        </SbText>
      )}
      <SbText variant="timeLabel" color={colors.tertiaryLabel}>
        {detailView.sourceLabel === undefined ? detailView.venueDateLabel : `${detailView.venueDateLabel} · 출처 ${detailView.sourceLabel}`}
      </SbText>
    </View>
  );
}

/** 요약 칸: 한 줄 요약 카드 + 핵심 카드 + AI 안내 / 대기 안내 / 요약 없음 안내 (제목·출판처 링크만) */
function PaperSummaryContent({ summarySection }: { summarySection: PaperSummarySection }) {
  if (summarySection.kind === 'pending') return <SbInlineNotice message={PAPER_SUMMARY_PENDING_NOTICE} />;
  if (summarySection.kind === 'unavailable') return <SbInlineNotice message={PAPER_SUMMARY_UNAVAILABLE_NOTICE} />;
  return (
    <View style={styles.summary}>
      {summarySection.oneLine !== undefined && (
        <SbBriefCard title="한 줄 요약" iconName="subject" noticeLabel={AI_SUMMARY_NOTICE_LABEL}>
          <SbBriefParagraph text={summarySection.oneLine} />
        </SbBriefCard>
      )}
      {summarySection.keyPointFacts.length > 0 && (
        <SbBriefCard title="핵심" iconName="format-list-numbered" noticeLabel={AI_SUMMARY_NOTICE_LABEL}>
          <SbFactTable facts={summarySection.keyPointFacts} expandLabel="더 보기" collapseLabel="접기" />
        </SbBriefCard>
      )}
      <SbInlineNotice message={PAPER_AI_SUMMARY_NOTICE} />
    </View>
  );
}

const styles = StyleSheet.create({
  // 오류·찾지 못함 안내가 남은 높이 가운데에 오도록
  content: { flexGrow: 1, paddingBottom: sbSpacing.large },
  heading: { gap: sbSpacing.small, paddingHorizontal: sbSpacing.pageHorizontal, paddingVertical: sbSpacing.medium },
  // 번역 아이콘 + 원문 제목 (아이콘은 첫 줄 높이에 맞춤)
  originalTitle: { flexDirection: 'row', alignItems: 'flex-start', gap: sbSpacing.extraSmall },
  originalTitleText: { flex: 1 },
  summary: { gap: sbSpacing.tileGap },
});
