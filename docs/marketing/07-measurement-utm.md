# 07. 측정: 채널별 링크와 지켜볼 지표

## 링크 규칙

- **App Store**: `https://apps.apple.com/kr/app/id6837211510?pt={PROVIDER_TOKEN}&ct={캠페인}&mt=8`
  - `pt`: App Store Connect > 앱 분석 > 캠페인 링크 만들기에서 보이는 제공자 토큰 `[확인 필요: 오너가 ASC 에서 확인해 아래 표의 {PT} 를 채움]`
  - `ct`: 40자 이내 캠페인 이름. ASC 앱 분석 > 획득 > 캠페인에서 노출·설치 확인 (옵트인한 사용자만 집계)
- **Google Play**: `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer={인코딩된 utm}`
  - referrer 값 예: `utm_source=linkedin&utm_medium=social&utm_campaign=launch_202612` > 인코딩 `utm_source%3Dlinkedin%26utm_medium%3Dsocial%26utm_campaign%3Dlaunch_202612`
  - Play Console > 통계 > 획득 보고서에서 `utm_source`·`utm_campaign` 기준 확인
  - 일반 사용자에게 Play 등록정보가 공개된 뒤 링크를 써요. 테스터 초대는 오너가 별도로 관리해요.
- 캠페인 이름: `launch_202612`(출시), `tester_202612`(테스터 모집), `weekly_kev`(주간 카드)

## 채널별 링크 (`{PT}` 만 채우면 바로 사용)

| 채널 | 글 자리표시 | App Store | Google Play (D 이후) |
|---|---|---|---|
| LinkedIn | `{IOS_LINK_linkedin}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=linkedin_launch&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dlinkedin%26utm_medium%3Dsocial%26utm_campaign%3Dlaunch_202612` |
| X | `{IOS_LINK_x}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=x_launch&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dx%26utm_medium%3Dsocial%26utm_campaign%3Dlaunch_202612` |
| Threads | `{IOS_LINK_threads}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=threads_launch&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dthreads%26utm_medium%3Dsocial%26utm_campaign%3Dlaunch_202612` |
| GeekNews | `{IOS_LINK_geeknews}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=geeknews_show&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dgeeknews%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| 디스콰이엇 | `{IOS_LINK_disquiet}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=disquiet_launch&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Ddisquiet%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| OKKY | `{IOS_LINK_okky}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=okky_feedback&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dokky%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| 커리어리 | `{IOS_LINK_careerly}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=careerly_launch&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dcareerly%26utm_medium%3Dsocial%26utm_campaign%3Dlaunch_202612` |
| velog | `{IOS_LINK_velog}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=velog_post&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dvelog%26utm_medium%3Dblog%26utm_campaign%3Dlaunch_202612` |
| Reddit | `{IOS_LINK_reddit}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=reddit_post&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dreddit%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| CPO 커뮤니티 | `{IOS_LINK_cpo}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=cpo_community&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dcpo_community%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| 블라인드·오픈채팅 | `{IOS_LINK_blind}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=practitioner_chat&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dpractitioner_chat%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| 학생 커뮤니티 | `{IOS_LINK_student}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=student_community&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dstudent_community%26utm_medium%3Dcommunity%26utm_campaign%3Dlaunch_202612` |
| 카톡·DM | `{IOS_LINK_kakao}` | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=kakao_dm&mt=8` | 테스터 모집용 iOS 링크 |
| 주간 KEV 카드 | - | `https://apps.apple.com/kr/app/id6837211510?pt={PT}&ct=weekly_kev&mt=8` | `https://play.google.com/store/apps/details?id=kr.suhsaechan.secbrief&referrer=utm_source%3Dweekly_kev%26utm_medium%3Dsocial%26utm_campaign%3Dweekly_kev` |

App Store 캠페인 토큰을 확인하기 전에도 일반 설치 링크 `https://apps.apple.com/kr/app/id6837211510`를 쓸 수 있어요. 이 링크로는 채널별 App Store 캠페인 실적을 집계할 수 없어요.

## 지켜볼 지표

| 지표 | 어디서 | 언제 | 목표/판단 |
|---|---|---|---|
| 채널별 노출·설치 | ASC 캠페인 (ct), Play 획득 보고서 (utm) | D+3, D+7, D+14 | 설치/클릭 높은 채널에 후속 글 집중 |
| 스토어 페이지 전환율 | ASC 앱 분석 > 전환율, Play 스토어 등록정보 방문자 > 설치 | 주 1회 | 문구 바꾼 전후 비교 (프로모션 텍스트는 수시로 A/B) |
| 검색어 유입 | ASC 검색 유입 (출처 유형: App Store 검색), Play 검색어 보고서 | 주 1회 | "시큐브리프", "SecBrief", "secbreif" 유입 확인 |
| 공유 링크 클릭 | 관리자 화면 공유 링크 집계 (`AdminShareLinkSummary`) | 주간 카드 다음 날 | 주간 카드가 앱 유입으로 이어지는지 |
| 알림 기기 등록·관심 기술 설정 비율 | 관리자 대시보드 (알림 기기 등록 추이) | 주 1회 | 설치 후 실제 사용(활성) 판단 |
| 의견 보내기 건수 | 관리자 화면 피드백 | 매일 | 커뮤니티 글 반응 대응 |
| 별점·리뷰 | 양 스토어 | 매일 | 답글은 해요체, 문제는 이슈화 |
