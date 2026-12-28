import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbFullLargeTextMaximumLines } from '../theme/use-sb-large-text-maximum-lines';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbSize, sbSpacing, toSbPanelStyle } from '../tokens';
import { SbFilledButton } from './sb-filled-button';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbPromptCardProps {
  title: string;
  message: string;
  primaryLabel: string;
  /** 닫기 글자 버튼 (없으면 주 버튼만: 늘 두는 카드, 예: 더보기 로그인 카드 #127) */
  dismissLabel?: string;
  onPrimaryPress: () => void;
  onDismissPress?: () => void;
  /** card 제목·설명·버튼 상자(기본), banner 한 줄 띠: 설명 + 글자 버튼 + 닫기 아이콘 (목록 위 자리를 적게, #138) */
  layout?: 'card' | 'banner';
}

const BANNER_CLOSE_ICON_SIZE = 18;

/** 부드러운 안내 2종 (#93 관심 기술 처음 안내): 카드(제목 > 설명 > 주 버튼 + 닫기 글자 버튼), 한 줄 띠(#138) */
export function SbPromptCard({ title, message, primaryLabel, dismissLabel, onPrimaryPress, onDismissPress, layout = 'card' }: SbPromptCardProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  // 큰 글자에서는 줄 수 제한 없음: 뒤가 잘리면 안내의 뜻이 달라짐
  const bannerMaximumLines = useSbFullLargeTextMaximumLines('caption', sbMaximumLines.articleSummary);
  if (layout === 'banner') {
    return (
      <View style={styles.outer}>
        <View style={styles.banner} accessibilityLabel={title}>
          <View style={styles.bannerMessage}>
            <SbText variant="caption" color={colors.secondaryLabel} numberOfLines={bannerMaximumLines}>
              {message}
            </SbText>
          </View>
          <SbPressable accessibilityLabel={primaryLabel} onPress={onPrimaryPress} feedback="dim">
            <View style={styles.bannerAction}>
              <SbText variant="button" color={colors.label}>
                {primaryLabel}
              </SbText>
            </View>
          </SbPressable>
          {dismissLabel !== undefined && onDismissPress !== undefined && (
          <SbPressable accessibilityLabel={dismissLabel} onPress={onDismissPress} feedback="dim">
            <View style={styles.bannerClose}>
              <MaterialIcons name="close" size={BANNER_CLOSE_ICON_SIZE} color={colors.tertiaryLabel} />
            </View>
          </SbPressable>
          )}
        </View>
      </View>
    );
  }
  return (
    <View style={styles.outer}>
      <View style={styles.card}>
        <View accessibilityRole="header">
          <SbText variant="sectionTitle" color={colors.label}>
            {title}
          </SbText>
        </View>
        <SbText variant="body" color={colors.secondaryLabel}>
          {message}
        </SbText>
        <View style={styles.actions}>
          <View style={styles.primary}>
            <SbFilledButton label={primaryLabel} onPress={onPrimaryPress} />
          </View>
          {dismissLabel !== undefined && onDismissPress !== undefined && (
            <SbPressable accessibilityLabel={dismissLabel} accessibilityRole="button" onPress={onDismissPress} feedback="dim">
              <View style={styles.dismiss}>
                <SbText variant="button" color={colors.tertiaryLabel}>
                  {dismissLabel}
                </SbText>
              </View>
            </SbPressable>
          )}
        </View>
      </View>
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    outer: { paddingHorizontal: sbSpacing.tileHorizontal, paddingVertical: sbSpacing.small },
    card: { ...toSbPanelStyle(colors), gap: sbSpacing.small, padding: sbSpacing.medium },
    actions: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.compact },
    primary: { flex: 1 },
    dismiss: { paddingHorizontal: sbSpacing.small, paddingVertical: sbSpacing.compact },
    banner: { ...toSbPanelStyle(colors), flexDirection: 'row', alignItems: 'center', paddingLeft: sbSpacing.medium },
    bannerMessage: { flex: 1, paddingVertical: sbSpacing.compact },
    bannerAction: { paddingHorizontal: sbSpacing.small, alignItems: 'center' },
    bannerClose: { width: sbSize.minimumTouchTarget, alignItems: 'center', justifyContent: 'center' },
  });
