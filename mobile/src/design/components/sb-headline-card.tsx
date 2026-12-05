import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbRadius, sbSize, sbSpacing, toSbArticleTitleColor } from '../tokens';
import { SbArticleCover } from './sb-article-image';
import { SbArticleFootnote } from './sb-article-footnote';
import { SbArticleKicker, type SbArticleKickerContent } from './sb-article-kicker';
import { SbCardMetaAction } from './sb-card-meta-action';
import { type SbArticleSecondaryLine, SbArticleSecondaryLineText } from './sb-article-secondary-line';
import { SbCvssGauge, type SbCvssGaugeValue } from './sb-cvss-gauge';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';
import type { SbTopicCoverSelection } from './sb-topic-cover-sources';

interface SbHeadlineCardProps {
  /** rail 가로 레일 안 카드(고정 너비), wide 화면 너비 카드(목록 대표 자리) */
  layout: 'rail' | 'wide';
  title: string;
  /** 제목 아래 작은 줄 (AI 한 줄 요약 또는 번역 항목의 원문 제목) */
  secondaryLine?: SbArticleSecondaryLine;
  /** 제목 위 머리 줄: 상태 배지 0~1개 + 분류 · 출처 · 시간 (#137) */
  kicker: SbArticleKickerContent;
  /** 카드 맨 아래 작은 줄 (예: 관련 보도 N건, 없으면 줄 없음) */
  footnote?: string;
  /** 위쪽 대표 이미지 주소 (없거나 못 불러오면 주제 커버) */
  imageUrl?: string;
  /** 이미지가 없을 때 그림 자리를 채울 주제 커버 (#125) */
  topicCover: SbTopicCoverSelection;
  /** 그림 위에 얹는 CVSS 게이지 */
  cvss?: SbCvssGaugeValue;
  /** 이미 읽은 소식 (제목을 흐리게) */
  isRead?: boolean;
  /** 머리 줄 오른쪽 끝 따로 누르는 버튼 (예: 저장, #240) */
  metaAction?: ReactNode;
  accessibilityLabel: string;
  onPress: () => void;
}

/**
 * 큰 소식 카드: (실제 이미지 또는 주제 커버) + CVSS 게이지 > 머리 줄 > 큰 제목 > (AI 한 줄 요약 또는 원문 제목) > (아래 작은 줄)
 * 그림 자리는 늘 같은 높이 (레일에서 이미지 있는 카드와 높이가 맞음, #125). 글 높이는 내용만큼 (해시태그 없음, #137)
 */
export function SbHeadlineCard({
  layout,
  title,
  secondaryLine,
  kicker,
  footnote,
  imageUrl,
  topicCover,
  cvss,
  isRead = false,
  metaAction,
  accessibilityLabel,
  onPress,
}: SbHeadlineCardProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isRail = layout === 'rail';
  return (
    <View style={[styles.card, isRail ? styles.railCard : styles.wideCard]}>
      <SbPressable accessibilityLabel={accessibilityLabel} onPress={onPress} feedback="dim" isFilling={isRail}>
        <View style={isRail ? styles.railCover : styles.wideCover}>
          <SbArticleCover imageUrl={imageUrl} topicCover={topicCover} />
          {cvss !== undefined && (
            <View style={styles.gaugeOverlay}>
              <SbCvssGauge value={cvss} isBoxed />
            </View>
          )}
        </View>
        <View style={styles.body}>
          <SbArticleKicker kicker={kicker} hasTrailingAction={metaAction !== undefined} />
          <SbText
            variant={isRail ? 'streamTitle' : 'headline'}
            color={toSbArticleTitleColor(colors, isRead)}
            numberOfLines={sbMaximumLines.cardTitle}>
            {title}
          </SbText>
          {secondaryLine !== undefined && <SbArticleSecondaryLineText secondaryLine={secondaryLine} />}
          {footnote !== undefined && <SbArticleFootnote text={footnote} />}
        </View>
      </SbPressable>
      {metaAction !== undefined && (
        <SbCardMetaAction placement={isRail ? 'railCover' : 'wideCover'}>
          {metaAction}
        </SbCardMetaAction>
      )}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    card: { borderRadius: sbRadius.tile, overflow: 'hidden', backgroundColor: colors.surface },
    // 레일 카드는 옆 카드와 높이를 맞춤 (레일이 세로로 늘려 줌)
    railCard: { width: sbSize.railCardWidth },
    wideCard: { marginHorizontal: sbSpacing.tileHorizontal, marginBottom: sbSpacing.tileGap },
    railCover: { height: sbSize.railCoverHeight },
    wideCover: { height: sbSize.wideCoverHeight },
    gaugeOverlay: { position: 'absolute', left: sbSpacing.compact, bottom: sbSpacing.compact },
    body: { padding: sbSpacing.medium, gap: sbSpacing.small },
  });
