import { router, useLocalSearchParams } from 'expo-router';
import { StyleSheet, View } from 'react-native';

import type { InterestTag } from '@/data/models/alert-interest';
import { type SbColors, SbListRow, SbSwitchRow, SbText, sbSpacing, useSbStyles, useSbTheme } from '@/design';

import { openInterestTagArticles } from '../browse/open-tag-articles';
import { useNewArticleCounts } from '../catalog/use-new-article-counts';
import { APP_ROUTES } from '../navigation/app-routes';
import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import { toTagNewCount } from '../vulnerability/vulnerability-chip-view';
import { INTEREST_TAG_ALERT_SCOPES, INTEREST_TAG_KIND_LABELS } from './interest-subscription-texts';
import { type InterestTagSheetParameters, toInterestTagFromSheetParameters } from './open-interest-tag-sheet';
import { useInterestSubscription } from './use-interest-subscription';

/**
 * 분야·생태계 알림 받기 시트 (#128 시안 c, "+N" 칩 길게 누르기): 이름 · 종류 · 오늘 새 N건 > 알림 받기 스위치 > 소식 보기 > 관심 기술 모두 보기
 * 숨은 지름길이라 늘 보이는 알약과 같은 상태(관심 기술 캐시)를 씀. 모르는 태그면 닫기만
 */
export function InterestTagSheetScreen() {
  const parameters = useLocalSearchParams<InterestTagSheetParameters>();
  const tag = toInterestTagFromSheetParameters(parameters);
  return tag === undefined ? null : <InterestTagSheetContent tag={tag} />;
}

function InterestTagSheetContent({ tag }: { tag: InterestTag }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const subscription = useInterestSubscription(tag);
  const newCount = toTagNewCount(tag, useNewArticleCounts().data);
  const kindLabel = INTEREST_TAG_KIND_LABELS[tag.kind];
  // 다른 화면으로 갈 때는 시트를 닫고 이동
  const navigateAfterClosing = (navigate: () => void) => {
    router.back();
    navigate();
  };
  return (
    <View style={styles.sheet}>
      <View style={styles.heading} accessibilityRole="header">
        <SbText variant="headline" color={colors.label}>
          {subscription.tagName}
        </SbText>
        <SbText variant="caption" color={colors.tertiaryLabel}>
          {newCount === undefined ? kindLabel : `${kindLabel} · 새 소식 ${newCount}건`}
        </SbText>
      </View>
      {subscription.isAvailable && (
        <SbSwitchRow
          iconName={SETTINGS_ROW_ICONS.interestAlert}
          title={`이 ${kindLabel} 알림 받기`}
          detail={INTEREST_TAG_ALERT_SCOPES[tag.kind]}
          isOn={subscription.isSubscribed}
          accessibilityLabel={`${subscription.tagName} 알림 받기`}
          onToggled={subscription.toggle}
        />
      )}
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.interestNews}
        title={`이 ${kindLabel} 소식 보기`}
        trailingIconName="chevron-right"
        accessibilityLabel={`${subscription.tagName} 소식 보기`}
        onPress={() => navigateAfterClosing(() => openInterestTagArticles(tag))}
      />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.interests}
        title="관심 기술 모두 보기"
        trailingIconName="chevron-right"
        accessibilityLabel="관심 기술 모두 보기"
        onPress={() => navigateAfterClosing(() => router.push(APP_ROUTES.interests))}
      />
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    sheet: { paddingTop: sbSpacing.large, paddingBottom: sbSpacing.extraLarge, backgroundColor: colors.background },
    heading: { gap: sbSpacing.extraSmall, paddingHorizontal: sbSpacing.pageHorizontal, paddingBottom: sbSpacing.small },
  });
