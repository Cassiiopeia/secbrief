import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { type ReactNode, useRef } from 'react';
import { StyleSheet, View } from 'react-native';
import ReanimatedSwipeable, { type SwipeableMethods } from 'react-native-gesture-handler/ReanimatedSwipeable';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbSize, sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbText } from './sb-text';

interface SbSwipeRevealRowProps {
  /** 밀 때 오른쪽에 드러나는 칸의 아이콘·글자 */
  actionIconName: SbIconName;
  actionLabel: string;
  /** 끝까지 밀어 열었을 때 (행은 바로 제자리로) */
  onSwipedOpen: () => void;
  /** 행 내용: 누름 동작은 guardPress 로 감싸기 (민 손을 떼는 순간의 누름 무시) */
  children: (guardPress: (press: () => void) => () => void) => ReactNode;
}

// 손을 뗀 뒤 누름을 계속 무시하는 시간 (놓는 순간 누름이 따라 오는 환경: 웹 마우스)
const PRESS_IGNORE_AFTER_RELEASE_MILLISECONDS = 300;

/**
 * 왼쪽으로 밀어 동작을 여는 행 (#308): 밀면 오른쪽 칸이 드러나고, 열리면 동작 실행 > 행은 닫힘
 * 숨은 동작이므로 같은 동작의 보이는 버튼을 행 안에 함께 둠 (읽기 도우미는 그 버튼)
 */
export function SbSwipeRevealRow({ actionIconName, actionLabel, onSwipedOpen, children }: SbSwipeRevealRowProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const swipeableRef = useRef<SwipeableMethods>(null);
  const isSwipingRef = useRef(false);
  const startSwipe = () => {
    isSwipingRef.current = true;
  };
  const endSwipe = () => {
    setTimeout(() => {
      isSwipingRef.current = false;
    }, PRESS_IGNORE_AFTER_RELEASE_MILLISECONDS);
  };
  const guardPress = (press: () => void) => () => {
    if (!isSwipingRef.current) press();
  };
  const renderAction = () => (
    <View style={styles.action} accessible={false} importantForAccessibility="no-hide-descendants">
      <MaterialIcons name={actionIconName} size={sbSize.rowIcon} color={colors.label} />
      <SbText variant="badgeLabel" color={colors.label}>
        {actionLabel}
      </SbText>
    </View>
  );
  return (
    <ReanimatedSwipeable
      ref={swipeableRef}
      renderRightActions={renderAction}
      overshootRight={false}
      onSwipeableOpenStartDrag={startSwipe}
      onSwipeableWillClose={endSwipe}
      onSwipeableWillOpen={() => {
        endSwipe();
        swipeableRef.current?.close();
        onSwipedOpen();
      }}>
      {children(guardPress)}
    </ReanimatedSwipeable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    action: {
      width: sbSize.minimumTouchTarget * 2,
      alignItems: 'center',
      justifyContent: 'center',
      gap: sbSpacing.extraSmall,
      backgroundColor: colors.surfaceRaised,
    },
  });
