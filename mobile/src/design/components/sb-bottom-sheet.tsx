import { type ReactNode, useEffect, useState } from 'react';
import { type LayoutChangeEvent, Modal, StyleSheet, View } from 'react-native';
import Animated, { useAnimatedStyle, useSharedValue, withSpring, withTiming } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMotion, sbLineWidth, sbRadius, sbSize, sbSpacing } from '../tokens';
import { SbFilledButton } from './sb-filled-button';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

export interface SbBottomSheetAction {
  label: string;
  onPress: () => void;
}

interface SbBottomSheetProps {
  isVisible: boolean;
  title: string;
  /** 가림막 누름·뒤로 가기·닫기 버튼 공통 */
  onDismiss: () => void;
  /** 아래 버튼 2개: 곁들이는 버튼(예: 처음대로) + 주 버튼(예: 다 골랐어요). 하나만 있으면 그 버튼이 줄을 채움 */
  secondaryAction?: SbBottomSheetAction;
  primaryAction?: SbBottomSheetAction;
  /** 가림막 읽기 도우미 문구 (예: 닫기) */
  dismissAccessibilityLabel: string;
  children: ReactNode;
}

// 손잡이 막대 크기 (보이는 표시만, 끌기 없음)
const GRABBER_WIDTH = 36;
const GRABBER_HEIGHT = 5;
// 높이를 재기 전 시작 위치 (화면 밖 아래로 충분히)
const UNMEASURED_SHEET_OFFSET = 800;

/**
 * 아래에서 올라오는 시트 (#138 거르기): 가림막 흐려짐 + 시트 gentle 스프링으로 올라옴, 닫을 때 exit 곡선으로 짧게 내려감
 * 투명도·이동만 UI 스레드에서 (#140). 동작 줄이기면 바로 나타나고 사라짐 (Reanimated 기본)
 */
export function SbBottomSheet({ isVisible, title, onDismiss, secondaryAction, primaryAction, dismissAccessibilityLabel, children }: SbBottomSheetProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const insets = useSafeAreaInsets();
  // 닫히는 움직임이 끝날 때까지 Modal 을 붙여 둠
  const [isMounted, setIsMounted] = useState(isVisible);
  // 열림 진행도 (0 닫힘 ~ 1 열림), 시트 높이 (내려가 있을 거리)
  const openProgress = useSharedValue(0);
  const sheetHeight = useSharedValue(UNMEASURED_SHEET_OFFSET);

  if (isVisible && !isMounted) setIsMounted(true);

  useEffect(() => {
    if (isVisible) {
      openProgress.set(withSpring(1, sbMotion.sheetSpring));
      return;
    }
    openProgress.set(withTiming(0, { duration: sbMotion.sheetHideMilliseconds, easing: sbMotion.sheetHideEasing }));
    // 내려가는 움직임 뒤 떼어 냄 (JS 타이머: UI 스레드 완료 콜백 없이 단순하게)
    const unmountTimer = setTimeout(() => setIsMounted(false), sbMotion.sheetHideMilliseconds);
    return () => clearTimeout(unmountTimer);
  }, [isVisible, openProgress]);

  const scrimStyle = useAnimatedStyle(() => ({ opacity: openProgress.value }));
  const sheetStyle = useAnimatedStyle(() => ({ transform: [{ translateY: (1 - openProgress.value) * sheetHeight.value }] }));
  const onSheetLayout = (event: LayoutChangeEvent) => sheetHeight.set(event.nativeEvent.layout.height);
  // 안전 영역 아래 여백은 재는 값이라 StyleSheet 에 둘 수 없음
  const bottomInsetStyle = { paddingBottom: Math.max(insets.bottom, sbSpacing.medium) };

  if (!isMounted) return null;
  return (
    <Modal transparent visible animationType="none" statusBarTranslucent navigationBarTranslucent onRequestClose={onDismiss}>
      <View style={styles.root}>
        <Animated.View style={[styles.scrim, scrimStyle]}>
          <SbPressable accessibilityLabel={dismissAccessibilityLabel} onPress={onDismiss} feedback="dim" isFilling>
            <View style={styles.fill} />
          </SbPressable>
        </Animated.View>
        <Animated.View style={[styles.sheet, bottomInsetStyle, sheetStyle]} onLayout={onSheetLayout} accessibilityViewIsModal>
          <View style={styles.grabber} />
          <View accessibilityRole="header">
            <SbText variant="headline" color={colors.label}>
              {title}
            </SbText>
          </View>
          <View style={styles.content}>{children}</View>
          {(secondaryAction !== undefined || primaryAction !== undefined) && (
            <View style={styles.actions}>
              {secondaryAction !== undefined && (
                <View style={primaryAction === undefined && styles.primaryAction}>
                  <SbFilledButton label={secondaryAction.label} tone="quiet" onPress={secondaryAction.onPress} />
                </View>
              )}
              {primaryAction !== undefined && (
                <View style={styles.primaryAction}>
                  <SbFilledButton label={primaryAction.label} onPress={primaryAction.onPress} />
                </View>
              )}
            </View>
          )}
        </Animated.View>
      </View>
    </Modal>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    root: { flex: 1, justifyContent: 'flex-end' },
    scrim: { ...StyleSheet.absoluteFill, backgroundColor: colors.scrim },
    fill: { flex: 1 },
    sheet: {
      gap: sbSpacing.compact,
      paddingTop: sbSpacing.small,
      paddingHorizontal: sbSpacing.pageHorizontal,
      borderTopLeftRadius: sbRadius.tile,
      borderTopRightRadius: sbRadius.tile,
      borderTopWidth: sbLineWidth,
      borderColor: colors.separator,
      backgroundColor: colors.surface,
    },
    grabber: {
      alignSelf: 'center',
      width: GRABBER_WIDTH,
      height: GRABBER_HEIGHT,
      borderRadius: sbRadius.pill,
      backgroundColor: colors.separator,
    },
    content: { gap: sbSpacing.small },
    actions: { flexDirection: 'row', gap: sbSpacing.small, paddingTop: sbSpacing.small, minHeight: sbSize.minimumTouchTarget },
    primaryAction: { flex: 1 },
  });
