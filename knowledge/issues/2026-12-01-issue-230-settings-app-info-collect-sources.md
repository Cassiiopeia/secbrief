---
type: issue-knowledge
id: "issue-230"
title: "더보기 앱 정보 한 묶음, 출처는 요약 한 줄 + 수집 출처 화면, 버전은 네이티브 값"
created: 2026-12-01
topics: ["settings", "app-info", "collect-sources", "mobile"]
status: active
related: ["[[issue-127]]"]
supersedes: []
source: "https://github.com/Cassiiopeia/secbrief/issues/230"
capture_mode: "issue-end"
captured_at: "2026-12-01T20:55:31+09:00"
captured_by: "pro-brain"
project: "secbrief"
stacks: ["react-native-expo"]
app_version: "0.15.0"
build_number: 33
issue: 230
issue_url: "https://github.com/Cassiiopeia/secbrief/issues/230"
feature: "react-native-expo"
commit_base: "a027e6c6680dc2f20cdeb01a7ec10d05092dcfb5"
commit_head: "2dfc5daf20d218e1b2991bb3c49ca3a23973efc5"
commit_count: 1
merge_commit: "2c9a7289bc46d14132dc42bfba37c098f42ea373"
changed_modules: ["mobile/src", "mobile", "mobile/tests"]
main_files: ["mobile/src/features/settings/settings-screen.tsx", "mobile/src/features/settings/settings-sections.tsx", "mobile/src/features/settings/collect-sources-screen.tsx", "mobile/src/features/settings/app-settings-screen.tsx", "mobile/src/core/config/app-info.ts", "mobile/src/features/settings/settings-view-state.ts", "mobile/tests/features/settings-view-state.test.ts", "mobile/CLAUDE.md"]
lines_added: 299
lines_deleted: 150
---

# 더보기 앱 정보 한 묶음, 출처는 요약 한 줄 + 수집 출처 화면, 버전은 네이티브 값

더보기 맨 아래 출처 29줄 밑에 묻혀 있던 약관·앱 정보를 "앱 정보" 한 묶음으로 올리고, 출처는 요약 행과 `/collect-sources` 화면으로 분리. 설정 내용은 `SettingsSections` 하나 (PR #237).

## 배경
- 소유자가 개인정보처리방침·버전을 못 찾음, 빌드 번호 표시 없음
- 더보기 탭은 #127 에서 "프로필"로 바뀌고 설정은 프로필 톱니에서 열 예정 (소유자 지시 2026-12-01)

## 결정
- 앱 정보 순서: 버전 > 개인정보처리방침 > 이용약관 > 수집 출처 > AI 번역 안내 (소유자 지시 그대로, 시안 비교 생략)
- 출처 요약: "N곳 모두 정상" / "N곳 중 M곳 지연". 지연 = 마지막 시도 실패 또는 한 번도 못 모음 (출처 행 문구와 같은 기준)
- 버전: `expo-application` 네이티브 값 우선 > app.json. 스토어 빌드와 표시가 같아야 해서
- 탭 밖 설정 경로는 `/app-settings`. `app/settings.tsx` 는 탭 `(tabs)/settings` 와 같은 `/settings` 로 겹침

## 코드 위치
- `mobile/src/features/settings/settings-sections.tsx > SettingsSections()`
- `mobile/src/features/settings/settings-view-state.ts > toSourceStatusSummaryView()`, `isSourceDelayed()`
- `mobile/src/core/config/app-info.ts > appInfo`, `toAppVersionLabel()`
- `mobile/src/features/settings/collect-sources-screen.tsx`, `app-settings-screen.tsx`

## 주의점
- #127 이 더보기 탭을 없앨 때 `SettingsScreen`(탭용)만 지우고 톱니는 `APP_ROUTES.appSettings` 로 연결
- 웹은 네이티브 값이 없어 빌드 번호 없이 버전만 보임
- 로컬 웹 미리보기에서 버전이 다른 작업 폴더 값(0.13.0)으로 보이면 Metro 캐시 문제 > `npx expo start --clear`

## 검증
- tsc 0, eslint 0, jest 701 통과, 웹 390x844 전후 캡처 (이슈 #230 댓글)
