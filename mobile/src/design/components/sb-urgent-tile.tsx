import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbRadius, sbSpacing, toSbPanelStyle } from '../tokens';
import { SbCapsLabel } from './sb-caps-label';
import { SbArticleCover } from './sb-article-image';
import { SbPressable } from './sb-pressable';
import { SbStatusDot } from './sb-status-dot';
import { SbText } from './sb-text';
import type { SbTopicCoverSelection } from './sb-topic-cover-sources';

interface SbUrgentTileProps {
  /** 예: '긴급 / CVSS 9.8' */
  capsLabel: string;
  title: string;
  /** 예: 'NVD · 2026.11.23 09:12 · 2시간 전' */
  footerLabel: string;
  /** 번역 제목이면 읽기 도우미가 함께 읽는 문구 (화면 표시 없음, #257) */
  translatedTitleAccessibilityLabel?: string;
  /** 소식 대표 이미지 주소 (없거나 못 불러오면 주제 커버) */
  coverImageUrl?: string;
  /** 이미지가 없을 때 그림 자리를 채울 주제 커버 (#125) */
  topicCover: SbTopicCoverSelection;
  onPress?: () => void;
}

// 대표 이미지 높이, 제목 위·아래 간격, 아래 줄 위 간격
const COVER_HEIGHT = 120;
const TITLE_TOP_GAP = 8;
const TITLE_BOTTOM_GAP = 16;
const FOOTER_TOP_GAP = 12;
// 제목 줄 수 제한 (원문 설명이 통째로 온 긴 제목이 그림과 함께 타일을 화면 밖으로 밀지 않게)
const TITLE_MAXIMUM_LINES = 4;

/** 긴급 타일: (실제 이미지 또는 주제 커버) + 회색 판 위 점 꼬리표·제목·아래 한 줄 */
export function SbUrgentTile({ capsLabel, title, footerLabel, translatedTitleAccessibilityLabel, coverImageUrl, topicCover, onPress }: SbUrgentTileProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <SbPressable accessibilityLabel={[capsLabel, title, translatedTitleAccessibilityLabel, footerLabel].filter((part) => part !== undefined).join(', ')} onPress={onPress}>
      <View style={styles.tile}>
        <View style={styles.cover}>
          <SbArticleCover imageUrl={coverImageUrl} topicCover={topicCover} />
        </View>
        <View style={styles.body}>
          <View style={styles.tag}>
            <SbStatusDot tone="urgent" />
            <View style={styles.tagLabel}>
              <SbCapsLabel text={capsLabel} color={colors.secondaryLabel} />
            </View>
          </View>
          <View style={styles.title}>
            <SbText variant="tileTitle" color={colors.label} numberOfLines={TITLE_MAXIMUM_LINES}>
              {title}
            </SbText>
          </View>
          <View style={styles.footer}>
            <View style={styles.footerLabel}>
              <SbCapsLabel text={footerLabel} color={colors.tertiaryLabel} />
            </View>
            <SbCapsLabel text="→" color={colors.urgent} />
          </View>
        </View>
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    tile: { ...toSbPanelStyle(colors), overflow: 'hidden' },
    tag: {
      flexDirection: 'row',
      alignItems: 'center',
      alignSelf: 'flex-start',
      gap: sbSpacing.small,
      maxWidth: '100%',
      paddingHorizontal: sbSpacing.small,
      paddingVertical: sbSpacing.hairline,
      borderRadius: sbRadius.tag,
      borderWidth: sbLineWidth,
      borderColor: colors.outline,
    },
    tagLabel: { flexShrink: 1 },
    cover: { height: COVER_HEIGHT },
    body: { padding: sbSpacing.tilePadding },
    title: { marginTop: TITLE_TOP_GAP, marginBottom: TITLE_BOTTOM_GAP },
    footer: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingTop: FOOTER_TOP_GAP,
      borderTopWidth: sbLineWidth,
      borderTopColor: colors.separator,
    },
    footerLabel: { flex: 1 },
  });
