import { router } from 'expo-router';

import { toKoreanClockTime } from '@/core/format/notification-date-formatter';
import { SbInlineErrorState, SbListRow, SbReveal, SbRowGroup, SbSectionHeader, SbSwitchRow, SbTimePickerRow } from '@/design';

import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { APP_ROUTES } from '../navigation/app-routes';
import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import { countPickedInterests, toInterestSummaryLines } from './interest-view-state';
import { useAlertInterests, useHasNoAlertInterest } from './use-alert-interests';
import { useAlertDigestSettingsEditor } from './use-alert-interest-settings';

const INTEREST_ROW_TITLE = '관심 기술';
const INTEREST_ROW_DETAIL = '고른 제품·분야·생태계 소식만 알려 드려요';
const INTEREST_PICK_ROW_TITLE = '관심 기술 고르기';

/** 더보기 관심 기술 행 (#93 시안 A①): 이름 + 설명 + 고른 수 > 요약 3줄(제품·분야·생태계). 누르면 관심 기술 화면 */
export function InterestEntrySection() {
  const catalogIndex = useTagCatalogIndex();
  const interests = useAlertInterests();
  const pickedCount = countPickedInterests(interests, catalogIndex);
  const summaryLines = toInterestSummaryLines(interests, catalogIndex);
  return (
    <SbListRow
      iconName={SETTINGS_ROW_ICONS.interests}
      title={INTEREST_ROW_TITLE}
      detail={[INTEREST_ROW_DETAIL, ...summaryLines].join('\n')}
      trailingLabel={`${pickedCount}개`}
      trailingIconName="chevron-right"
      accessibilityLabel={`${INTEREST_ROW_TITLE} ${pickedCount}개 열기, ${summaryLines.join(', ')}`}
      onPress={() => router.push(APP_ROUTES.interests)}
    />
  );
}

/**
 * 아침 요약 구역 (#93 시안 C①): 아침 요약 받기 스위치(끄면 관심 소식도 바로 받기) > (켰을 때) 받는 시각
 * 켰는데 관심 기술이 0개면 요약이 오지 않음 > 안내 문구 + 고르기 줄 (#385)
 * 악용 중·KISA 긴급은 이 설정과 상관없이 바로 알림
 */
export function DigestSettingsSection() {
  const editor = useAlertDigestSettingsEditor();
  const isDigest = editor.digest.deliveryMode === 'DIGEST';
  const timeLabel = toKoreanClockTime(editor.digest.digestTime);
  const hasNoInterest = useHasNoAlertInterest();
  const isInterestPickNeeded = isDigest && hasNoInterest;
  const digestDetail = isInterestPickNeeded
    ? `관심 기술을 고르면 ${timeLabel}에 모아서 받아요`
    : `관심 소식은 ${timeLabel}에 모아서 받아요`;
  return (
    <>
      <SbSectionHeader title="아침 요약" caption="급하지 않은 관심 소식을 하루 한 번 모아 드려요" />
      <SbRowGroup>
      <SbSwitchRow
        iconName={SETTINGS_ROW_ICONS.morningDigest}
        title="아침 요약 받기"
        detail={isDigest ? digestDetail : '관심 소식도 생기는 즉시 받아요'}
        isOn={isDigest}
        isDisabled={editor.isSaving}
        accessibilityLabel="아침 요약 받기"
        onToggled={(isOn) => editor.saveDeliveryMode(isOn ? 'DIGEST' : 'IMMEDIATE')}
      />
      {isInterestPickNeeded && (
        <SbReveal>
          <SbListRow
            iconName={SETTINGS_ROW_ICONS.interests}
            title={INTEREST_PICK_ROW_TITLE}
            trailingIconName="chevron-right"
            accessibilityLabel={INTEREST_PICK_ROW_TITLE}
            onPress={() => router.push(APP_ROUTES.interests)}
          />
        </SbReveal>
      )}
      {isDigest && (
        <SbReveal>
          <SbTimePickerRow
            iconName={SETTINGS_ROW_ICONS.deliveryTime}
            title="받는 시각"
            timeOfDay={editor.digest.digestTime}
            timeLabel={timeLabel}
            isDisabled={editor.isSaving}
            accessibilityLabel={`아침 요약 받는 시각 ${timeLabel}, 바꾸기`}
            onTimeSelected={editor.saveDigestTime}
          />
        </SbReveal>
      )}
      </SbRowGroup>
      {editor.saveFailure !== undefined && (
        <SbInlineErrorState
          message={editor.saveFailure.userMessage}
          errorCode={editor.saveFailure.errorCode}
          onRetry={editor.retrySave}
        />
      )}
    </>
  );
}
