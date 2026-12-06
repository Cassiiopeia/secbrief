/* global __dirname */
// iOS 위젯 plugin: WidgetKit 확장(대상) 추가 + SwiftUI 소스·설정 Swift 파일 생성. 서명 준비가 끝난 빌드에서만 켬 (index.js 의 isIosEnabled)
const fs = require('fs');
const path = require('path');
const { withDangerousMod, withXcodeProject } = require('expo/config-plugins');

const {
  REFRESH_INTERVAL_MINUTES,
  REQUEST_TIMEOUT_SECONDS,
  readWidgetPalette,
  toAppHomeLink,
  toArticleLinkPrefix,
  toSummaryEndpointUrl,
} = require('./widget-settings');

// 원본 폴더: mobile/native-widgets/ios (Swift, Info.plist)
const IOS_SOURCE_DIRECTORY = path.resolve(__dirname, '../../native-widgets/ios');
// Xcode 대상 이름 = 폴더 이름 = 제품 이름 (SecBriefUrgentWidget.appex)
const WIDGET_TARGET_NAME = 'SecBriefUrgentWidget';
// 앱 번들 ID 뒤에 붙는 확장 번들 ID (Apple Developer 에 이 ID 와 프로파일이 필요)
const WIDGET_BUNDLE_ID_SUFFIX = 'UrgentWidget';
const GENERATED_SETTINGS_FILE_NAME = 'UrgentWidgetSettings.swift';
// 앱 본체 대상에서 배포 대상 버전을 못 읽을 때의 값
const FALLBACK_DEPLOYMENT_TARGET = '16.4';
const EMBED_PHASE_NAME = 'Embed Foundation Extensions';
const COLOR_CHANNEL_MAXIMUM = 255;

/** #RRGGBB 또는 #AARRGGBB > SwiftUI Color 식 */
function toSwiftColor(hexColor) {
  const digits = hexColor.slice(1);
  const hasAlpha = digits.length === 8;
  const alpha = hasAlpha ? parseInt(digits.slice(0, 2), 16) : COLOR_CHANNEL_MAXIMUM;
  const [red, green, blue] = (hasAlpha ? digits.slice(2) : digits).match(/../g).map((channel) => parseInt(channel, 16));
  const toUnit = (channel) => (channel / COLOR_CHANNEL_MAXIMUM).toFixed(4);
  return `Color(.sRGB, red: ${toUnit(red)}, green: ${toUnit(green)}, blue: ${toUnit(blue)}, opacity: ${toUnit(alpha)})`;
}

/** 설정 Swift 파일: 서버 주소·링크·주기 + 라이트·다크 팔레트 */
function buildSettingsSwift({ summaryUrl, articleLinkPrefix, appHomeLink, palette }) {
  const toPaletteLines = (modePalette) => [
    `background: ${toSwiftColor(modePalette.background)},`,
    `primaryText: ${toSwiftColor(modePalette.primaryText)},`,
    `secondaryText: ${toSwiftColor(modePalette.secondaryText)},`,
    `countText: ${toSwiftColor(modePalette.countText)},`,
    `badgeBackground: ${toSwiftColor(modePalette.badgeBackground)},`,
    `badgeText: ${toSwiftColor(modePalette.badgeText)}`,
  ].map((line) => `        ${line}`).join('\n');
  return [
    '// plugins/home-widget 이 생성 (손으로 고치지 않음): 서버 주소·링크는 빌드 환경, 색은 brand/brand-colors.json',
    'import SwiftUI',
    '',
    'enum UrgentWidgetSettings {',
    `    static let summaryUrl = "${summaryUrl}"`,
    `    static let articleLinkPrefix = "${articleLinkPrefix}"`,
    `    static let appHomeLink = "${appHomeLink}"`,
    `    static let refreshIntervalMinutes = ${REFRESH_INTERVAL_MINUTES}`,
    `    static let requestTimeoutSeconds = ${REQUEST_TIMEOUT_SECONDS}`,
    '}',
    '',
    'struct UrgentWidgetPalette {',
    '    let background: Color',
    '    let primaryText: Color',
    '    let secondaryText: Color',
    '    let countText: Color',
    '    let badgeBackground: Color',
    '    let badgeText: Color',
    '',
    '    static let light = UrgentWidgetPalette(',
    toPaletteLines(palette.light),
    '    )',
    '    static let dark = UrgentWidgetPalette(',
    toPaletteLines(palette.dark),
    '    )',
    '}',
    '',
  ].join('\n');
}

/** 확장 대상 빌드 설정: 앱과 같은 버전, 확장 전용 번들 ID, 팀, 수동 서명 프로파일(있을 때만) */
function buildTargetSettings({ bundleIdentifier, deploymentTarget, marketingVersion, currentProjectVersion, appleTeamId, provisioningProfileName }) {
  return {
    PRODUCT_NAME: '"$(TARGET_NAME)"',
    SWIFT_VERSION: '5.0',
    TARGETED_DEVICE_FAMILY: '"1,2"',
    INFOPLIST_FILE: `${WIDGET_TARGET_NAME}/Info.plist`,
    CURRENT_PROJECT_VERSION: `"${currentProjectVersion}"`,
    MARKETING_VERSION: `"${marketingVersion}"`,
    IPHONEOS_DEPLOYMENT_TARGET: `"${deploymentTarget}"`,
    PRODUCT_BUNDLE_IDENTIFIER: `"${bundleIdentifier}"`,
    APPLICATION_EXTENSION_API_ONLY: '"YES"',
    SKIP_INSTALL: '"YES"',
    LD_RUNPATH_SEARCH_PATHS: '"$(inherited) @executable_path/Frameworks @executable_path/../../Frameworks"',
    ...(appleTeamId ? { DEVELOPMENT_TEAM: appleTeamId } : {}),
    ...(provisioningProfileName
      ? { CODE_SIGN_STYLE: 'Manual', PROVISIONING_PROFILE_SPECIFIER: `"${provisioningProfileName}"` }
      : {}),
  };
}

function writeWidgetSources(platformProjectRoot, settingsSwift) {
  const targetDirectory = path.join(platformProjectRoot, WIDGET_TARGET_NAME);
  fs.mkdirSync(targetDirectory, { recursive: true });
  for (const fileName of fs.readdirSync(IOS_SOURCE_DIRECTORY)) {
    fs.copyFileSync(path.join(IOS_SOURCE_DIRECTORY, fileName), path.join(targetDirectory, fileName));
  }
  fs.writeFileSync(path.join(targetDirectory, GENERATED_SETTINGS_FILE_NAME), settingsSwift);
  return fs.readdirSync(targetDirectory);
}

/** 앱 본체 대상의 배포 대상 버전 (확장이 앱보다 높지 않게) */
function readMainDeploymentTarget(xcodeProject, configuredDeploymentTarget) {
  const mainTargetSetting = xcodeProject.getBuildProperty('IPHONEOS_DEPLOYMENT_TARGET', 'Release');
  return configuredDeploymentTarget ?? (mainTargetSetting ? String(mainTargetSetting).replace(/"/g, '') : FALLBACK_DEPLOYMENT_TARGET);
}

/** Xcode 프로젝트에 확장 대상 더하기: 빌드 설정 > 제품(.appex) > 대상 > 소스 단계 > 앱에 포함(Embed) 단계 > 파일 그룹 */
function addWidgetTarget(xcodeProject, { bundleIdentifier, settings, widgetFileNames }) {
  if (xcodeProject.pbxTargetByName(WIDGET_TARGET_NAME)) return;
  const mainTargetUuid = xcodeProject.getFirstTarget().uuid;

  const configurationList = xcodeProject.addXCConfigurationList(
    ['Debug', 'Release'].map((name) => ({ name, isa: 'XCBuildConfiguration', buildSettings: { ...settings } })),
    'Release',
    `Build configuration list for PBXNativeTarget "${WIDGET_TARGET_NAME}"`,
  );
  const productBasename = `${WIDGET_TARGET_NAME}.appex`;
  const productFile = xcodeProject.addProductFile(WIDGET_TARGET_NAME, {
    basename: productBasename,
    group: EMBED_PHASE_NAME,
    explicitFileType: 'wrapper.app-extension',
    settings: { ATTRIBUTES: ['RemoveHeadersOnCopy'] },
    includeInIndex: 0,
    path: productBasename,
    sourceTree: 'BUILT_PRODUCTS_DIR',
  });

  const target = {
    uuid: xcodeProject.generateUuid(),
    pbxNativeTarget: {
      isa: 'PBXNativeTarget',
      name: WIDGET_TARGET_NAME,
      productName: WIDGET_TARGET_NAME,
      productReference: productFile.fileRef,
      productType: '"com.apple.product-type.app-extension"',
      buildConfigurationList: configurationList.uuid,
      buildPhases: [],
      buildRules: [],
      dependencies: [],
    },
  };
  xcodeProject.addToPbxNativeTargetSection(target);
  xcodeProject.addToPbxProjectSection(target);
  const project = xcodeProject.pbxProjectSection()[xcodeProject.getFirstProject().uuid];
  project.attributes.TargetAttributes = project.attributes.TargetAttributes ?? {};
  project.attributes.TargetAttributes[target.uuid] = { LastSwiftMigration: 1250 };

  // 앱이 확장을 먼저 빌드하도록 의존 추가
  const objects = xcodeProject.hash.project.objects;
  objects.PBXTargetDependency = objects.PBXTargetDependency ?? {};
  objects.PBXContainerItemProxy = objects.PBXContainerItemProxy ?? {};
  xcodeProject.addTargetDependency(mainTargetUuid, [target.uuid]);

  // 확장 파일 그룹 먼저 (Xcode 왼쪽 목록): 그룹이 파일 참조를 만들어야 소스 경로가 확장 폴더 기준으로 풀림
  const { uuid: groupUuid } = xcodeProject.addPbxGroup(widgetFileNames, WIDGET_TARGET_NAME, WIDGET_TARGET_NAME);
  // 프로젝트 최상위 그룹에 붙임 (붙지 않으면 파일 경로가 확장 폴더가 아니라 ios/ 기준으로 풀림)
  xcodeProject.addToPbxGroup(groupUuid, xcodeProject.getFirstProject().firstProject.mainGroup);

  // 소스 단계: 그룹의 .swift 파일 참조를 그대로 빌드 파일로 (addBuildPhase 에 경로를 주면 프로젝트 루트 기준 참조가 따로 생김)
  const { buildPhase: sourcesPhase } = xcodeProject.addBuildPhase([], 'PBXSourcesBuildPhase', 'Sources', target.uuid, 'app_extension', '""');
  for (const { value: fileRef, comment: fileName } of xcodeProject.getPBXGroupByKey(groupUuid).children) {
    if (!fileName.endsWith('.swift')) continue;
    const buildFile = { uuid: xcodeProject.generateUuid(), fileRef, basename: fileName, group: 'Sources' };
    xcodeProject.addToPbxBuildFileSection(buildFile);
    sourcesPhase.files.push({ value: buildFile.uuid, comment: `${fileName} in Sources` });
  }
  xcodeProject.addBuildPhase([], 'PBXFrameworksBuildPhase', 'Frameworks', target.uuid, 'app_extension', '""');

  // 앱 본체에 .appex 포함 (Embed Foundation Extensions)
  xcodeProject.addBuildPhase([], 'PBXCopyFilesBuildPhase', EMBED_PHASE_NAME, mainTargetUuid, 'app_extension', '""');
  const copyPhases = objects.PBXCopyFilesBuildPhase;
  const embedPhaseUuid = xcodeProject.pbxNativeTargetSection()[mainTargetUuid].buildPhases
    .map((phase) => phase.value)
    .find((phaseUuid) => copyPhases[phaseUuid]?.name === `"${EMBED_PHASE_NAME}"` || copyPhases[phaseUuid]?.name === EMBED_PHASE_NAME);
  copyPhases[embedPhaseUuid].files.push({ value: productFile.uuid, comment: `${productBasename} in ${EMBED_PHASE_NAME}` });
  xcodeProject.addToPbxBuildFileSection(productFile);

  return bundleIdentifier;
}

/** iOS 위젯 plugin 진입: Swift 소스 쓰기 + Xcode 대상 추가 */
function withIosHomeWidget(config, { apiBaseUrl, appScheme }) {
  const appBundleIdentifier = config.ios?.bundleIdentifier;
  if (!appBundleIdentifier) throw new Error('home-widget: app.json 의 ios.bundleIdentifier 가 필요해요');
  const bundleIdentifier = `${appBundleIdentifier}.${WIDGET_BUNDLE_ID_SUFFIX}`;
  const settingsSwift = buildSettingsSwift({
    summaryUrl: toSummaryEndpointUrl(apiBaseUrl),
    articleLinkPrefix: toArticleLinkPrefix(appScheme),
    appHomeLink: toAppHomeLink(appScheme),
    palette: readWidgetPalette(),
  });

  let widgetFileNames = [];
  const configWithSources = withDangerousMod(config, [
    'ios',
    (modConfig) => {
      widgetFileNames = writeWidgetSources(modConfig.modRequest.platformProjectRoot, settingsSwift);
      return modConfig;
    },
  ]);
  return withXcodeProject(configWithSources, (modConfig) => {
    const xcodeProject = modConfig.modResults;
    const settings = buildTargetSettings({
      bundleIdentifier,
      deploymentTarget: readMainDeploymentTarget(xcodeProject, modConfig.ios?.deploymentTarget),
      marketingVersion: modConfig.ios?.version ?? modConfig.version ?? '1.0',
      currentProjectVersion: modConfig.ios?.buildNumber ?? '1',
      appleTeamId: modConfig.ios?.appleTeamId,
      provisioningProfileName: process.env.IOS_WIDGET_PROVISIONING_PROFILE_NAME,
    });
    addWidgetTarget(xcodeProject, { bundleIdentifier, settings, widgetFileNames });
    return modConfig;
  });
}

module.exports = {
  WIDGET_TARGET_NAME,
  buildSettingsSwift,
  buildTargetSettings,
  toSwiftColor,
  withIosHomeWidget,
};
