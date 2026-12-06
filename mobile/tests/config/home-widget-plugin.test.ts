/**
 * 홈 화면 위젯 plugin (#325): 설정 원본(주소·링크·색), Android 리소스·매니페스트, iOS 설정 Swift·빌드 설정,
 * 서버 응답 계약(필드 이름), 두 플랫폼 문구 일치, iOS 확장은 켠 빌드에서만
 */
import * as fs from 'fs';
import * as path from 'path';

import { SHARED_ARTICLE_PATH_PREFIX } from '@/core/config/share-link-config';
import { NETWORK_ERROR_CODE } from '@/core/error/app-failure';

const MOBILE_ROOT = path.join(__dirname, '../..');
const readMobileFile = (relativePath: string): string => fs.readFileSync(path.join(MOBILE_ROOT, relativePath), 'utf-8');
const readRepositoryFile = (relativePath: string): string => readMobileFile(path.join('..', relativePath));

type WidgetPalette = Record<'background' | 'primaryText' | 'secondaryText' | 'countText' | 'badgeBackground' | 'badgeText', string>;
const widgetSettings = jest.requireActual<{
  ARTICLE_PATH_PREFIX: string;
  REFRESH_INTERVAL_MINUTES: number;
  SUMMARY_API_PATH: string;
  readWidgetPalette: () => { light: WidgetPalette; dark: WidgetPalette };
  toAppHomeLink: (appScheme?: string) => string;
  toArticleLinkPrefix: (appScheme?: string) => string;
  toSummaryEndpointUrl: (apiBaseUrl: string) => string;
}>('../../plugins/home-widget/widget-settings');
const androidPlugin = jest.requireActual<{
  addWidgetReceiver: (manifest: AndroidManifestShape, appPackage: string) => AndroidManifestShape;
  buildGeneratedValuesXml: (input: { summaryUrl: string; articleLinkPrefix: string; palette: WidgetPalette }) => string;
  buildNightColorsXml: (palette: WidgetPalette) => string;
  buildWidgetInfoXml: (input: { refreshIntervalMinutes: number }) => string;
}>('../../plugins/home-widget/android');
const iosPlugin = jest.requireActual<{
  buildSettingsSwift: (input: {
    summaryUrl: string;
    articleLinkPrefix: string;
    appHomeLink: string;
    palette: { light: WidgetPalette; dark: WidgetPalette };
  }) => string;
  buildTargetSettings: (input: Record<string, string | undefined>) => Record<string, string>;
  toSwiftColor: (hexColor: string) => string;
}>('../../plugins/home-widget/ios');
const withHomeWidget = jest.requireActual<
  ((config: unknown, options?: Record<string, unknown>) => { mods?: Record<string, unknown> }) & {
    resolveWidgetOptions: (options: Record<string, unknown> | undefined, environment: Record<string, string>) => { apiBaseUrl: string; isIosEnabled: boolean };
  }
>('../../plugins/home-widget');

interface AndroidManifestShape {
  manifest: { application: { receiver?: { $: Record<string, string> }[] }[] };
}

const brandColors = JSON.parse(readRepositoryFile('brand/brand-colors.json'));
const kotlinSources = fs.readdirSync(path.join(MOBILE_ROOT, 'native-widgets/android/kotlin'))
  .map((fileName) => ({ fileName, text: readMobileFile(`native-widgets/android/kotlin/${fileName}`) }));
const androidStringsXml = readMobileFile('native-widgets/android/res/values/secbrief_widget_strings.xml');
const androidLayoutXml = readMobileFile('native-widgets/android/res/layout/secbrief_widget_urgent.xml');
const swiftWidgetText = readMobileFile('native-widgets/ios/UrgentWidget.swift');
const swiftSummaryText = readMobileFile('native-widgets/ios/UrgentSummary.swift');
const kotlinClientText = readMobileFile('native-widgets/android/kotlin/UrgentSummaryClient.kt');
const serverControllerText = readRepositoryFile('server/SB-Web/src/main/java/kr/suhsaechan/secbrief/web/controller/WidgetSummaryController.java');
const serverResponseText = readRepositoryFile('server/SB-Domain-Advisory/src/main/java/kr/suhsaechan/secbrief/advisory/dto/WidgetSummaryResponse.java');

describe('설정 원본', () => {
  test('서버 주소: 기본 주소 끝 / 를 정리해 요약 경로를 붙인다', () => {
    expect(widgetSettings.toSummaryEndpointUrl('https://api.example.test/')).toBe('https://api.example.test/api/v1/widget/summary');
    expect(widgetSettings.toSummaryEndpointUrl('http://10.0.2.2:8080')).toBe('http://10.0.2.2:8080/api/v1/widget/summary');
  });

  test('요약 경로는 서버 컨트롤러 매핑과 같다', () => {
    const requestMapping = /@RequestMapping\("([^"]+)"\)/.exec(serverControllerText)?.[1];
    const getMapping = /@GetMapping\("([^"]+)"\)/.exec(serverControllerText)?.[1];
    expect(`${requestMapping}${getMapping}`).toBe(widgetSettings.SUMMARY_API_PATH);
  });

  test('기사 링크 경로는 앱 공유 링크 경로와 같고, 앱 스킴 링크를 만든다', () => {
    expect(widgetSettings.ARTICLE_PATH_PREFIX).toBe(SHARED_ARTICLE_PATH_PREFIX);
    expect(widgetSettings.toArticleLinkPrefix('secbrief')).toBe('secbrief:///a/');
    expect(widgetSettings.toAppHomeLink('secbrief')).toBe('secbrief:///');
    expect(widgetSettings.toArticleLinkPrefix(undefined)).toBe('secbrief:///a/');
  });

  test('팔레트는 브랜드 색 원본에서 읽는다 (라이트·다크)', () => {
    const palette = widgetSettings.readWidgetPalette();
    expect(palette.light.background).toBe(brandColors.background.light);
    expect(palette.dark.background).toBe(brandColors.background.dark);
    expect(palette.light.primaryText).toBe(brandColors.label.light);
    expect(palette.dark.primaryText).toBe(brandColors.label.dark);
    expect(palette.light.countText).toBe(brandColors.feature.light);
    expect(palette.dark.countText).toBe(brandColors.accent.dark);
    expect(palette.light.badgeBackground).toBe(brandColors.accent.light);
    expect(palette.dark.secondaryText).toBe(`#99${brandColors.label.dark.slice(1)}`);
  });
});

describe('Android', () => {
  const palette = widgetSettings.readWidgetPalette();

  test('위젯 정보: 갱신 주기는 설정(분)을 밀리초로, 2x2 로 시작한다', () => {
    const widgetInfoXml = androidPlugin.buildWidgetInfoXml({ refreshIntervalMinutes: widgetSettings.REFRESH_INTERVAL_MINUTES });
    expect(widgetInfoXml).toContain(`android:updatePeriodMillis="${widgetSettings.REFRESH_INTERVAL_MINUTES * 60_000}"`);
    expect(widgetInfoXml).toContain('android:targetCellWidth="2"');
    expect(widgetSettings.REFRESH_INTERVAL_MINUTES).toBeGreaterThanOrEqual(30); // Android 갱신 주기 최소 30분
  });

  test('생성 리소스: 서버 주소·링크·색 6개 (라이트는 values, 다크는 values-night)', () => {
    const valuesXml = androidPlugin.buildGeneratedValuesXml({
      summaryUrl: 'https://api.example.test/api/v1/widget/summary',
      articleLinkPrefix: 'secbrief:///a/',
      palette: palette.light,
    });
    expect(valuesXml).toContain('<string name="secbrief_widget_summary_url" translatable="false">https://api.example.test/api/v1/widget/summary</string>');
    expect(valuesXml).toContain('<string name="secbrief_widget_article_link_prefix" translatable="false">secbrief:///a/</string>');
    expect(valuesXml).toContain(`<color name="secbrief_widget_background">${brandColors.background.light}</color>`);
    const nightXml = androidPlugin.buildNightColorsXml(palette.dark);
    expect(nightXml).toContain(`<color name="secbrief_widget_background">${brandColors.background.dark}</color>`);
    expect(nightXml.match(/<color /g)).toHaveLength(6);
  });

  test('매니페스트: 수신기를 1번만 더한다 (prebuild 를 다시 해도 중복 없음)', () => {
    const manifest: AndroidManifestShape = { manifest: { application: [{}] } };
    androidPlugin.addWidgetReceiver(manifest, 'kr.example.app');
    androidPlugin.addWidgetReceiver(manifest, 'kr.example.app');
    const receivers = manifest.manifest.application[0].receiver ?? [];
    expect(receivers).toHaveLength(1);
    expect(receivers[0].$['android:name']).toBe('kr.example.app.widget.UrgentSummaryWidgetProvider');
    expect(receivers[0].$['android:exported']).toBe('false');
  });

  test('Kotlin 소스는 앱 패키지 자리표시로 시작하고, 쓰는 리소스가 모두 정의돼 있다', () => {
    const generatedXml = androidPlugin.buildGeneratedValuesXml({ summaryUrl: 'u', articleLinkPrefix: 'p', palette: palette.light });
    const definedResourceText = `${androidStringsXml}${generatedXml}${androidLayoutXml}`;
    for (const { fileName, text } of kotlinSources) {
      expect(text.startsWith('package __APP_PACKAGE__.widget')).toBe(true);
      const missing = [...text.matchAll(/R\.(string|id|layout)\.([a-z_]+)/g)]
        .filter(([, kind, name]) => {
          if (kind === 'id') return !androidLayoutXml.includes(`@+id/${name}`);
          if (kind === 'layout') return !fs.existsSync(path.join(MOBILE_ROOT, `native-widgets/android/res/layout/${name}.xml`));
          return !definedResourceText.includes(`name="${name}"`);
        })
        .map(([, kind, name]) => `${fileName} > R.${kind}.${name}`);
      expect(missing).toEqual([]);
    }
  });
});

describe('iOS', () => {
  test('색 변환: #RRGGBB, #AARRGGBB > SwiftUI Color', () => {
    expect(iosPlugin.toSwiftColor('#FFFFFF')).toBe('Color(.sRGB, red: 1.0000, green: 1.0000, blue: 1.0000, opacity: 1.0000)');
    expect(iosPlugin.toSwiftColor('#99131313')).toBe('Color(.sRGB, red: 0.0745, green: 0.0745, blue: 0.0745, opacity: 0.6000)');
  });

  test('설정 Swift: 서버 주소·링크·주기와 라이트·다크 팔레트가 들어간다', () => {
    const settingsSwift = iosPlugin.buildSettingsSwift({
      summaryUrl: 'https://api.example.test/api/v1/widget/summary',
      articleLinkPrefix: 'secbrief:///a/',
      appHomeLink: 'secbrief:///',
      palette: widgetSettings.readWidgetPalette(),
    });
    expect(settingsSwift).toContain('static let summaryUrl = "https://api.example.test/api/v1/widget/summary"');
    expect(settingsSwift).toContain('static let articleLinkPrefix = "secbrief:///a/"');
    expect(settingsSwift).toContain(`static let refreshIntervalMinutes = ${widgetSettings.REFRESH_INTERVAL_MINUTES}`);
    expect(settingsSwift).toContain('static let light = UrgentWidgetPalette(');
    expect(settingsSwift).toContain('static let dark = UrgentWidgetPalette(');
  });

  test('확장 빌드 설정: 확장 전용 번들 ID, 프로파일 이름은 있을 때만 수동 서명', () => {
    const baseInput = {
      bundleIdentifier: 'kr.example.app.UrgentWidget',
      deploymentTarget: '16.4',
      marketingVersion: '1.2.3',
      currentProjectVersion: '7',
      appleTeamId: 'TEAM123456',
    };
    const unsignedSettings = iosPlugin.buildTargetSettings(baseInput);
    expect(unsignedSettings.PRODUCT_BUNDLE_IDENTIFIER).toBe('"kr.example.app.UrgentWidget"');
    expect(unsignedSettings.DEVELOPMENT_TEAM).toBe('TEAM123456');
    expect(unsignedSettings.PROVISIONING_PROFILE_SPECIFIER).toBeUndefined();
    const signedSettings = iosPlugin.buildTargetSettings({ ...baseInput, provisioningProfileName: 'Widget Profile' });
    expect(signedSettings.CODE_SIGN_STYLE).toBe('Manual');
    expect(signedSettings.PROVISIONING_PROFILE_SPECIFIER).toBe('"Widget Profile"');
  });
});

describe('서버 응답 계약', () => {
  test.each(['urgentTodayCount', 'latestUrgent', 'id', 'title'])('필드 %s 는 서버·Android·iOS 가 같은 이름을 쓴다', (fieldName) => {
    expect(serverResponseText).toContain(fieldName === 'id' || fieldName === 'title' ? `${fieldName === 'id' ? 'Long' : 'String'} ${fieldName}` : fieldName);
    expect(kotlinClientText).toContain(`"${fieldName}"`);
    expect(swiftSummaryText).toContain(`${fieldName}`);
  });
});

describe('문구', () => {
  test('Android·iOS 가 같은 문구를 쓴다 (해요체)', () => {
    for (const phrase of ['지금은 긴급 소식이 없어요', '소식을 불러오지 못했어요', '갱신하지 못했어요 · ', ' 기준', '긴급 취약점']) {
      expect(androidStringsXml).toContain(phrase);
      expect(swiftWidgetText).toContain(phrase);
    }
  });

  test('불러오기 실패 코드는 앱 오류 화면의 네트워크 코드와 같다', () => {
    expect(androidStringsXml).toContain(`>${NETWORK_ERROR_CODE}<`);
    expect(swiftWidgetText).toContain(`"${NETWORK_ERROR_CODE}"`);
  });
});

describe('plugin 진입', () => {
  const baseConfig = (): Record<string, unknown> => ({
    scheme: 'secbrief',
    ios: { bundleIdentifier: 'kr.example.app' },
    android: { package: 'kr.example.app' },
  });

  test('iOS 확장은 기본 꺼짐, SECBRIEF_IOS_WIDGET_ENABLED=true 일 때만 켠다', () => {
    expect(withHomeWidget.resolveWidgetOptions(undefined, {}).isIosEnabled).toBe(false);
    expect(withHomeWidget.resolveWidgetOptions(undefined, { SECBRIEF_IOS_WIDGET_ENABLED: 'false' }).isIosEnabled).toBe(false);
    expect(withHomeWidget.resolveWidgetOptions(undefined, { SECBRIEF_IOS_WIDGET_ENABLED: 'true' }).isIosEnabled).toBe(true);
  });

  test('서버 주소는 앱과 같은 EXPO_PUBLIC_API_BASE_URL, 없으면 로컬 개발 서버', () => {
    expect(withHomeWidget.resolveWidgetOptions(undefined, { EXPO_PUBLIC_API_BASE_URL: 'https://api.example.test' }).apiBaseUrl)
      .toBe('https://api.example.test');
    expect(withHomeWidget.resolveWidgetOptions(undefined, {}).apiBaseUrl).toBe('http://10.0.2.2:8080');
  });

  test('꺼짐이면 iOS 수정(mods.ios)을 등록하지 않고 Android 는 항상 등록한다', () => {
    const disabled = withHomeWidget(baseConfig(), { isIosEnabled: false });
    expect(disabled.mods?.ios).toBeUndefined();
    expect(disabled.mods?.android).toBeDefined();
    const enabled = withHomeWidget(baseConfig(), { isIosEnabled: true });
    expect(enabled.mods?.ios).toBeDefined();
  });

  test('app.config.js 가 위젯 plugin 을 포함한다', () => {
    expect(readMobileFile('app.config.js')).toContain("'./plugins/home-widget'");
  });
});
