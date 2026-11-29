import type { ReactNode } from 'react';
import { Modal, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { useIsMotionReduced } from '../theme/use-is-motion-reduced';
import { useSbStyles } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize, sbSpacing } from '../tokens';

interface SbDialogProps {
  isVisible: boolean;
  /** Android 뒤로 가기·웹 Esc (닫기와 같게 처리) */
  onRequestClose: () => void;
  /** 화면 읽기가 대화상자를 부르는 이름 (예: 공지 제목) */
  accessibilityLabel: string;
  children: ReactNode;
}

/**
 * 가운데 대화상자: 반투명 막 + 표면 카드 (최대 너비 420, 화면 높이 안에서 줄어듦, 안쪽 스크롤은 쓰는 쪽)
 * 막을 눌러도 닫히지 않음 (실수로 닫힘 방지), 화면 읽기는 대화상자 밖을 읽지 않음 (iOS accessibilityViewIsModal, 웹 Modal 초점 가둠)
 */
export function SbDialog({ isVisible, onRequestClose, accessibilityLabel, children }: SbDialogProps) {
  const styles = useSbStyles(createStyles);
  const isMotionReduced = useIsMotionReduced();
  return (
    <Modal
      transparent
      visible={isVisible}
      animationType={isMotionReduced ? 'none' : 'fade'}
      statusBarTranslucent
      navigationBarTranslucent
      onRequestClose={onRequestClose}
    >
      <View style={styles.scrim}>
        <SafeAreaView style={styles.safeArea} edges={['top', 'bottom', 'left', 'right']}>
          <View
            style={styles.card}
            accessibilityViewIsModal
            accessibilityLabel={accessibilityLabel}
            // 웹: 대화상자 역할 (화면 읽기가 모달로 알림)
            role="dialog"
            aria-modal
          >
            {children}
          </View>
        </SafeAreaView>
      </View>
    </Modal>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    scrim: { flex: 1, backgroundColor: colors.scrim },
    safeArea: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: sbSpacing.large },
    card: {
      width: '100%',
      maxWidth: sbSize.dialogMaximumWidth,
      maxHeight: '100%',
      overflow: 'hidden',
      borderRadius: sbRadius.tile,
      backgroundColor: colors.surface,
    },
  });
