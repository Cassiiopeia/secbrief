/* global __dirname */
// Android 위젯 plugin: Kotlin 소스·리소스를 생성된 android/ 로 복사 + 설정값 리소스 생성 + 매니페스트 수신기 등록
const fs = require('fs');
const path = require('path');
const { withAndroidManifest, withDangerousMod } = require('expo/config-plugins');

const {
  REFRESH_INTERVAL_MINUTES,
  readWidgetPalette,
  toArticleLinkPrefix,
  toSummaryEndpointUrl,
} = require('./widget-settings');

// 원본 폴더: mobile/native-widgets/android (kotlin/, res/)
const ANDROID_SOURCE_DIRECTORY = path.resolve(__dirname, '../../native-widgets/android');
// Kotlin 템플릿의 앱 패키지 자리표시 (package·R import 에 들어감)
const APP_PACKAGE_PLACEHOLDER = '__APP_PACKAGE__';
const WIDGET_PROVIDER_CLASS_NAME = 'UrgentSummaryWidgetProvider';
const WIDGET_INFO_RESOURCE_NAME = 'secbrief_widget_urgent_info';
const MILLISECONDS_PER_MINUTE = 60_000;
const APPWIDGET_UPDATE_ACTION = 'android.appwidget.action.APPWIDGET_UPDATE';
const APPWIDGET_PROVIDER_METADATA_NAME = 'android.appwidget.provider';

/** 설정값 리소스 (values): 서버 요약 주소, 기사 링크 앞부분, 라이트 색 */
function buildGeneratedValuesXml({ summaryUrl, articleLinkPrefix, palette }) {
  return [
    '<?xml version="1.0" encoding="utf-8"?>',
    '<!-- plugins/home-widget 이 생성 (손으로 고치지 않음): 서버 주소·링크는 빌드 환경, 색은 brand/brand-colors.json -->',
    '<resources>',
    `    <string name="secbrief_widget_summary_url" translatable="false">${summaryUrl}</string>`,
    `    <string name="secbrief_widget_article_link_prefix" translatable="false">${articleLinkPrefix}</string>`,
    ...toColorLines(palette),
    '</resources>',
    '',
  ].join('\n');
}

/** 다크 색 리소스 (values-night) */
function buildNightColorsXml(darkPalette) {
  return [
    '<?xml version="1.0" encoding="utf-8"?>',
    '<!-- plugins/home-widget 이 생성 (손으로 고치지 않음): 다크 색 -->',
    '<resources>',
    ...toColorLines(darkPalette),
    '</resources>',
    '',
  ].join('\n');
}

function toColorLines(palette) {
  return [
    ['secbrief_widget_background', palette.background],
    ['secbrief_widget_primary_text', palette.primaryText],
    ['secbrief_widget_secondary_text', palette.secondaryText],
    ['secbrief_widget_count_text', palette.countText],
    ['secbrief_widget_badge_background', palette.badgeBackground],
    ['secbrief_widget_badge_text', palette.badgeText],
  ].map(([name, color]) => `    <color name="${name}">${color}</color>`);
}

/** 위젯 정보 (xml/): 크기 2x2 시작·가로세로 조절, 갱신 주기, 첫 화면 레이아웃 */
function buildWidgetInfoXml({ refreshIntervalMinutes }) {
  return [
    '<?xml version="1.0" encoding="utf-8"?>',
    '<!-- plugins/home-widget 이 생성 (손으로 고치지 않음) -->',
    '<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"',
    '    android:minWidth="110dp"',
    '    android:minHeight="110dp"',
    '    android:minResizeWidth="110dp"',
    '    android:minResizeHeight="110dp"',
    '    android:targetCellWidth="2"',
    '    android:targetCellHeight="2"',
    '    android:resizeMode="horizontal|vertical"',
    `    android:updatePeriodMillis="${refreshIntervalMinutes * MILLISECONDS_PER_MINUTE}"`,
    '    android:widgetCategory="home_screen"',
    '    android:initialLayout="@layout/secbrief_widget_urgent"',
    '    android:previewLayout="@layout/secbrief_widget_urgent"',
    '    android:description="@string/secbrief_widget_description" />',
    '',
  ].join('\n');
}

/** 매니페스트 application 에 위젯 수신기 더하기 (이미 있으면 그대로) */
function addWidgetReceiver(androidManifest, appPackage) {
  const application = androidManifest.manifest.application[0];
  const receiverName = `${appPackage}.widget.${WIDGET_PROVIDER_CLASS_NAME}`;
  application.receiver = application.receiver ?? [];
  if (application.receiver.some((receiver) => receiver.$['android:name'] === receiverName)) return androidManifest;
  application.receiver.push({
    $: {
      'android:name': receiverName,
      'android:exported': 'false',
      'android:label': '@string/secbrief_widget_name',
    },
    'intent-filter': [{ action: [{ $: { 'android:name': APPWIDGET_UPDATE_ACTION } }] }],
    'meta-data': [
      { $: { 'android:name': APPWIDGET_PROVIDER_METADATA_NAME, 'android:resource': `@xml/${WIDGET_INFO_RESOURCE_NAME}` } },
    ],
  });
  return androidManifest;
}

function writeTextFile(filePath, text) {
  fs.mkdirSync(path.dirname(filePath), { recursive: true });
  fs.writeFileSync(filePath, text);
}

function copyDirectory(sourceDirectory, targetDirectory, transformText = (text) => text) {
  for (const entry of fs.readdirSync(sourceDirectory, { withFileTypes: true })) {
    const sourcePath = path.join(sourceDirectory, entry.name);
    const targetPath = path.join(targetDirectory, entry.name);
    if (entry.isDirectory()) {
      copyDirectory(sourcePath, targetPath, transformText);
    } else {
      writeTextFile(targetPath, transformText(fs.readFileSync(sourcePath, 'utf8')));
    }
  }
}

/** Kotlin·리소스 복사 + 생성 리소스 쓰기 (prebuild 마다 다시 만들어 항상 원본과 같음) */
function withWidgetFiles(config, { summaryUrl, articleLinkPrefix }) {
  return withDangerousMod(config, [
    'android',
    (modConfig) => {
      const appPackage = modConfig.android?.package;
      if (!appPackage) throw new Error('home-widget: app.json 의 android.package 가 필요해요');
      const mainDirectory = path.join(modConfig.modRequest.platformProjectRoot, 'app/src/main');
      const palette = readWidgetPalette();

      const kotlinDirectory = path.join(mainDirectory, 'java', ...appPackage.split('.'), 'widget');
      copyDirectory(path.join(ANDROID_SOURCE_DIRECTORY, 'kotlin'), kotlinDirectory,
        (text) => text.split(APP_PACKAGE_PLACEHOLDER).join(appPackage));
      copyDirectory(path.join(ANDROID_SOURCE_DIRECTORY, 'res'), path.join(mainDirectory, 'res'));

      writeTextFile(path.join(mainDirectory, 'res/values/secbrief_widget_generated.xml'),
        buildGeneratedValuesXml({ summaryUrl, articleLinkPrefix, palette: palette.light }));
      writeTextFile(path.join(mainDirectory, 'res/values-night/secbrief_widget_generated.xml'),
        buildNightColorsXml(palette.dark));
      writeTextFile(path.join(mainDirectory, `res/xml/${WIDGET_INFO_RESOURCE_NAME}.xml`),
        buildWidgetInfoXml({ refreshIntervalMinutes: REFRESH_INTERVAL_MINUTES }));
      return modConfig;
    },
  ]);
}

/** Android 위젯 plugin 진입: 파일 복사·생성 + 매니페스트 수신기 */
function withAndroidHomeWidget(config, { apiBaseUrl, appScheme }) {
  const configWithFiles = withWidgetFiles(config, {
    summaryUrl: toSummaryEndpointUrl(apiBaseUrl),
    articleLinkPrefix: toArticleLinkPrefix(appScheme),
  });
  return withAndroidManifest(configWithFiles, (modConfig) => {
    addWidgetReceiver(modConfig.modResults, modConfig.android?.package);
    return modConfig;
  });
}

module.exports = {
  addWidgetReceiver,
  buildGeneratedValuesXml,
  buildNightColorsXml,
  buildWidgetInfoXml,
  withAndroidHomeWidget,
};
