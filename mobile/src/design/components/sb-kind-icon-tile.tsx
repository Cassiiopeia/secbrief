import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbUnreadDot } from './sb-unread-dot';

/**
 * 종류 타일 색조 6개 (#124): 바탕은 모두 회색, 색은 아이콘에만
 * exploited 악용 중, critical 고위험(심각도 빨강), urgent KISA 긴급(보라), interest 관심 기술(민트·보라), notice 공지사항, digest 아침 요약
 */
export type SbKindIconTone = 'exploited' | 'critical' | 'urgent' | 'interest' | 'notice' | 'digest';

export interface SbKindIconTileProps {
  iconName: SbIconName;
  tone: SbKindIconTone;
  /** 오른쪽 위 안 본 글 점 */
  hasUnreadDot?: boolean;
}

/** 알림 종류 아이콘 타일 (알림함 행·알림 상세 머리 공용): 둥근 정사각 + 종류 아이콘, 읽기 도우미는 붙는 쪽 글로 알림 */
export function SbKindIconTile({ iconName, tone, hasUnreadDot = false }: SbKindIconTileProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.tile} accessible={false} importantForAccessibility="no-hide-descendants">
      <MaterialIcons name={iconName} size={sbSize.kindIcon} color={toIconColor(colors, tone)} />
      <View style={styles.dotCorner}>
        <SbUnreadDot isVisible={hasUnreadDot} />
      </View>
    </View>
  );
}

/** 색조 > 아이콘 색 */
function toIconColor(colors: SbColors, tone: SbKindIconTone): string {
  switch (tone) {
    case 'exploited':
      return colors.label;
    case 'critical':
      return colors.severityCritical;
    case 'urgent':
      return colors.featureDot;
    case 'interest':
      return colors.urgent;
    case 'notice':
      return colors.secondaryLabel;
    case 'digest':
      return colors.label;
  }
}

// 점이 타일 모서리에 반쯤 걸치게 (점 지름의 절반만큼 바깥으로)
const DOT_CORNER_OFFSET = -sbSize.unreadDot / 2;

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    tile: {
      width: sbSize.kindIconTile,
      height: sbSize.kindIconTile,
      borderRadius: sbRadius.thumbnail,
      alignItems: 'center',
      justifyContent: 'center',
      backgroundColor: colors.surfaceRaised,
    },
    dotCorner: { position: 'absolute', top: DOT_CORNER_OFFSET, right: DOT_CORNER_OFFSET },
  });
