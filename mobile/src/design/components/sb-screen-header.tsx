import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbMaximumLines, sbSize, sbSpacing } from '../tokens';
import { SbIconButton } from './sb-icon-button';
import { SbText } from './sb-text';

interface SbScreenHeaderProps {
  /** 제목 (children 을 주면 제목 대신 그것을 놓음: 검색 입력창) */
  title?: string;
  backAccessibilityLabel: string;
  onBackPress: () => void;
  children?: ReactNode;
  /** 오른쪽 끝에 붙는 것 (예: 알림 받기 알약, #128) */
  trailing?: ReactNode;
}

/** 탭 밖 화면 머리: 뒤로 버튼 + 제목 (또는 검색 입력창) + (오른쪽 요소) */
export function SbScreenHeader({ title, backAccessibilityLabel, onBackPress, children, trailing }: SbScreenHeaderProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.header}>
      <SbIconButton iconName="arrow-back" accessibilityLabel={backAccessibilityLabel} onPress={onBackPress} />
      <View style={styles.center} accessibilityRole={children === undefined ? 'header' : undefined}>
        {children ?? (
          <SbText variant="headline" color={colors.label} numberOfLines={sbMaximumLines.singleLine}>
            {title}
          </SbText>
        )}
      </View>
      {trailing}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.extraSmall,
      minHeight: sbSize.minimumTouchTarget + sbSpacing.small,
      paddingLeft: sbSpacing.extraSmall,
      paddingRight: sbSpacing.pageHorizontal,
      borderBottomWidth: sbLineWidth,
      borderBottomColor: colors.separator,
      marginBottom: sbSpacing.small,
    },
    center: { flex: 1 },
  });
