import { Linking, StyleSheet, View } from 'react-native';

import { SbPressable, SbText, type SbColors, sbSpacing, toSbPanelStyle, useSbStyles, useSbTheme } from '@/design';

/** 알림 권한 안내 문구·버튼 단일 원본 (계정 구독 알림, #426) */
export const ACCOUNT_ALERT_PERMISSION_NOTICE = {
  message: '기기 설정에서 알림을 허용하면 알려 드려요',
  actionLabel: '설정 열기',
} as const;

/** 권한이 없을 때 안내 줄: 문구 + 설정 열기 (관심 기술·CVE 변경 알림·사안 따라가기 공통) */
export function PermissionDeniedNotice({
  message = ACCOUNT_ALERT_PERMISSION_NOTICE.message,
  actionLabel = ACCOUNT_ALERT_PERMISSION_NOTICE.actionLabel,
  onOpenSettings,
}: {
  message?: string;
  actionLabel?: string;
  onOpenSettings?: () => void;
}) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const onActionPressed = () => {
    onOpenSettings?.();
    void Linking.openSettings();
  };
  return (
    <View style={styles.outer}>
      <View style={styles.notice}>
        <View style={styles.message}>
          <SbText variant="caption" color={colors.secondaryLabel}>
            {message}
          </SbText>
        </View>
        <SbPressable accessibilityLabel={actionLabel} onPress={onActionPressed} feedback="dim">
          <View style={styles.action}>
            <SbText variant="button" color={colors.label}>
              {actionLabel}
            </SbText>
          </View>
        </SbPressable>
      </View>
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    outer: { paddingHorizontal: sbSpacing.tileHorizontal, paddingBottom: sbSpacing.small },
    notice: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingLeft: sbSpacing.compact,
      ...toSbPanelStyle(colors),
    },
    message: { flex: 1, paddingVertical: sbSpacing.compact },
    action: { paddingHorizontal: sbSpacing.compact, paddingVertical: sbSpacing.compact },
  });
