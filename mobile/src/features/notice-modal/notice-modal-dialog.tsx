import { ScrollView, StyleSheet, View } from 'react-native';

import { toApiAbsoluteUrl } from '@/core/config/api-config';
import type { NoticeModal } from '@/data/models/notice-modal';
import {
  SbContentImage,
  SbDialog,
  SbFilledButton,
  SbText,
  sbSpacing,
  useSbArticleImageState,
  useSbFontScale,
  useSbStyles,
  useSbTheme,
  type SbColors,
} from '@/design';

import { toNoticeCallToActionTarget } from './notice-call-to-action-target';
import { NOTICE_MODAL_TEXTS } from './notice-modal-texts';

// 이 배율 이상 큰 글자면 아래 두 버튼을 세로로 쌓음 (글자가 잘리지 않게)
const STACKED_BUTTONS_FONT_SCALE = 1.3;

interface NoticeModalDialogProps {
  notice: NoticeModal;
  onClosePressed: () => void;
  onSnoozePressed: () => void;
  onCallToActionPressed: () => void;
}

/**
 * 공지 모달: (이미지) > 공지 라벨 > 제목 > 본문(길면 이 안에서 스크롤) > (버튼) > 일주일간 보지 않기 · 닫기
 * 이미지가 없거나 못 불러오면 글만, 모르는 버튼은 숨김, Android 뒤로 가기는 닫기
 */
export function NoticeModalDialog({ notice, onClosePressed, onSnoozePressed, onCallToActionPressed }: NoticeModalDialogProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isButtonStacked = useSbFontScale('button') >= STACKED_BUTTONS_FONT_SCALE;
  const imageUrl = notice.image === undefined ? undefined : toApiAbsoluteUrl(notice.image.path);
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(imageUrl);
  const callToActionTarget = toNoticeCallToActionTarget(notice.callToAction);
  return (
    <SbDialog isVisible onRequestClose={onClosePressed} accessibilityLabel={`${NOTICE_MODAL_TEXTS.kindLabel}, ${notice.title}`}>
      <ScrollView style={styles.scroll} contentContainerStyle={styles.scrollContent} bounces={false}>
        {shownImageUrl !== undefined && notice.image !== undefined && (
          <SbContentImage
            imageUrl={shownImageUrl}
            aspectRatio={notice.image.width / notice.image.height}
            accessibilityLabel={notice.image.altText ?? NOTICE_MODAL_TEXTS.imageFallbackAccessibilityLabel}
            onImageFailed={onImageFailed}
          />
        )}
        <View style={styles.text}>
          <SbText variant="capsLabel" color={colors.urgent}>
            {NOTICE_MODAL_TEXTS.kindLabel}
          </SbText>
          <View accessibilityRole="header">
            <SbText variant="headline" color={colors.label}>
              {notice.title}
            </SbText>
          </View>
          <SbText variant="body" color={colors.secondaryLabel}>
            {notice.body}
          </SbText>
        </View>
      </ScrollView>
      <View style={styles.actions}>
        {callToActionTarget !== undefined && notice.callToAction !== undefined && (
          <SbFilledButton
            label={notice.callToAction.label}
            trailingIconName={callToActionTarget.kind === 'webUrl' ? 'open-in-new' : 'chevron-right'}
            accessibilityLabel={
              callToActionTarget.kind === 'webUrl'
                ? `${notice.callToAction.label}${NOTICE_MODAL_TEXTS.webUrlAccessibilitySuffix}`
                : notice.callToAction.label
            }
            onPress={onCallToActionPressed}
          />
        )}
        <View style={[styles.secondaryActions, isButtonStacked && styles.stackedActions]}>
          <View style={isButtonStacked ? undefined : styles.secondaryAction}>
            <SbFilledButton
              tone="quiet"
              label={NOTICE_MODAL_TEXTS.snoozeLabel}
              accessibilityLabel={NOTICE_MODAL_TEXTS.snoozeAccessibilityLabel}
              onPress={onSnoozePressed}
            />
          </View>
          <View style={isButtonStacked ? undefined : styles.secondaryAction}>
            <SbFilledButton tone="quiet" label={NOTICE_MODAL_TEXTS.closeLabel} onPress={onClosePressed} />
          </View>
        </View>
      </View>
    </SbDialog>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    // 본문이 길면 카드 높이 안에서 이 부분만 스크롤 (버튼은 늘 보임)
    scroll: { flexShrink: 1 },
    scrollContent: { flexGrow: 0 },
    text: { gap: sbSpacing.small, paddingHorizontal: sbSpacing.large, paddingTop: sbSpacing.large, paddingBottom: sbSpacing.medium },
    actions: {
      gap: sbSpacing.small,
      paddingHorizontal: sbSpacing.large,
      paddingTop: sbSpacing.compact,
      paddingBottom: sbSpacing.large,
      borderTopWidth: StyleSheet.hairlineWidth,
      borderTopColor: colors.separator,
    },
    secondaryActions: { flexDirection: 'row', gap: sbSpacing.small },
    stackedActions: { flexDirection: 'column' },
    // 글자 너비만큼 자리 + 남는 폭 나눔 (보지 않기 글자가 잘리지 않게)
    secondaryAction: { flexGrow: 1, flexShrink: 1 },
  });
