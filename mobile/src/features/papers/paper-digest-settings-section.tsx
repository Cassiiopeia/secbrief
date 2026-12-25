import { StyleSheet, View } from 'react-native';

import { toKoreanClockTime } from '@/core/format/notification-date-formatter';
import {
  SbFilterChips,
  SbInlineErrorState,
  SbPickChips,
  SbReveal,
  SbRowGroup,
  SbSectionHeader,
  SbSwitchRow,
  SbText,
  SbTimePickerRow,
  sbSpacing,
  useSbTheme,
} from '@/design';

import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import {
  PAPER_DIGEST_TEXTS,
  toPaperDigestDayOptions,
  toPaperDigestSwitchDetail,
  toPaperDigestTopicOptions,
  toPaperDigestWithToggledTopic,
} from './paper-digest-view-state';
import { usePaperDigestSettings } from './use-paper-digest-settings';

/**
 * 더보기 새 논문 묶음 구역 (#193, 기본 꺼짐): 받기 스위치 > (켰을 때) 받을 분야(서버 분야, 비우면 모든 분야) > 요일 > 시각
 * 저장 실패는 구역 안 오류 줄(에러 코드·다시 시도), 알림을 못 쓰는 기기는 기기에만 저장
 */
export function PaperDigestSettingsSection() {
  const editor = usePaperDigestSettings({ shouldToastFailure: false });
  const { settings } = editor;
  const isOn = settings.cadence === 'WEEKLY';
  const switchDetail = toPaperDigestSwitchDetail(settings, editor.topicNameByCode);
  const timeLabel = toKoreanClockTime(settings.deliveryTime);

  return (
    <>
      <SbSectionHeader title={PAPER_DIGEST_TEXTS.sectionTitle} caption={PAPER_DIGEST_TEXTS.sectionCaption} />
      <SbRowGroup>
      <SbSwitchRow
        iconName={SETTINGS_ROW_ICONS.paperDigest}
        title={PAPER_DIGEST_TEXTS.switchTitle}
        detail={switchDetail}
        isOn={isOn}
        isDisabled={editor.isSaving}
        accessibilityLabel={`${PAPER_DIGEST_TEXTS.switchTitle}, ${switchDetail}`}
        onToggled={(isNextOn) => editor.save({ ...settings, cadence: isNextOn ? 'WEEKLY' : 'OFF' })}
      />
      {isOn && (
        <SbReveal>
          {/* 분야를 못 받았으면 고르기 줄 없이 모든 분야로 받음 */}
          {editor.topics.length > 0 && (
            <>
              <PaperDigestGroupLabel title={PAPER_DIGEST_TEXTS.topicTitle} caption={PAPER_DIGEST_TEXTS.topicCaption} />
              <SbPickChips
                options={toPaperDigestTopicOptions(editor.topics)}
                pickedValues={settings.topicCodes}
                onToggled={(topicCode) => editor.save(toPaperDigestWithToggledTopic(settings, topicCode))}
              />
            </>
          )}
          <PaperDigestGroupLabel title={PAPER_DIGEST_TEXTS.dayTitle} />
          <SbFilterChips
            options={toPaperDigestDayOptions()}
            selectedValue={settings.dayOfWeek}
            tone="quiet"
            onSelected={(dayOfWeek) => editor.save({ ...settings, dayOfWeek })}
          />
          <SbTimePickerRow
            iconName={SETTINGS_ROW_ICONS.deliveryTime}
            title={PAPER_DIGEST_TEXTS.timeTitle}
            timeOfDay={settings.deliveryTime}
            timeLabel={timeLabel}
            isDisabled={editor.isSaving}
            accessibilityLabel={`새 논문 묶음 받는 시각 ${timeLabel}, 바꾸기`}
            onTimeSelected={(deliveryTime) => editor.save({ ...settings, deliveryTime })}
          />
        </SbReveal>
      )}
      </SbRowGroup>
      {editor.saveFailure !== undefined && (
        <SbInlineErrorState message={editor.saveFailure.userMessage} errorCode={editor.saveFailure.errorCode} onRetry={editor.retrySave} />
      )}
    </>
  );
}

/** 고르기 묶음 머리: 행 제목과 같은 글자 + (설명) */
function PaperDigestGroupLabel({ title, caption }: { title: string; caption?: string }) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.label}>
      <SbText variant="rowTitle" color={colors.label}>
        {title}
      </SbText>
      {caption !== undefined && (
        <SbText variant="caption" color={colors.secondaryLabel}>
          {caption}
        </SbText>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  label: { paddingHorizontal: sbSpacing.pageHorizontal, paddingTop: sbSpacing.small, paddingBottom: sbSpacing.small },
});
