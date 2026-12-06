# 06. 이미지 자산과 데모 영상

## 만드는 구조

```
backgrounds/*.png  (AI 생성, 글자 없음)  ─┐
brand/brand-colors.json, brand/fonts      ├─> render_cards.py (HTML > Chrome 헤드리스 캡처) > png/*.png
cards.json 또는 data/weekly-kev-*.json    ─┘                                               └> site/og-image.png (og-launch)
```

- 다시 만들기: `python3 docs/marketing/cards/render_cards.py` (Google Chrome 필요)
- 문구 바꾸기: `cards.json` 만 고쳐요. 색·폰트는 brand/ 원본을 따라가요.
- 주간 KEV: `python3 docs/marketing/cards/build_weekly_kev_card.py` 후 `render_cards.py --cards docs/marketing/cards/data/weekly-kev-{날짜}.json`

## 완성 PNG (docs/marketing/cards/png/)

| 파일 | 크기 | 쓰는 곳 | 문구 |
|---|---|---|---|
| `sq-launch.png` | 1080x1080 | 런칭 첫 글, 인스타·LinkedIn | 보안 공지, 아직도 사이트 다섯 곳 돌면서 보세요? |
| `sq-exploited.png` | 1080x1080 | Android 출시 공지 | 공격이 이미 시작된 취약점부터 먼저 알려 드려요 |
| `sq-briefing.png` | 1080x1080 | 기능 소개 | 긴 권고문 대신 핵심부터 읽어요 |
| `sq-interest.png` | 1080x1080 | 기능 소개 (알림 모양) | 관심 기술로 고른 소식, 이렇게 와요 |
| `sq-papers.png` | 1080x1080 | 학생·연구자 | 새 보안 논문도 한국어로 훑어봐요 |
| `sq-tester.png` | 1080x1080 | 테스터 모집 | Play 정식 출시까지 테스터 한 분이 더 필요해요 |
| `og-launch.png` | 1200x630 | 링크 미리보기, 사이트 og:image | 흩어진 보안 공지, 한 앱에서 한국어로 |
| `og-tester.png` | 1200x630 | 테스터 모집 링크 미리보기 | 정식 출시 전에 먼저 써 보세요 |
| `video-title.png` | 1920x1080 | 영상 첫 장면, 블로그 머리 그림 | 흩어진 보안 소식을 핵심만 한국어로 |
| `video-end.png` | 1920x1080 | 영상 마지막 장면 | 시큐브리프를 지금 찾아보세요 |
| `weekly-kev-2026-12-01.png` | 1080x1350 | 주간 KEV 1회차 견본 (11.24~12.01 실측 12건) | CISA KEV에 12건이 새로 올라왔어요 |
| `weekly-kev-2026-12-06.png` | 1080x1350 | 11.29~12.06 공개 앱 API 수집 기준 3건 | 시큐브리프가 CISA KEV 3건을 모았어요 |

## AI 생성 자산 표시 (스토어·플랫폼 AI 라벨용)

| 파일 | 만든 도구 | 프롬프트 요지 | 글자 | 쓰인 곳 |
|---|---|---|---|---|
| `cards/backgrounds/square-dark.png` | Codex 이미지 생성 (OpenAI), 앱 아이콘 참조 | 검은 바탕, 오른쪽 아래 민트·보라 리본, 알림 점 | 없음 | sq-* 카드 |
| `cards/backgrounds/wide-dark.png` | 같음 | 오른쪽 물결 리본 | 없음 | og-* 카드, site/og-image.png |
| `cards/backgrounds/hero-dark.png` | 같음 | 여러 리본이 하나로 모이는 장면 | 없음 | video-* 카드 |
| `cards/backgrounds/square-light.png` | 같음 | 밝은 바탕, 오른쪽 위 리본 | 없음 | 주간 KEV 카드 |

- 위 4장 위에 얹은 글자·아이콘·알림 모양은 AI 가 아니라 스크립트가 그렸어요.
- 상업 이용은 생성 도구(OpenAI) 약관을 따라요. 스토어 그래픽에 쓰면 Play 등록정보의 AI 생성 콘텐츠 표시를 켜요(앱 아이콘도 이미 AI 라벨 지정, 메모 기준).
- 생성 기록: `~/.projectops/image/Cassiiopeia__secbrief/runs/2026120*_mkt-*` (로컬, 커밋 안 함)

## 데모 영상 대본 (25초, 세로 9:16 기본 / 가로 16:9 겸용)

> 촬영: 실제 앱 화면 녹화(iOS 시뮬레이터 또는 실기기, 다크 모드). 자막은 영상 편집기에서 Pretendard Bold.
> 음성 없이 자막 + 효과음만 (SNS 자동 재생은 소리 꺼짐).

| 컷 | 시간 | 화면 | 자막 | 비고 |
|---|---|---|---|---|
| 1 | 0~2초 | `video-title.png` | 흩어진 보안 소식을 핵심만 한국어로 | 리본이 모이는 그림, 살짝 확대 |
| 2 | 2~5초 | 잠금 화면에 "악용 중" 푸시 도착 | 공격이 이미 시작된 취약점, 먼저 알려 드려요 | 실제 KEV 알림 (테스트 기기) |
| 3 | 5~9초 | 알림 눌러 기사 상세 > AI 브리핑 스크롤 | 무슨 일 · 왜 중요 · 영향 대상 · 대응 | 원문 링크 버튼이 보이게 멈춤 |
| 4 | 9~13초 | 취약점 탭 > 같은 CVE 대응 모아보기 | KISA 공지·제조사 권고·기사까지 한 번에 | |
| 5 | 13~17초 | 관심 기술 화면에서 제품 2개 고르기 | 관심 기술을 골라요 | 고르는 손동작 그대로 |
| 6 | 17~20초 | 홈 오늘의 브리핑 + 경보 단계 띠 | 아침엔 오늘의 브리핑 | |
| 7 | 20~22초 | 논문 탭 한 번 스크롤 | 새 보안 논문도 한국어로 | |
| 8 | 22~25초 | `video-end.png` | 시큐브리프 · App Store · Google Play | 검색어 "시큐브리프 · SecBrief" |

15초 판: 컷 1, 2, 3, 5, 8 만 (각 3초).

## 더 만들면 좋은 것 (안 만듦)

- 스토어 스크린샷: 다른 세션 담당이라 손대지 않았어요.
- 키워드 순위·논문 주간 카드 스크립트 (05 표의 `[확인 필요]`).
- 영상 파일 자체: 실기기 녹화가 필요해 오너 작업으로 남겨요.
