# 시큐브리프 홍보 키트 (#232)

> 모든 글은 **초안**이에요. 외부 게시·스토어 반영은 오너가 직접 하거나 승인한 뒤에만 해요.
> 사실 근거는 `01-positioning.md`, 확인 못 한 것은 `[확인 필요]` 로 표시했어요.

| 파일 | 내용 |
|---|---|
| [01-positioning.md](01-positioning.md) | 대상 6종, 핵심 약속, 근거 3개, 쓰지 않는 주장 |
| [02-aso.md](02-aso.md) | App Store 이름·부제·프로모션·키워드·설명, Play 간단한/자세한 설명, 다음 출시 때 바꿀 칸 |
| [03-launch-posts.md](03-launch-posts.md) | 테스터 모집, LinkedIn, X/Threads, GeekNews, 디스콰이엇, OKKY, 커리어리, velog, Reddit, 대상별 커뮤니티 |
| [04-hook-copy-bank.md](04-hook-copy-bank.md) | 헤드라인 20개(자극도·신뢰도 순위), 알림형 티저 10개 |
| [05-channel-plan.md](05-channel-plan.md) | 채널 우선순위, 2주 일정(12-02~12-15), 주간 콘텐츠 |
| [06-assets-and-video.md](06-assets-and-video.md) | 카드 PNG 목록, AI 생성 자산 표시, 데모 영상 대본·촬영 목록 |
| [07-measurement-utm.md](07-measurement-utm.md) | 채널별 App Store(pt/ct)·Play(utm) 링크, 지표 |
| [seo-keywords.md](seo-keywords.md) | 대상별 키워드 묶음, 의도, 사이트 페이지 배치, 스토어 배치 |
| `cards/` | `render_cards.py`(카드 PNG 생성), `build_weekly_kev_card.py`(주간 KEV), `cards.json`, `backgrounds/`(AI 배경), `png/`(완성 PNG) |
| `check_store_lengths.py` | 02-aso.md 글자 수 점검 |

## 오너가 할 일

| # | 할 일 | 언제 | 비고 |
|---|---|---|---|
| 1 | **테스터 모집 글 발송** (03 §0), 받은 메일을 Play Console 테스터 목록에 추가 | 지금 | 참여 테스터 12명 딱 맞음, 여유분 5~8명 |
| 2 | App Store Connect 에서 캠페인 제공자 토큰(pt) 확인 > `07` 표 `{PT}` 채우기 | 첫 게시 전 | |
| 3 | 부제·프로모션 텍스트 A/B 중 고르기 (스크린샷 담당 세션 문구와 맞추기) | 다음 iOS 제출 전 | 프로모션 텍스트는 심사 없이 바로 바꿀 수 있음 |
| 4 | Play 간단한/자세한 설명 새 문구 승인 | 12-10 프로덕션 신청 전 | `docs/store/play-listing-ko.md` 반영은 승인 후 |
| 5 | 게시 계정 정하기: LinkedIn(개인), X/Threads, GeekNews, 디스콰이엇, OKKY, 커리어리, velog, (선택) Reddit·블라인드 | 12-03 전 | 블라인드는 회사 인증 계정 필요 |
| 6 | 채널 글마다 최종 승인 후 직접 게시 | 05 일정대로 | 카드 PNG 는 `cards/png/` |
| 7 | 데모 영상 실기기 녹화 (06 대본) | 12-09 전 | 타이틀·엔드 카드는 완성 |
| 8 | `[확인 필요]` 해소: 운영 켜진 출처 수, 광고 도입 시점, 개인정보위 출처 여부 | 수시 | 해소되면 01·02 문구 갱신 |
