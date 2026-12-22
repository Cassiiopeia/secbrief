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

type PluginEntry = string | [string, Record<string, unknown>];
interface DynamicExpoConfig {
  plugins: PluginEntry[];
}
const toDynamicExpoConfig = jest.requireActual<(input: { config: unknown }) => DynamicExpoConfig>('../../app.config.js');
const staticExpoConfig = JSON.parse(fs.readFileSync(path.join(MOBILE_ROOT, 'app.json'), 'utf-8')).expo;
const readWorkflow = (fileName: string): string => fs.readFileSync(path.join(MOBILE_ROOT, '../.github/workflows', fileName), 'utf-8');

const keepRulesText = fs.readFileSync(KEEP_RULES_FILE_PATH, 'utf-8');

test('app.config.js 가 keep 규칙 원본을 expo-build-properties extraProguardRules 로 넣는다', () => {
  const plugins = toDynamicExpoConfig({ config: structuredClone(staticExpoConfig) }).plugins;
  const buildPropertiesPlugin = plugins.find((plugin) => Array.isArray(plugin) && plugin[0] === BUILD_PROPERTIES_PLUGIN_NAME) as
    | [string, { android?: { extraProguardRules?: string } }]
    | undefined;
  expect(buildPropertiesPlugin?.[1].android?.extraProguardRules).toBe(keepRulesText);
});

test('PR CI 도 릴리스 APK 를 만들어 실행 확인을 거친다', () => {
  expect(readWorkflow('PROJECT-REACT-NATIVE-EXPO-CI.yaml')).toContain(`uses: ${RELEASE_SMOKE_WORKFLOW_PATH}`);
});
