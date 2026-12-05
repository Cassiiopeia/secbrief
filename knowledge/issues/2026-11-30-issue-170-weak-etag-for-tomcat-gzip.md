---
type: issue-knowledge
id: "issue-170"
title: "Tomcat은 강한 ETag 응답을 gzip 하지 않음: 카탈로그 태그 API 약한 ETag(W/)와 약한 비교 304"
created: 2026-11-30
topics: ["gzip", "etag", "http-cache", "tomcat", "api"]
status: active
related: []
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/170"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:44+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.11.0"
build_number: 24
issue: 170
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/170"
feature: "spring"
commit_base: "5f5f328b5190f3546ee9d2355391d43dd5d263e9"
commit_head: "05953f09a13a328d7227052fafe34a4ec73411ab"
commit_count: 1
merge_commit: "2d8585e98f1ce4f52eba94c0c0aff115ab9f3385"
changed_modules: ["server/SB-Web"]
main_files: ["server/SB-Web/src/main/java/kr/suhsaechan/secbrief/web/controller/CatalogController.java", "server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/controller/InterestApiContractTest.java"]
lines_added: 41
lines_deleted: 5
---

# Tomcat은 강한 ETag 응답을 gzip 하지 않음: 카탈로그 태그 API 약한 ETag(W/)와 약한 비교 304

ETag를 붙이는 API는 약한 ETag(`W/"판"`)를 써야 Tomcat 응답 압축을 탐. 카탈로그 태그 API가 기준 구현.

## 배경
- v0.11.0 운영에서 `GET /api/v1/catalog/tags`(약 16KB)만 `content-encoding` 없이 응답. 다른 API는 gzip(#134)
- 처음 추정(컨트롤러 직접 쓰기·캐시 본문)은 틀림

## 결정
- 확인된 근본 원인: 이 API만 강한 ETag(`"판"`)로 응답. Tomcat은 강한 ETag 응답을 압축하지 않음(`noCompressionStrongETag` 기본 true)
- ETag를 약한 ETag `W/"판"`으로 변경. 근거: gzip은 바이트를 바꿔 바이트 동일성을 약속하는 강한 ETag와 맞지 않음. 카탈로그 ETag는 "같은 판인가"만 뜻해 의미상으로도 약한 ETag가 맞음
- `If-None-Match`는 RFC 9110 약한 비교: 쉼표 목록 분리 > 각 값에서 `W/` 제거 > 판 비교
- 버린 대안: Tomcat 압축 설정 변경 (손대지 않고 다른 API와 같은 설정 유지)

## 동작 변화
- 카탈로그 태그 API 응답 gzip 압축
- 응답 ETag `W/"판"`. 이전 앱이 저장한 강한 값 `"판"`, 새 약한 값, 쉼표 목록 모두 같은 판이면 304 > 앱 업데이트 없이 캐시 유지

## 코드 위치
- `server/SB-Web/.../web/controller/CatalogController.java > hasMatchingEntityTag()`
- `server/SB-Web/src/test/.../web/controller/InterestApiContractTest.java`

## 주의점
- 다른 컨트롤러에 ETag를 새로 붙일 때 강한 ETag를 쓰면 같은 문제 재발. 압축이 필요한 응답은 약한 ETag + 약한 비교
- 앞단 프록시(리버스 프록시·CDN)가 ETag를 바꾸거나 다시 압축하면 결과가 달라질 수 있음. 압축 여부는 운영 도메인에서 `Accept-Encoding: gzip`으로 직접 확인
- `If-None-Match: *`는 따로 다루지 않음 (현재 앱은 보내지 않음)

## 검증
- 계약 테스트: 응답 ETag `W/"판"`, 강한 `"판"`·약한 `W/"판"`·`"old", W/"판"` 목록은 304, `"old"`는 200
- v0.12.0 운영 배포(2026-11-30) 후 카탈로그 태그 API gzip 응답 확인

## 후속
- 없음

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/170
- https://github.com/Cassiiopeia/secbrief/pull/171
- 보고서: https://github.com/Cassiiopeia/secbrief/issues/170#issuecomment-7273984042
