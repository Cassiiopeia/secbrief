import { router } from 'expo-router';
import { Linking } from 'react-native';

import { appInfo, toAppVersionLabel } from '@/core/config/app-info';
import { supportLinks, toContactMailUrl } from '@/core/config/support-links';
import { SbListRow, SbRowGroup, SbSectionHeader } from '@/design';

import { AccountSettingsSection } from '../account/account-settings-section';
import { useAdReadiness } from '../ads/ad-readiness-store';
import { showAdPrivacyOptions } from '../ads/ad-sdk';
import { openOriginalArticle } from '../articles/open-original-article';
import { openFeedbackScreen } from '../feedback/feedback-launch';
import { DigestSettingsSection, InterestEntrySection } from '../interests/interest-settings-section';
import { APP_ROUTES } from '../navigation/app-routes';
import { AlertCategorySettingsSection } from '../notifications/alert-category-settings-section';
import { QuietHoursSettingsSection } from '../notifications/quiet-hours-settings-section';
import { PaperDigestSettingsSection } from '../papers/paper-digest-settings-section';
import { SETTINGS_ROW_ICONS } from './settings-row-icons';
import { toSourceStatusSummaryView } from './settings-view-state';
import { useCollectSourceStatuses } from './use-collect-source-statuses';

const OPEN_ICON_NAME = 'open-in-new';
const NEXT_ICON_NAME = 'chevron-right';

/** 메일로 문의: 메일 앱이 없으면 지원 페이지 (주소는 행에 늘 보임) */
async function openContactMail() {
  const contactMailUrl = toContactMailUrl(appInfo.version);
  const canOpenMail = await Linking.canOpenURL(contactMailUrl).catch(() => false);
  if (canOpenMail) {
    await Linking.openURL(contactMailUrl);
    return;
  }
  await openOriginalArticle(supportLinks.supportPageUrl);
}

/**
 * 설정 내용 (머리 없이): 알림 > 문의 > 앱 정보 > 계정(로그인 상태만, #241)
 */
export function SettingsSections() {
  return (
    <>
      <SbSectionHeader title="알림" />
      <SbRowGroup>
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.notificationInbox}
      title="알림함"
        detail="받은 알림과 공지사항을 모아 봐요"
        trailingIconName={NEXT_ICON_NAME}
        accessibilityLabel="알림함 열기, 받은 알림과 공지사항을 모아 봐요"
        onPress={() => router.push(APP_ROUTES.notifications)}
      />
      <InterestEntrySection />
      </SbRowGroup>
      <SbSectionHeader title="관심 기술과 상관없이 받기" />
      <AlertCategorySettingsSection />
      <DigestSettingsSection />
      <PaperDigestSettingsSection />
      <SbSectionHeader title="방해 금지" />
      <SbRowGroup>
        <QuietHoursSettingsSection />
      </SbRowGroup>
      <SettingsContactSection />
      <SettingsAppInfoSection />
      <AccountSettingsSection />
    </>
  );
}

/** 문의 구역: 앱 안 의견 보내기(#149), 메일로 문의, 지원 페이지 */
function SettingsContactSection() {
  return (
    <>
      <SbSectionHeader title="문의" />
      <SbRowGroup>
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.feedback}
      title="의견 보내기·버그 제보"
        detail="사진과 진단 정보를 함께 보낼 수 있어요"
        trailingIconName={NEXT_ICON_NAME}
        accessibilityLabel="의견 보내기·버그 제보 열기, 사진과 진단 정보를 함께 보낼 수 있어요"
        onPress={openFeedbackScreen}
      />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.contactMail}
      title="메일로 문의하기"
        detail={supportLinks.contactEmail}
        trailingIconName="mail-outline"
        accessibilityLabel={`메일로 문의하기, ${supportLinks.contactEmail}`}
        onPress={openContactMail}
      />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.supportPage}
      title="지원 페이지"
        trailingIconName={OPEN_ICON_NAME}
        accessibilityLabel="지원 페이지 열기"
        onPress={() => openOriginalArticle(supportLinks.supportPageUrl)}
      />
      </SbRowGroup>
    </>
  );
}

/** 앱 정보 구역: 버전·빌드 > 개인정보처리방침 > 이용약관 > (광고 개인정보 설정) > 수집 출처(요약, 누르면 출처별 화면) > AI 번역 안내 */
function SettingsAppInfoSection() {
  const versionLabel = toAppVersionLabel(appInfo.version, appInfo.buildNumber);
  return (
    <>
      <SbSectionHeader title="앱 정보" />
      <SbRowGroup>
      <SbListRow iconName={SETTINGS_ROW_ICONS.appVersion} title="버전" trailingLabel={versionLabel} accessibilityLabel={`앱 버전 ${versionLabel}`} />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.privacyPolicy}
      title="개인정보처리방침"
        trailingIconName={OPEN_ICON_NAME}
        accessibilityLabel="개인정보처리방침 열기"
        onPress={() => openOriginalArticle(supportLinks.privacyPolicyUrl)}
      />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.termsOfService}
      title="이용약관"
        trailingIconName={OPEN_ICON_NAME}
        accessibilityLabel="이용약관 열기"
        onPress={() => openOriginalArticle(supportLinks.termsUrl)}
      />
      <AdPrivacyOptionsRow />
      <CollectSourceSummaryRow />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.aiTranslation}
      title="해외 소식 제목은 AI가 번역해요"
        detail="원문 제목을 함께 보여 드려요. 정확한 내용은 원문에서 확인해 주세요."
        accessibilityLabel="해외 소식 제목은 AI가 번역해요. 원문 제목을 함께 보여 드려요. 정확한 내용은 원문에서 확인해 주세요."
      />
      </SbRowGroup>
    </>
  );
}

/** 수집 출처 요약 행: 확인 중 / 못 불러옴 / N곳 모두 정상 · N곳 중 M곳 지연. 상태와 상관없이 출처 화면을 엶 */
function CollectSourceSummaryRow() {
  const sourceStatusesQuery = useCollectSourceStatuses();
  const summaryDetail = sourceStatusesQuery.isPending
    ? '상태를 확인하고 있어요'
    : sourceStatusesQuery.isError
      ? '상태를 불러오지 못했어요'
      : toSourceStatusSummaryView(sourceStatusesQuery.data).detail;
  return (
    <SbListRow
      iconName={SETTINGS_ROW_ICONS.collectSources}
      title="수집 출처"
      detail={summaryDetail}
      trailingIconName={NEXT_ICON_NAME}
      accessibilityLabel={`수집 출처 열기, ${summaryDetail}`}
      onPress={() => router.push(APP_ROUTES.collectSources)}
    />
  );
}

/** 광고 개인정보 설정 행 (#231): Google 동의가 바꿀 수 있게 하라고 한 지역(EEA·영국·미국 일부 주)에서만 보임 */
function AdPrivacyOptionsRow() {
  const { isPrivacyOptionsRequired } = useAdReadiness();
  if (!isPrivacyOptionsRequired) return null;
  return (
    <SbListRow
      iconName={SETTINGS_ROW_ICONS.adPrivacy}
      title="광고 개인정보 설정"
      trailingIconName={NEXT_ICON_NAME}
      accessibilityLabel="광고 개인정보 설정 열기"
      onPress={() => void showAdPrivacyOptions().catch((error: unknown) => console.warn('[ads] privacy options failed', error))}
    />
  );
}
