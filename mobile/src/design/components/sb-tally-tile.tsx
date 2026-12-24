import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbSpacing, toSbPanelStyle } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbStatusDot } from './sb-status-dot';
import { SbText } from './sb-text';

interface SbTallyTileProps {
  /** 큰 값 (예: 3) */
  valueLabel: string;
  title: string;
  /** 아래 점 표시 (예: 새 소식 1) */
  badgeLabel?: string;
  accessibilityLabel: string;
  onPress: () => void;
}

/** 개수 칸 (#241 프로필 숫자 3칸): 큰 값 > 이름 > (표시). 나란히 놓으면 같은 너비·높이 */
export function SbTallyTile({ valueLabel, title, badgeLabel, accessibilityLabel, onPress }: SbTallyTileProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <SbPressable accessibilityLabel={accessibilityLabel} onPress={onPress} isFilling>
      <View style={styles.tile}>
        <SbText variant="statValue" color={colors.label} numberOfLines={sbMaximumLines.singleLine}>
          {valueLabel}
        </SbText>
        <SbText variant="caption" color={colors.secondaryLabel} numberOfLines={sbMaximumLines.singleLine}>
          {title}
        </SbText>
        {badgeLabel !== undefined && (
          <View style={styles.badge}>
            <SbStatusDot tone="urgent" />
            <SbText variant="badgeLabel" color={colors.secondaryLabel} numberOfLines={sbMaximumLines.singleLine}>
              {badgeLabel}
            </SbText>
          </View>
        )}
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    tile: { ...toSbPanelStyle(colors), flexGrow: 1, gap: sbSpacing.extraSmall, padding: sbSpacing.statTilePadding },
    badge: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.extraSmall },
  });
