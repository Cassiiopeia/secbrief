---
type: issue-knowledge
id: "issue-78"
title: "SystemConfigStoreTest 간헐 실패 원인: base64 끝 여분 비트 글자 변조는 바이트가 안 바뀜"
created: 2026-11-27
topics: ["flaky-test", "base64-padding", "aes-gcm", "config-store"]
status: active
related: ["[[issue-40]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/78"
capture_mode: "manual"
captured_at: "2026-12-01T20:42:49+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["spring"]
app_version: "0.9.0"
build_number: 19
issue: 78
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/78"
feature: "spring"
commit_base: "1a65cce12f40cc23d127a3d31d9f86a143e10e38"
commit_head: "9ed50c6250bac9afb4d36d6fb4faf745a04d8c0f"
commit_count: 1
merge_commit: "87ded7743012a7c21f0df0e96c3c4df0e338b02d"
changed_modules: ["server/SB-Web"]
main_files: ["server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/config/SystemConfigStoreTest.java"]
lines_added: 11
lines_deleted: 5
---

# SystemConfigStoreTest 간헐 실패 원인: base64 끝 여분 비트 글자 변조는 바이트가 안 바뀜

암호문 변조 테스트는 base64 글자가 아니라 디코딩한 바이트를 뒤집어야 함. 코드 버그가 아닌 테스트 버그로 확인.

## 배경
- #70 작업 중 서버 전체 테스트에서 `SystemConfigStoreTest`가 1회 실패, 단독 3회·전체 재실행은 통과
- 해당 브랜치는 이 코드를 건드리지 않음 > 간헐 실패 테스트로 판단
- 간헐 실패는 진짜 실패를 가리거나 배포를 막음

## 결정
- 확인된 근본 원인: `cipherTextMovedToAnotherRowCannotBeRead`가 암호문 base64의 끝에서 두 번째 글자를 바꿔 변조
- 그 글자가 끝 여분(padding) 비트에 걸리면 디코딩한 바이트가 같아 변조가 안 됨 > "읽히면 안 되는" 암호문이 가끔 정상 복호화
- 암호화마다 nonce가 무작위라 그 글자 값이 실행마다 달라져 간헐적으로만 재현
- 수정: 디코딩 > 가운데 바이트 1개 XOR 뒤집기 > 다시 인코딩 (접두어 `enc:v1:` 유지)
- 원인 댓글에 두 방향(바이트 뒤집기, 여분 비트 아닌 글자 고르기) 제시 > 바이트 방식 채택, 선택 이유 기록 없음
- 제품 코드(`SecretCipher`)는 변경 없음

## 동작 변화
- 테스트만 변경, 운영 동작 변화 없음

## 코드 위치
- `server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/config/SystemConfigStoreTest.java > toTamperedCipherText()`
- `server/SB-Web/src/test/java/kr/suhsaechan/secbrief/web/config/SystemConfigStoreTest.java > cipherTextMovedToAnotherRowCannotBeRead()`
- 대상: `server/SB-Common/.../common/crypto/SecretCipher.java > decrypt()` (#40)

## 주의점
- 암호문·서명·해시 변조 테스트에서 base64 문자열의 글자를 바꾸지 않기: 마지막 글자는 여분 비트 때문에 같은 바이트로 디코딩될 수 있음
- 무작위 nonce·salt가 들어가는 값의 테스트는 고정 위치 글자에 기대면 간헐 실패

## 검증
- 해당 테스트 8회 반복 모두 통과 (이슈 계획의 50회 반복 기록은 없음)

## 후속
- 없음

## 링크
- https://github.com/Cassiiopeia/secbrief/issues/78
- PR #105
- 원인 추정: https://github.com/Cassiiopeia/secbrief/issues/78#issuecomment-7206851292
- 수정 보고: https://github.com/Cassiiopeia/secbrief/issues/78#issuecomment-7206882481
