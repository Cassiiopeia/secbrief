/**
 * 광고 경로 확인 빌드 (#231): 플래그 원본 > 스토어·테스터 빌드에서 금지 > PR CI 연결 > 로그 문구가 확인 스크립트와 같음
 * 플래그가 업로드 빌드에 들어가면 서버 스위치를 무시하고 테스트 광고가 사용자에게 나감
 */
import * as fs from 'fs';
import * as path from 'path';

import { AD_SMOKE_LOG_MARKERS, isAdSmokeBuild } from '@/core/config/ad-config';

const MOBILE_ROOT = path.join(__dirname, '../..');
const GITHUB_ROOT = path.join(MOBILE_ROOT, '../.github');
const FLAG_ENVIRONMENT_NAME = 'EXPO_PUBLIC_IS_AD_SMOKE_BUILD';
const PRODUCTION_API_BASE_URL = 'https://api.secbrief.suhsaechan.kr';

const CI_WORKFLOW = 'PROJECT-REACT-NATIVE-EXPO-CI.yaml';
const ANDROID_SMOKE_WORKFLOW = 'PROJECT-REACT-NATIVE-EXPO-ANDROID-RELEASE-SMOKE.yaml';
const IOS_SMOKE_WORKFLOW = 'PROJECT-REACT-NATIVE-EXPO-IOS-RELEASE-SMOKE.yaml';
// 광고 확인을 다뤄도 되는 워크플로 (업로드·배포 단계 없음)
const AD_SMOKE_WORKFLOWS = [CI_WORKFLOW, ANDROID_SMOKE_WORKFLOW, IOS_SMOKE_WORKFLOW];

const readText = (filePath: string): string => fs.readFileSync(filePath, 'utf-8');
const readWorkflow = (fileName: string): string => readText(path.join(GITHUB_ROOT, 'workflows', fileName));
const otherWorkflows = fs.readdirSync(path.join(GITHUB_ROOT, 'workflows')).filter((fileName) => !AD_SMOKE_WORKFLOWS.includes(fileName));

test('스토어 업로드·테스트 배포 워크플로가 검사 대상에 들어 있다', () => {
  expect(otherWorkflows).toEqual(
    expect.arrayContaining([
      'PROJECT-REACT-NATIVE-EXPO-ANDROID-PLAYSTORE-CICD.yaml',
      'PROJECT-REACT-NATIVE-EXPO-ANDROID-TEST-APK.yaml',
      'PROJECT-REACT-NATIVE-EXPO-IOS-TESTFLIGHT.yaml',
    ]),
  );
});

test.each(otherWorkflows)('%s 는 광고 확인 플래그를 쓰지 않는다', (fileName) => {
  expect(readWorkflow(fileName)).not.toMatch(new RegExp(`${FLAG_ENVIRONMENT_NAME}|is_ad_smoke`));
});

test.each(['app.json', 'app.config.js', 'package.json', 'ios-release/fastlane/Fastfile'])('빌드 설정 %s 에 광고 확인 플래그가 없다', (fileName) => {
  expect(readText(path.join(MOBILE_ROOT, fileName))).not.toContain(FLAG_ENVIRONMENT_NAME);
});

test('iOS 공통 실행 확인은 입력(기본 false)이 켜진 때만 플래그를 넣는다', () => {
  const workflowText = readWorkflow(IOS_SMOKE_WORKFLOW);
  expect(workflowText).toMatch(/is_ad_smoke_build:\n(.*\n){2}\s+default: false/);
  expect(workflowText).toMatch(new RegExp(`if: inputs\\.is_ad_smoke_build\\n\\s+run: \\|\\n\\s+\\{\\n\\s+echo "${FLAG_ENVIRONMENT_NAME}=true"`));
  expect(workflowText.split(`${FLAG_ENVIRONMENT_NAME}=`)).toHaveLength(2);
  expect(workflowText).toContain(`AD_SMOKE_API_BASE_URL: "${PRODUCTION_API_BASE_URL}"`);
});

test('PR CI 는 운영 API 를 쓰는 광고 확인 빌드를 Android·iOS 에서 실행한다', () => {
  const workflowText = readWorkflow(CI_WORKFLOW);
  const adBuildJobText = workflowText.slice(workflowText.indexOf('  build-ad-smoke-apk:'));
  expect(adBuildJobText).toContain(`${FLAG_ENVIRONMENT_NAME}: "true"`);
  expect(adBuildJobText).toContain(`EXPO_PUBLIC_API_BASE_URL: "${PRODUCTION_API_BASE_URL}"`);
  expect(adBuildJobText).toContain('is_ad_smoke: true');
  expect(adBuildJobText).toContain('is_ad_smoke_build: true');
  // 광고 확인이 아닌 빌드 잡에는 플래그 없음
  expect(workflowText.slice(0, workflowText.indexOf('  build-ad-smoke-apk:'))).not.toContain(`${FLAG_ENVIRONMENT_NAME}:`);
});

test('플래그가 없으면 일반 빌드', () => {
  expect(isAdSmokeBuild).toBe(false);
});

test.each(['android_ad_smoke_launch.sh', 'ios_ad_smoke_launch.sh'])('%s 의 로그 문구는 앱의 AD_SMOKE_LOG_MARKERS 에 있다', (fileName) => {
  const scriptMarkers = [...readText(path.join(GITHUB_ROOT, 'scripts', fileName)).matchAll(/^MARKER_[A-Z_]+="(.+)"$/gm)].map((match) => match[1]);
  expect(scriptMarkers).toContain(AD_SMOKE_LOG_MARKERS.nativeAdShown);
  expect(scriptMarkers.filter((marker) => !(Object.values(AD_SMOKE_LOG_MARKERS) as string[]).includes(marker))).toEqual([]);
});
