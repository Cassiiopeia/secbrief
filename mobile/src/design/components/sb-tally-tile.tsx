import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbRadius, sbSpacing } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbTallyTileProps {
  /** 큰 값 (예: 3) */
  valueLabel: string;
  title: string;
  /** 아래 민트 표시 (예: 새 소식 1) */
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
            <SbText variant="badgeLabel" color={colors.onAccent} numberOfLines={sbMaximumLines.singleLine}>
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
    tile: { flexGrow: 1, gap: sbSpacing.extraSmall, padding: sbSpacing.statTilePadding, borderRadius: sbRadius.tile, backgroundColor: colors.surface },
    badge: { alignSelf: 'flex-start', paddingHorizontal: sbSpacing.small, borderRadius: sbRadius.pill, backgroundColor: colors.accent },
  });
