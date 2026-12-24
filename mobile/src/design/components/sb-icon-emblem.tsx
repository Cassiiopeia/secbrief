import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbSize, toSbPanelStyle } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';

/** 그림 판: 선 둥근 정사각 + 큰 아이콘 (안내 카드·결과 화면의 중심 그림, 읽기 도우미는 곁의 글로) */
export function SbIconEmblem({ iconName }: { iconName: SbIconName }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.emblem} accessible={false} importantForAccessibility="no-hide-descendants">
      <MaterialIcons name={iconName} size={sbSize.emblemIcon} color={colors.label} />
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    emblem: {
      ...toSbPanelStyle(colors),
      width: sbSize.emblem,
      height: sbSize.emblem,
      alignItems: 'center',
      justifyContent: 'center',
    },
  });
