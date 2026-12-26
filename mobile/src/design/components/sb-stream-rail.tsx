import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { useAnimatedStyle } from 'react-native-reanimated';

import { useSbFontScale } from '../theme/use-sb-font-scale';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbRadius, sbSize, sbSpacing, sbLineWidth, toSbPanelStyle, toSbArticleTitleColor } from '../tokens';
import { SbArticleImage, useSbArticleImageState } from './sb-article-image';
import { toSbArticleTitleMaximumLines } from './sb-article-image-layout';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';
import { useSbPulse } from './use-sb-pulse';

/** 스트림 판: 1px 선 판 + 줄 사이 선, 시간순 항목들 (위가 최신) */
export function SbStreamRail({ children }: { children: ReactNode }) {
  const styles = useSbStyles(createStyles);
  // 첫 줄 위 선은 판 테두리 밖으로 밀어 겹치지 않게
  return (
    <View style={styles.rail}>
      <View style={styles.rows}>{children}</View>
    </View>
  );
}

interface SbStreamRailItemProps {
  /** 예: 'KISA 보호나라 · 2시간 전' (영문은 대문자로 보여 줌) */
  timeLabel: string;
  title: string;
  /** 번역 제목이면 읽기 도우미가 함께 읽는 문구 (화면 표시 없음, #257) */
  translatedTitleAccessibilityLabel?: string;
  /** 소식 대표 이미지 주소 (없거나 못 불러오면 썸네일 없이 제목 전체) */
  thumbnailImageUrl?: string;
  /** 가장 새 항목: 점이 맥박처럼 퍼짐 */
  isLatest?: boolean;
  /** 이미 읽은 소식 (제목을 흐리게) */
  isRead?: boolean;
  onPress?: () => void;
}

const DOT_SIZE = 7;
// 맥박 고리: 가장 커졌을 때 배율, 쉬는 상태 불투명도
const LATEST_RING_SCALE = 3.6;
const LATEST_RING_OPACITY = 0.45;

/** 스트림 항목 한 건: 상태 점 + 게시자·날짜 라벨 + 제목(이미지 있으면 3줄까지, 없으면 전체) + (실제 이미지 썸네일) */
export function SbStreamRailItem({
  timeLabel,
  title,
  translatedTitleAccessibilityLabel,
  thumbnailImageUrl,
  isLatest = false,
  isRead = false,
  onPress,
}: SbStreamRailItemProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const pulse = useSbPulse(isLatest);
  // 큰 글자에서는 두 줄까지: 썸네일 옆 좁은 폭에서 시각이 잘리지 않게
  const isLargeText = useSbFontScale('timeLabel') > 1;
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(thumbnailImageUrl);
  const ringStyle = useAnimatedStyle(() => ({
    opacity: pulse.value === 0 ? 0 : LATEST_RING_OPACITY * (1 - pulse.value),
    transform: [{ scale: 1 + (LATEST_RING_SCALE - 1) * pulse.value }],
  }));
  return (
    <SbPressable accessibilityLabel={[title, translatedTitleAccessibilityLabel, timeLabel].filter((part) => part !== undefined).join(', ')} onPress={onPress} feedback="dim">
      <View style={styles.item}>
        <View style={styles.text}>
          <View style={styles.timeLine}>
            <View style={styles.dotSlot}>
              <Animated.View style={[styles.dot, ringStyle]} />
              <View style={styles.dot} />
            </View>
            <View style={styles.timeLabel}>
              <SbText
                variant="timeLabel"
                color={colors.tertiaryLabel}
                numberOfLines={isLargeText ? sbMaximumLines.compactTitle : sbMaximumLines.singleLine}>
                {timeLabel.toUpperCase()}
              </SbText>
            </View>
          </View>
          <SbText variant="streamTitle" color={toSbArticleTitleColor(colors, isRead)} numberOfLines={toSbArticleTitleMaximumLines(shownImageUrl !== undefined, sbMaximumLines.cardTitle)}>
            {title}
          </SbText>
        </View>
        {shownImageUrl !== undefined && (
          <View style={styles.thumbnail}>
            <SbArticleImage imageUrl={shownImageUrl} onImageFailed={onImageFailed} />
          </View>
        )}
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    rail: { ...toSbPanelStyle(colors), overflow: 'hidden' },
    rows: { marginTop: -sbLineWidth },
    item: {
      flexDirection: 'row',
      alignItems: 'flex-start',
      gap: sbSpacing.medium,
      paddingHorizontal: sbSpacing.medium,
      paddingVertical: sbSpacing.compact,
      borderTopWidth: sbLineWidth,
      borderTopColor: colors.separator,
    },
    dotSlot: { width: DOT_SIZE, height: DOT_SIZE },
    dot: { position: 'absolute', width: DOT_SIZE, height: DOT_SIZE, borderRadius: sbRadius.pill, backgroundColor: colors.urgent },
    text: { flex: 1, gap: sbSpacing.hairline },
    timeLine: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
    timeLabel: { flexShrink: 1 },
    thumbnail: {
      width: sbSize.streamThumbnail,
      height: sbSize.streamThumbnail,
      borderRadius: sbRadius.thumbnail,
      overflow: 'hidden',
    },
  });
