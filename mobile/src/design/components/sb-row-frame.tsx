import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { type ReactNode, createContext, useContext } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbSize, sbSpacing, toSbPanelStyle } from '../tokens';
import { SbText } from './sb-text';

/** 줄 앞 아이콘 이름 (선 아이콘 *-outline 우선) */
export type SbRowIconName = keyof typeof MaterialCommunityIcons.glyphMap;

const SbRowGroupContext = createContext(false);

/** 줄 묶음 판 안인지 (안내 상자처럼 판 안에서 상자를 벗는 부품이 씀) */
export function useIsInSbRowGroup(): boolean {
  return useContext(SbRowGroupContext);
}

/** 설정·목록 줄 묶음: 1px 선 판 하나에 줄을 담음. 마지막 줄 아래 선은 판 테두리 밖으로 밀어 겹치지 않게 */
export function SbRowGroup({ children }: { children: ReactNode }) {
  const styles = useSbStyles(createStyles);
  return (
    <SbRowGroupContext.Provider value={true}>
      <View style={styles.group}>
        <View style={styles.groupRows}>{children}</View>
      </View>
    </SbRowGroupContext.Provider>
  );
}

interface SbRowFrameProps {
  /** 줄 앞 단색 선 아이콘. 한 묶음의 줄은 모두 넣거나 모두 뺌 */
  iconName?: SbRowIconName;
  title: string;
  detail?: string;
  /** 바꿀 수 없는 행의 제목을 흐리게 */
  isTitleDimmed?: boolean;
  /** 지우는 동작 행 (예: 계정 삭제) 제목을 위험 색으로 (#127) */
  isDestructive?: boolean;
  /** 오른쪽에 놓이는 것 (아이콘, 스위치) */
  trailing?: ReactNode;
  /** 누를 수 없는 정보 행을 한 덩어리로 읽어 줄 때의 문구 (누르는 행은 바깥 래퍼가 읽음) */
  accessibilityLabel?: string;
}

/** 설정·목록 행 틀: (앞 아이콘) + 제목 + (설명) + (오른쪽 요소) + 글 시작 위치에 맞춘 아래 구분선. 설정·목록 행 부품이 함께 씀 */
export function SbRowFrame({ iconName, title, detail, isTitleDimmed = false, isDestructive = false, trailing, accessibilityLabel }: SbRowFrameProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.row} accessible={accessibilityLabel !== undefined} accessibilityLabel={accessibilityLabel}>
      {iconName !== undefined && (
        // 장식 아이콘: 읽기 도우미는 제목만 읽음
        <View accessibilityElementsHidden importantForAccessibility="no-hide-descendants">
          <MaterialCommunityIcons name={iconName} size={sbSize.leadingRowIcon} color={toIconColor(colors, isTitleDimmed, isDestructive)} />
        </View>
      )}
      <View style={styles.content}>
        <View style={styles.text}>
          <SbText variant="rowTitle" color={toTitleColor(colors, isTitleDimmed, isDestructive)}>
            {title}
          </SbText>
          {detail !== undefined && (
            <SbText variant="caption" color={colors.tertiaryLabel}>
              {detail}
            </SbText>
          )}
        </View>
        {trailing}
      </View>
    </View>
  );
}

/** 제목 색: 흐림 > 위험 > 기본 */
function toTitleColor(colors: SbColors, isTitleDimmed: boolean, isDestructive: boolean): string {
  if (isTitleDimmed) return colors.tertiaryLabel;
  return isDestructive ? colors.severityCritical : colors.label;
}

/** 앞 아이콘 색: 흐림 > 위험 > 보조 */
function toIconColor(colors: SbColors, isTitleDimmed: boolean, isDestructive: boolean): string {
  if (isTitleDimmed) return colors.tertiaryLabel;
  return isDestructive ? colors.severityCritical : colors.secondaryLabel;
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    group: { ...toSbPanelStyle(colors), marginHorizontal: sbSpacing.pageHorizontal, overflow: 'hidden' },
    groupRows: { marginBottom: -sbLineWidth },
    row: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.compact, paddingHorizontal: sbSpacing.pageHorizontal },
    content: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.compact,
      minHeight: sbSize.minimumTouchTarget + sbSpacing.small,
      paddingVertical: sbSpacing.compact,
      borderBottomWidth: sbLineWidth,
      borderBottomColor: colors.separator,
    },
    text: { flex: 1, gap: sbSpacing.hairline },
  });
