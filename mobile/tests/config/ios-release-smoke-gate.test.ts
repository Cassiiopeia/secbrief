/**
 * iOS 릴리스 실행 확인 연결 (#268): TestFlight 업로드 게이트 > PR CI
 * 빠지면 시작 시 크래시하는 빌드가 그대로 TestFlight 에 올라감
 */
import * as fs from 'fs';
import * as path from 'path';

const IOS_SMOKE_WORKFLOW_PATH = './.github/workflows/PROJECT-REACT-NATIVE-EXPO-IOS-RELEASE-SMOKE.yaml';
const readWorkflow = (fileName: string): string => fs.readFileSync(path.join(__dirname, '../../../.github/workflows', fileName), 'utf-8');

test('TestFlight 업로드 잡은 iOS 릴리스 실행 확인을 통과해야 돈다', () => {
  const workflowText = readWorkflow('PROJECT-REACT-NATIVE-EXPO-IOS-TESTFLIGHT.yaml');
  expect(workflowText).toContain(`uses: ${IOS_SMOKE_WORKFLOW_PATH}`);
  const uploadJobText = workflowText.slice(workflowText.indexOf('  build-upload-ios:'));
  expect(uploadJobText).toMatch(/needs: \[[^\]]*ios-release-smoke[^\]]*\]/);
});

test('PR CI 도 iOS 릴리스 실행 확인을 거친다', () => {
  expect(readWorkflow('PROJECT-REACT-NATIVE-EXPO-CI.yaml')).toContain(`uses: ${IOS_SMOKE_WORKFLOW_PATH}`);
});
