/**
 * 공지 모달 응답 읽기 (#130): 형식이 틀린 건 버림, 이미지는 서버 공지 경로·양수 크기만, 버튼은 알려진 종류·http(s) 주소만
 * 버튼 열 곳: 앱 화면은 알려진 경로만 (모르면 숨김), 이전 서버의 linkUrl 은 상세에서 "자세히 보기"
 */
import { toNoticeCallToAction, toNoticeImage, toNoticeModals } from '@/data/mappers/notice-modal-mapper';
import { toNoticeCallToActionTarget } from '@/features/notice-modal/notice-call-to-action-target';

const validNotice = { id: 7, contentVersion: 1, title: '점검 안내', body: '줄 1\n줄 2' };

test('목록: 번호·판·제목·본문이 없으면 그 건만 버림', () => {
  expect(toNoticeModals({ notices: [validNotice, { ...validNotice, id: 'x' }, { ...validNotice, title: ' ' }, null] })).toEqual([
    { ...validNotice, image: undefined, callToAction: undefined },
  ]);
  expect(toNoticeModals({})).toEqual([]);
});

test('이미지: 공지 이미지 경로 + 양수 크기만', () => {
  expect(toNoticeImage({ path: '/api/v1/notices/7/image?v=abc-1', width: 1200, height: 600 })).toEqual({
    path: '/api/v1/notices/7/image?v=abc-1',
    width: 1200,
    height: 600,
    altText: undefined,
  });
  expect(toNoticeImage({ path: 'https://evil.example/x.jpg', width: 1, height: 1 })).toBeUndefined();
  expect(toNoticeImage({ path: '/api/v1/notices/7/image', width: 0, height: 600 })).toBeUndefined();
});

test('버튼: 모르는 종류·자바스크립트 주소는 없음', () => {
  expect(toNoticeCallToAction({ kind: 'WEB_URL', label: '자세히 보기', target: 'javascript:alert(1)' })).toBeUndefined();
  expect(toNoticeCallToAction({ kind: 'PHONE', label: '전화', target: '010' })).toBeUndefined();
  expect(toNoticeCallToAction({ kind: 'APP_ROUTE', label: '경보 보기', target: '/alert-level' })).toEqual({
    kind: 'APP_ROUTE',
    label: '경보 보기',
    target: '/alert-level',
  });
});

test.each(['/', '/alert-level', '/articles/12', '/notices/3', '/notifications?segment=NOTICE'])('알려진 앱 화면 %s 는 엶', (route) => {
  expect(toNoticeCallToActionTarget({ kind: 'APP_ROUTE', label: '열기', target: route })).toEqual({ kind: 'appRoute', route });
});

test.each(['/admin', '//evil.example', '/articles/abc', '/news?x=<b>'])('모르는 앱 화면 %s 는 버튼을 숨김', (route) => {
  expect(toNoticeCallToActionTarget({ kind: 'APP_ROUTE', label: '열기', target: route })).toBeUndefined();
});
