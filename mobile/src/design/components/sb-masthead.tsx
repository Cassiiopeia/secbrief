import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbMaximumLines, sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbIconButton } from './sb-icon-button';
import { SbText } from './sb-text';

/** 머리 오른쪽 아이콘 버튼 (예: 검색, 알림 종) */
export interface SbMastheadAction {
  iconName: SbIconName;
  accessibilityLabel: string;
  onPress: () => void;
  /** 안 본 글 점 */
  hasDot?: boolean;
}

interface SbMastheadProps {
  /** 예: 'SECBRIEF', '소식' */
  title: string;
  /** 예: ['12.01 TUE', '오늘 12건'] */
  trailingLines?: string[];
  /** 오른쪽 아이콘 버튼들 (왼쪽부터 순서대로, 마지막이 맨 오른쪽) */
  actions?: SbMastheadAction[];
}

/**
 * 화면 머리 한 줄 (#244 시안 B): 제목 > 고정폭 라벨(날짜, 건수) > 아이콘 버튼들
 * 폭이 모자라면 라벨은 제목 아래 줄로 내려감 (제목은 줄이지 않고 버튼은 44 유지, #404)
 */
export function SbMasthead({ title, trailingLines = [], actions = [] }: SbMastheadProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const [isTrailingWrapped, setIsTrailingWrapped] = useState(false);
  return (
    <View style={styles.row}>
      <View style={styles.heading}>
        <View style={styles.title} accessibilityRole="header">
          <SbText variant="masthead" color={colors.label} numberOfLines={sbMaximumLines.singleLine}>
            {title}
          </SbText>
        </View>
        {/* 다음 줄로 내려가면(x = 0) 제목과 같은 왼쪽 시작선 */}
        <View
          style={[styles.trailing, isTrailingWrapped && styles.trailingWrapped]}
          onLayout={(event) => setIsTrailingWrapped(event.nativeEvent.layout.x < 1)}>
          {trailingLines.map((line) => (
            <SbText key={line} variant="capsLabel" color={colors.label} numberOfLines={sbMaximumLines.singleLine}>
              {line.toUpperCase()}
            </SbText>
          ))}
        </View>
      </View>
      {actions.length > 0 && (
        <View style={styles.actions}>
          {actions.map((action) => (
            <SbIconButton
              key={action.iconName}
              iconName={action.iconName}
              accessibilityLabel={action.accessibilityLabel}
              onPress={action.onPress}
              hasDot={action.hasDot}
            />
          ))}
        </View>
      )}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    // 높이 = 아이콘 버튼 44 + 위아래 여백 (72)
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingHorizontal: sbSpacing.pageHorizontal,
      paddingVertical: sbSpacing.rowVertical,
      borderBottomWidth: sbLineWidth,
      borderBottomColor: colors.separator,
      marginBottom: sbSpacing.small,
    },
    // 제목 + 라벨: 한 줄이면 라벨은 오른쪽 끝, 안 들어가면 제목 아래 왼쪽
    heading: {
      flex: 1,
      flexDirection: 'row',
      flexWrap: 'wrap',
      alignItems: 'center',
      justifyContent: 'space-between',
      columnGap: sbSpacing.small,
    },
    title: { flexShrink: 0 },
    trailing: { alignItems: 'flex-end' },
    trailingWrapped: { alignItems: 'flex-start' },
    // 아이콘 버튼의 터치 여백만큼 오른쪽으로 내밀어 아이콘을 글 끝선에 맞춤
    actions: { flexDirection: 'row', marginRight: -sbSpacing.small },
  });
