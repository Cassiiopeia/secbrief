import type { SwitchableAlertCategory } from '@/data/models/alert-category';
import type { SbRowIconName } from '@/design';

/**
 * 설정 성격 화면의 줄 앞 아이콘 단일 원본 (선 아이콘). 뜻이 같은 줄은 같은 값을 씀
 * 알림 종류는 알림함 타일(ALERT_CATEGORY_TEXTS.icon)과 같은 모양의 선 아이콘
 */
export const SETTINGS_ROW_ICONS = {
  // 알림
  notificationInbox: 'bell-outline',
  interests: 'target',
  interestAlert: 'bell-ring-outline',
  interestNews: 'newspaper-variant-outline',
  devicePermission: 'cellphone-cog',
  morningDigest: 'weather-sunny',
  deliveryTime: 'clock-outline',
  paperDigest: 'book-open-page-variant-outline',
  quietHours: 'bell-sleep-outline',
  quietHoursStart: 'clock-start',
  quietHoursEnd: 'clock-end',
  // 문의
  feedback: 'message-alert-outline',
  contactMail: 'email-outline',
  supportPage: 'help-circle-outline',
  diagnostics: 'clipboard-pulse-outline',
  diagnosticsPreview: 'text-box-search-outline',
  // 앱 정보
  appVersion: 'information-outline',
  privacyPolicy: 'shield-lock-outline',
  termsOfService: 'file-document-outline',
  adPrivacy: 'shield-account-outline',
  collectSources: 'rss',
  aiTranslation: 'translate',
  // 계정
  signOut: 'logout',
  deleteAccount: 'account-remove-outline',
  savedArticles: 'bookmark-outline',
  likedArticles: 'thumb-up-outline',
  followedStories: 'eye-outline',
  otherRecords: 'dots-horizontal',
} as const satisfies Record<string, SbRowIconName>;

export const ALERT_CATEGORY_ROW_ICONS = {
  KEV: 'fire',
  KISA_URGENT: 'bullhorn-outline',
  CRITICAL_CVE: 'alert-outline',
} as const satisfies Record<SwitchableAlertCategory, SbRowIconName>;
