import { hasAnyPushSubscription } from '@/data/models/alert-interest';
import { SbInlineErrorState, SbInlineNotice, SbReveal, SbSwitchRow, SbTimePickerRow } from '@/design';

import { useAlertInterests } from '../interests/use-alert-interests';
import { usePaperDigestSettings } from '../papers/use-paper-digest-settings';
import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import { QUIET_HOURS_EXPLANATION, QUIET_HOURS_SAME_TIME_MESSAGE, QUIET_HOURS_TITLE, toQuietHoursSectionView } from './quiet-hours-view-state';
import { useAlertCategorySettings } from './use-alert-category-settings';
import { useQuietHoursSettings } from './use-quiet-hours-settings';

/**
 * 설정 탭 방해 금지 시간: 스위치 > (켰을 때) 시작·끝 시각 + 보류 알림 안내 > 상태 안내 (알림 종류 없음 / 같은 시각 / 저장 실패)
 * 알림을 쓸 수 없는 기기(웹 등)와 알림 종류가 모두 꺼진 기기에서는 잠금
 */
export function QuietHoursSettingsSection() {
  const alertCategorySettings = useAlertCategorySettings();
  const settings = useQuietHoursSettings();
  const interests = useAlertInterests();
  const paperDigest = usePaperDigestSettings({ shouldToastFailure: false }).settings;
  // 켠 종류가 없어도 관심 기술(#93)·논문 묶음(#371)을 골랐으면 서버 기기가 있음
  const hasEnabledAlertCategory = hasAnyPushSubscription(
    alertCategorySettings.enabledAlertCategories,
    interests,
    paperDigest.cadence !== 'OFF',
  );
  const sectionView = toQuietHoursSectionView(settings.quietHours, hasEnabledAlertCategory);
  const isLocked =
    alertCategorySettings.unavailableReason !== undefined || !hasEnabledAlertCategory || settings.isSaving || alertCategorySettings.isSaving;

  return (
    <>
      <SbSwitchRow
        iconName={SETTINGS_ROW_ICONS.quietHours}
        title={QUIET_HOURS_TITLE}
        detail={sectionView.switchDetail}
        isOn={sectionView.isOn}
        isDisabled={isLocked}
        accessibilityLabel={`${QUIET_HOURS_TITLE}, ${sectionView.switchDetail}`}
        onToggled={settings.onQuietHoursToggled}
      />
      {sectionView.isOn && (
        <SbReveal>
          {/* 거부한 변경이 있으면 key 가 바뀌어 선택기를 저장값으로 다시 그림 */}
          <SbTimePickerRow
            key={`start-${settings.rejectedChangeCount}`}
            iconName={SETTINGS_ROW_ICONS.quietHoursStart}
            title={sectionView.startLabel}
            timeOfDay={settings.quietHours.startTime}
            timeLabel={sectionView.startTimeLabel}
            isDisabled={isLocked}
            accessibilityLabel={sectionView.startAccessibilityLabel}
            onTimeSelected={(timeOfDay) => settings.onTimeSelected('start', timeOfDay)}
          />
          <SbTimePickerRow
            key={`end-${settings.rejectedChangeCount}`}
            iconName={SETTINGS_ROW_ICONS.quietHoursEnd}
            title={sectionView.endLabel}
            timeOfDay={settings.quietHours.endTime}
            timeLabel={sectionView.endTimeLabel}
            isDisabled={isLocked}
            accessibilityLabel={sectionView.endAccessibilityLabel}
            onTimeSelected={(timeOfDay) => settings.onTimeSelected('end', timeOfDay)}
          />
          <SbInlineNotice message={QUIET_HOURS_EXPLANATION} />
        </SbReveal>
      )}
      {renderStatusNotice()}
    </>
  );

  function renderStatusNotice() {
    // 알림을 쓸 수 없는 이유는 알림 종류 구역이 이미 보여 줌
    if (alertCategorySettings.unavailableReason !== undefined) return null;
    if (sectionView.unavailableHint !== undefined) return <SbInlineNotice message={sectionView.unavailableHint} />;
    if (settings.isSameTimeRejected) return <SbInlineNotice message={QUIET_HOURS_SAME_TIME_MESSAGE} />;
    if (settings.saveFailure !== undefined) {
      return (
        <SbInlineErrorState
          message={settings.saveFailure.userMessage}
          errorCode={settings.saveFailure.errorCode}
          onRetry={settings.onSaveRetried}
        />
      );
    }
    return null;
  }
}
