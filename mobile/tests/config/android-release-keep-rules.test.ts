/**
 * Android 릴리스 R8 keep 규칙 (#270): 규칙 원본 내용 > app.config.js 연결 > 업로드 전 실행 확인 단계 연결
 * 규칙이 빠지면 R8 이 WorkDatabase_Impl 생성자를 지워 릴리스 빌드가 시작 즉시 종료됨
 */
import * as fs from 'fs';
import * as path from 'path';

const MOBILE_ROOT = path.join(__dirname, '../..');
const KEEP_RULES_FILE_PATH = path.join(MOBILE_ROOT, 'android-release/proguard-keep-rules.pro');
const BUILD_PROPERTIES_PLUGIN_NAME = 'expo-build-properties';
const RELEASE_SMOKE_WORKFLOW_PATH = './.github/workflows/PROJECT-REACT-NATIVE-EXPO-ANDROID-RELEASE-SMOKE.yaml';

// 리플렉션 newInstance 로 만드는 클래스의 생성자 keep 2개
const REQUIRED_KEEP_RULES = [
  '-keep class * extends androidx.room.RoomDatabase { <init>(); }',
  '-keep class * extends androidx.work.InputMerger { <init>(); }',
];

type PluginEntry = string | [string, Record<string, unknown>];
interface DynamicExpoConfig {
  plugins: PluginEntry[];
}
const toDynamicExpoConfig = jest.requireActual<(input: { config: unknown }) => DynamicExpoConfig>('../../app.config.js');
const staticExpoConfig = JSON.parse(fs.readFileSync(path.join(MOBILE_ROOT, 'app.json'), 'utf-8')).expo;
const readWorkflow = (fileName: string): string => fs.readFileSync(path.join(MOBILE_ROOT, '../.github/workflows', fileName), 'utf-8');

const keepRulesText = fs.readFileSync(KEEP_RULES_FILE_PATH, 'utf-8');

test.each(REQUIRED_KEEP_RULES)('keep 규칙 원본에 %s 가 있다', (keepRule) => {
  expect(keepRulesText).toContain(keepRule);
});

test('app.config.js 가 keep 규칙 원본을 expo-build-properties extraProguardRules 로 넣는다', () => {
  const plugins = toDynamicExpoConfig({ config: structuredClone(staticExpoConfig) }).plugins;
  const buildPropertiesPlugin = plugins.find((plugin) => Array.isArray(plugin) && plugin[0] === BUILD_PROPERTIES_PLUGIN_NAME) as
    | [string, { android?: { extraProguardRules?: string } }]
    | undefined;
  expect(buildPropertiesPlugin?.[1].android?.extraProguardRules).toBe(keepRulesText);
});

test('expo-build-properties 는 app.config.js 한 곳에서만 넣는다 (app.json 에 따로 두면 규칙이 덮임)', () => {
  const staticPluginNames = (staticExpoConfig.plugins as PluginEntry[]).map((plugin) => (Array.isArray(plugin) ? plugin[0] : plugin));
  expect(staticPluginNames).not.toContain(BUILD_PROPERTIES_PLUGIN_NAME);
});

test.each([
  ['PROJECT-REACT-NATIVE-EXPO-ANDROID-PLAYSTORE-CICD.yaml', 'deploy-playstore'],
  ['PROJECT-REACT-NATIVE-EXPO-ANDROID-TEST-APK.yaml', 'distribute-firebase'],
])('%s 의 업로드 잡(%s)은 릴리스 실행 확인을 통과해야 돈다', (fileName, uploadJobName) => {
  const workflowText = readWorkflow(fileName);
  expect(workflowText).toContain(`uses: ${RELEASE_SMOKE_WORKFLOW_PATH}`);
  const uploadJobText = workflowText.slice(workflowText.indexOf(`  ${uploadJobName}:`));
  expect(uploadJobText).toMatch(/needs: \[[^\]]*release-smoke[^\]]*\]/);
});

test('PR CI 도 릴리스 APK 를 만들어 실행 확인을 거친다', () => {
  expect(readWorkflow('PROJECT-REACT-NATIVE-EXPO-CI.yaml')).toContain(`uses: ${RELEASE_SMOKE_WORKFLOW_PATH}`);
});
