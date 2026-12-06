# 신규 주제 6개 전용 커버 그림 설계 (#318)

사용자 위임("이슈 처리 완벽하게 다 끝내 놔")으로 승인된 것으로 보고 구현한다. 근거가 되는 기존 구조는 #125(주제 커버)와 #144(주제 카탈로그).

## 목표

관리자 분류 후보 처리(2026-12-06)로 늘어난 기사 주제 6개가 일반 그림 대신 전용 그림을 쓴다.
서버 변경은 없고 다음 앱 릴리스에 함께 나간다.

## 범위

| 주제 코드 | 앱 주제 키 | 큰 카드 커버 | 작은 대표 도형 |
|---|---|---|---|
| BREACH 침해 사고 | `breach` | `cover-breach-{1~3}.webp` | `brokenWall` 부서진 벽 |
| MALWARE 악성코드 | `malware` | `cover-malware-{1~3}.webp` | `spikeBall` 가시 공 |
| AI_SECURITY AI 보안 | `aiSecurity` | `cover-ai-security-{1~3}.webp` | `sparkle` 반짝임 |
| CYBERCRIME 사이버 범죄 | `cybercrime` | `cover-cybercrime-{1~3}.webp` | `hook` 낚시 바늘 |
| IDENTITY 계정·인증 | `identity` | `cover-identity-{1~3}.webp` | `avatar` 사람 |
| CRYPTOGRAPHY 암호 기술 | `cryptography` | `cover-cryptography-{1~3}.webp` | `dial` 암호 판 |

- 주제 키는 서버 코드의 lowerCamel (`AI_SECURITY` > `aiSecurity`, `toBriefingTopic`).
- 일반(`general`) 그림과 기존 9개 주제 그림은 그대로 둔다.
- `AI_SECURITY`·`CRYPTOGRAPHY`는 논문 주제에도 같은 코드가 있지만 논문 화면은 이 그림을 쓰지 않는다.

## 큰 카드 커버 18장: 장면

기존 27장과 같은 규격: 투명 WebP 960x480(2:1), 60KB 이하, 밝은·어두운 판 공용. 제작은 `/pro-image`(Codex)에 기존 커버를 참조 이미지로 줘서 같은 스타일을 유지한다.
`docs/image-harness/STYLE.md`의 금지(글자, 방패·자물쇠, 벌레·생물, 코드로 그리기)를 따른다. 기존 주제에 이미 쓴 소재(열쇠, 신분증, 문, 연결 고리)는 겹치지 않게 피한다.

| 주제 | 1 | 2 | 3 |
|---|---|---|---|
| 침해 사고 | 구멍 뚫린 벽돌 벽 | 금 간 항아리에서 쏟아지는 민트 액체 | 민트로 켜진 경보 사이렌 |
| 악성코드 | 민트 끝 가시 공 | 뚜껑 틈으로 가시 공이 보이는 선물 상자 | 어긋난 줄로 쪼개진 문서 |
| AI 보안 | 민트 반짝임 별이 새겨진 칩 | 연결된 구슬 무리 위의 돋보기 | 반짝임이 든 말풍선 |
| 사이버 범죄 | 수갑 | 편지를 미끼로 건 낚시 바늘 | 도미노 가면 |
| 계정·인증 | 사람 얼굴·어깨 타일과 확인 표시 | USB 보안 키 | 점 5개 비밀번호 칸 |
| 암호 기술 | 눈금 낀 두 겹 암호 판 | 섞인 3x3 큐브 | 궤도 둘의 원자 |

## 작은 대표 도형 6종

주제 바로가기·통계 타일용 자체 도형(`SbCoverArt`). 기존 9종처럼 160x100 좌표계에 팔레트 세 색(바탕·도형·포인트)만 쓴다.
기존 `sb-cover-shapes.tsx`가 300줄을 넘지 않게 새 도형 6종은 `sb-cover-shapes-added-topics.tsx`에 둔다.

## 바꾸는 곳

- `mobile/assets/topic-covers/`: 18장 추가
- `mobile/src/design/components/sb-topic-cover-sources.ts`: 주제 종류 6개와 파일 목록 (그림 파일 단일 원본)
- `mobile/src/design/components/sb-cover-art.tsx`, `sb-cover-shapes-added-topics.tsx`: 도형 6종
- `mobile/src/features/articles/article-cover.ts`: 주제 > 그림 대응 표 2개
- 시험: `topic-cover-assets.test.ts`(주제 15개), `article-feed-rules.test.ts`(대응)

## 하지 않는 것

- 서버 변경, 일반 그림 교체, 기존 27장 교체
- 주제 목록·이름을 앱에 두기 (서버 카탈로그가 원본)

## 검증

`npx tsc --noEmit`, `npx expo lint`, `npx jest`. 앱 화면(웹 미리보기)에서 라이트·다크로 큰 카드·주제 바로가기·통계 타일의 실제 표시를 캡처한다.
