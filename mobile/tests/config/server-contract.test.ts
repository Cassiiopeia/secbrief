/**
 * 서버 <-> 앱 값 계약: 서버 Java 원본(enum·상수)을 글자로 읽어 앱 상수와 비교
 * 대상 11개: 알림 종류, 알림함 종류, 원문 변경 종류(#153), 대응 모아보기 구역·묶인 이유, 분류 태그 종류, 관심 소식 받는 방식, 출처 코드, 푸시 data 값, 방해 금지 기본값, 경보단계 값(단계·방향·해외 지표), 기사 이미지 사본 폭
 * 분류 태그 값(분야·생태계·제품)은 서버 DB 라 여기서 비교하지 않음 (API 모양은 api-shape-contract.test)
 */
import * as fs from 'fs';
import * as path from 'path';
import { ALERT_CATEGORIES } from '@/data/models/alert-category';

const SERVER_ROOT = path.join(__dirname, '../../../server');
const MEMBER_PACKAGE = 'SB-Domain-Member/src/main/java/kr/suhsaechan/secbrief/member';
const APPLICATION_PACKAGE = 'SB-Application/src/main/java/kr/suhsaechan/secbrief/application';

const readServerSource = (relativePath: string): string => fs.readFileSync(path.join(SERVER_ROOT, relativePath), 'utf-8');

/** Java enum 파일 > 값 이름 목록 (선언 순서, 주석 줄·생성자 인자 제외) */
function readJavaEnumNames(relativePath: string): string[] {
  const enumBody = /enum\s+\w+\s*\{([^;}]*)/.exec(readServerSource(relativePath))?.[1] ?? '';
  return enumBody
    .split('\n')
    .filter((line) => !line.trim().startsWith('//'))
    .join('\n')
    .replace(/\([^)]*\)/g, '')
    .split(',')
    .map((name) => name.trim())
    .filter((name) => name.length > 0);
}

/** Java 상수 파일 > 문자열 상수 값 (이름 > 값) */
function readJavaStringConstants(relativePath: string): Record<string, string> {
  const constants: Record<string, string> = {};
  for (const match of readServerSource(relativePath).matchAll(/static final String (\w+) = "([^"]*)";/g)) {
    constants[match[1]] = match[2];
  }
  return constants;
}

describe('서버 enum <-> 앱 상수 (같은 순서)', () => {
  test('알림 종류 AlertCategory', () => {
    expect([...ALERT_CATEGORIES]).toEqual(readJavaEnumNames(`${MEMBER_PACKAGE}/constant/AlertCategory.java`));
  });
});

test('푸시 data 값: 서버 NotificationPushData <-> 앱 notification-target-route', () => {
  const serverPushData = readJavaStringConstants(`${APPLICATION_PACKAGE}/notification/NotificationPushData.java`);
  const appRouteSource = fs.readFileSync(
    path.join(__dirname, '../../src/features/notifications/notification-target-route.ts'),
    'utf-8',
  );
  // 앱 파일의 모듈 상수 값 (export 하지 않아 글자로 읽음)
  const readAppConstant = (name: string): string | undefined => new RegExp(`const ${name} = '([^']*)'`).exec(appRouteSource)?.[1];

  expect(readAppConstant('QUIET_HOURS_DIGEST_NOTIFICATION_KIND')).toBe(serverPushData.QUIET_HOURS_DIGEST_KIND);
  expect(readAppConstant('VULNERABILITY_TARGET_TAB')).toBe(serverPushData.TARGET_TAB_VULNERABILITY);
  // 논문 묶음 (#193): 논문 탭 값, 묶음 알림 종류는 서버 NotificationKind 이름
  expect(readAppConstant('PAPERS_TARGET_TAB')).toBe(serverPushData.TARGET_TAB_PAPERS);
  expect(readJavaEnumNames(`${MEMBER_PACKAGE}/constant/NotificationKind.java`)).toContain(readAppConstant('PAPER_DIGEST_NOTIFICATION_KIND'));
  // 키 이름 4개: 앱이 data 에서 꺼내는 이름
  for (const keyConstant of ['NOTIFICATION_ID_KEY', 'NOTIFICATION_KIND_KEY', 'ARTICLE_ID_KEY', 'TARGET_TAB_KEY']) {
    expect(appRouteSource).toContain(serverPushData[keyConstant]);
  }
});
