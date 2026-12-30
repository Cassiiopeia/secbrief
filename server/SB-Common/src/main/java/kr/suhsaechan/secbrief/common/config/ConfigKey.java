package kr.suhsaechan.secbrief.common.config;

import lombok.Getter;

/**
 * 운영 중 바꾸는 설정의 단일 원본 (system_config.config_key = 이름): 묶음, 표시 이름, 설명, 값 규칙, 기본값, 운영 설정 키
 * 값을 읽는 순서: 설정 저장소(DB) > 운영 설정(propertyName 이 있고 값이 있을 때) > defaultValue
 */
@Getter
public enum ConfigKey {

    AI_PROVIDER_PRIORITY(ConfigGroup.AI_PROVIDER, "AI 제공자 우선순위",
            "앞에 적은 제공자부터 쓰고, 호출이 실패하면 다음 제공자로 넘어가요.",
            ConfigValueRule.text(100), "anthropic", "secbrief.ai.provider", true),
    // 저장 값: [{"id","nickname","apiKey","isEnabled"}] JSON 배열 (배열 순서 = 우선순위)
    ANTHROPIC_API_KEYS(ConfigGroup.AI_PROVIDER, "Anthropic API 키 목록",
            "키 여러 개를 우선순위대로 쓰고, 키에 문제가 생기면 다음 키로 넘어가요.",
            ConfigValueRule.secret(8000), "", null, true),
    OPENAI_API_KEYS(ConfigGroup.AI_PROVIDER, "OpenAI API 키 목록",
            "키 여러 개를 우선순위대로 쓰고, 키에 문제가 생기면 다음 키로 넘어가요.",
            ConfigValueRule.secret(8000), "", null, true),
    GOOGLE_API_KEYS(ConfigGroup.AI_PROVIDER, "Google API 키 목록",
            "키 여러 개를 우선순위대로 쓰고, 키에 문제가 생기면 다음 키로 넘어가요.",
            ConfigValueRule.secret(8000), "", null, true),
    // 기본 모델: 제공자 공식 문서의 저비용 범용 모델 (2026-11 기준)
    OPENAI_MODEL(ConfigGroup.AI_PROVIDER, "OpenAI 모델",
            "OpenAI 호출에 쓸 모델 이름이에요. 구조화 출력을 지원하는 모델만 넣어 주세요.",
            ConfigValueRule.text(100), "gpt-6-luna", null, false),
    GOOGLE_MODEL(ConfigGroup.AI_PROVIDER, "Google 모델",
            "Google(Gemini) 호출에 쓸 모델 이름이에요. 구조화 출력을 지원하는 모델만 넣어 주세요.",
            ConfigValueRule.text(100), "gemini-3.5-flash-lite", null, false),
    // 모델마다 받는 값이 다름: 모델이 거부하면 호출 기록에 "잘못된 요청 (400)" 이 남음
    OPENAI_REASONING_EFFORT(ConfigGroup.AI_PROVIDER, "OpenAI 추론 노력",
            "낮을수록 빠르고 싸요. 모델을 바꾼 뒤 호출이 '잘못된 요청 (400)' 으로 실패하면 low 로 바꿔 주세요.",
            ConfigValueRule.oneOf("none", "minimal", "low", "medium", "high"), "none", null, false),
    GOOGLE_THINKING_LEVEL(ConfigGroup.AI_PROVIDER, "Google 생각 수준",
            "낮을수록 빠르고 싸요. 모델을 바꾼 뒤 호출이 '잘못된 요청 (400)' 으로 실패하면 low 로 바꿔 주세요.",
            ConfigValueRule.oneOf("minimal", "low", "medium", "high"), "minimal", null, false),

    AI_TITLE_BATCH_SIZE(ConfigGroup.AI_PROCESSING, "제목 분석 한 틱 건수",
            "AI 틱 한 번에 제목을 분석할 소식 수예요.",
            ConfigValueRule.integerBetween(1, 200), "20", "secbrief.ai.batch-size", false),
    AI_REQUEST_BATCH_SIZE(ConfigGroup.AI_PROCESSING, "제목 분석 호출당 건수",
            "AI 호출 한 번에 묶어 보낼 소식 수예요.",
            ConfigValueRule.integerBetween(1, 50), "10", "secbrief.ai.request-batch-size", false),
    SUMMARY_BATCH_SIZE(ConfigGroup.AI_PROCESSING, "요약 한 틱 건수",
            "요약 틱 한 번에 요약할 소식 수예요 (호출 한 번에 1건).",
            ConfigValueRule.integerBetween(1, 100), "10", "secbrief.summary.batch-size", false),
    // 고쳐 쓰기 호출도 셈 (평소 하루 약 330건 x 1.3회, #252: 300 이면 새벽에 닿아 긴급 기사까지 다음 날로 밀림)
    SUMMARY_DAILY_LIMIT(ConfigGroup.AI_PROCESSING, "요약 하루 호출 상한",
            "하루(서울 날짜)에 요약에 쓰는 AI 호출의 최대 수예요. 검증에 걸려 고쳐 쓴 호출도 세요. 넘으면 남은 소식은 다음 날 요약해요.",
            ConfigValueRule.integerBetween(0, 100000), "1000", "secbrief.summary.daily-limit", false),
    // 먼저 할 기사: 긴급·KEV·CVSS 9.0 이상·HEADLINE (Article.isHighPriorityForSummary)
    SUMMARY_HIGH_PRIORITY_RESERVE_PERCENT(ConfigGroup.AI_PROCESSING, "긴급 소식 몫 (%)",
            "하루 호출 상한 중 이 비율은 긴급·KEV·CVSS 9.0 이상·헤드라인 소식 몫으로 남겨 둬요. 다른 소식은 나머지까지만 요약해요.",
            ConfigValueRule.integerBetween(0, 90), "20", null, false),
    // 원문 설명이 바뀐 기사의 브리핑 다시 쓰기 (#153): 요약 하루 상한 안에서 새 기사 요약이 먼저
    SUMMARY_REFRESH_DAILY_LIMIT(ConfigGroup.AI_PROCESSING, "원문 변경 다시 요약 하루 상한",
            "원문 설명이 바뀐 소식의 브리핑을 하루(서울 날짜)에 다시 쓰는 최대 건수예요. 0 이면 다시 쓰지 않아요.",
            ConfigValueRule.integerBetween(0, 1000), "20", null, false),
    // 저장한 브리핑 일괄 품질 점검 (#164, AI 호출 없음): 원문 글 다시 받기가 2~6초라 하루 상한
    BRIEF_QUALITY_DAILY_CHECK_LIMIT(ConfigGroup.AI_PROCESSING, "브리핑 일괄 점검 하루 상한",
            "관리자 일괄 점검이 하루(서울 날짜)에 원문과 대조하는 최대 브리핑 수예요. 원문 글을 다시 받느라 1건에 2~6초 걸려요. 0 이면 점검하지 않아요.",
            ConfigValueRule.integerBetween(0, 2000), "200", null, false),

    // -1: 예산 확인 끔
    AI_DAILY_BUDGET_USD(ConfigGroup.AI_COST, "하루 AI 예산 (USD)",
            "오늘(서울 날짜) 추정 비용이 이 값에 닿으면 AI 처리를 쉬어요. -1 이면 예산을 확인하지 않아요.",
            ConfigValueRule.decimalBetween("-1", "100000"), "-1", null, false),
    // 기사·논문 요약, 제목 분석 등 AI 호출 전체의 이번 달(서울 날짜) 추정 비용 상한 (#252), -1: 확인 끔
    AI_MONTHLY_BUDGET_USD(ConfigGroup.AI_COST, "이번 달 AI 예산 (USD)",
            "이번 달(서울 날짜) 추정 비용이 이 값에 닿으면 AI 처리를 모두 쉬어요. 다음 달 1일에 다시 시작해요. -1 이면 예산을 확인하지 않아요.",
            ConfigValueRule.decimalBetween("-1", "100000"), "50", null, false),
    PRICE_ANTHROPIC_INPUT_PER_1M(ConfigGroup.AI_COST, "Anthropic 입력 단가 (USD / 100만 토큰)",
            "호출 기록의 추정 비용을 계산할 때 써요.",
            ConfigValueRule.decimalBetween("0", "1000"), "0.10", null, false),
    PRICE_ANTHROPIC_OUTPUT_PER_1M(ConfigGroup.AI_COST, "Anthropic 출력 단가 (USD / 100만 토큰)",
            "호출 기록의 추정 비용을 계산할 때 써요.",
            ConfigValueRule.decimalBetween("0", "1000"), "0.50", null, false),
    // 기본 단가: 기본 모델(gpt-6-luna, gemini-3.5-flash-lite)의 공식 표준 요금
    PRICE_OPENAI_INPUT_PER_1M(ConfigGroup.AI_COST, "OpenAI 입력 단가 (USD / 100만 토큰)",
            "호출 기록의 추정 비용을 계산할 때 써요. 모델을 바꾸면 같이 바꿔 주세요.",
            ConfigValueRule.decimalBetween("0", "1000"), "0.10", null, false),
    PRICE_OPENAI_OUTPUT_PER_1M(ConfigGroup.AI_COST, "OpenAI 출력 단가 (USD / 100만 토큰)",
            "호출 기록의 추정 비용을 계산할 때 써요. 모델을 바꾸면 같이 바꿔 주세요.",
            ConfigValueRule.decimalBetween("0", "1000"), "0.50", null, false),
    PRICE_GOOGLE_INPUT_PER_1M(ConfigGroup.AI_COST, "Google 입력 단가 (USD / 100만 토큰)",
            "호출 기록의 추정 비용을 계산할 때 써요. 모델을 바꾸면 같이 바꿔 주세요.",
            ConfigValueRule.decimalBetween("0", "1000"), "0.30", null, false),
    PRICE_GOOGLE_OUTPUT_PER_1M(ConfigGroup.AI_COST, "Google 출력 단가 (USD / 100만 토큰)",
            "호출 기록의 추정 비용을 계산할 때 써요. 생각 토큰도 출력 단가로 계산해요. 모델을 바꾸면 같이 바꿔 주세요.",
            ConfigValueRule.decimalBetween("0", "1000"), "2.50", null, false),

    URGENT_ALERT_ENABLED(ConfigGroup.ALERT, "긴급 알림 보내기",
            "끄면 긴급 알림 발송을 쉬어요. 다시 켜면 그동안 쌓인 긴급 소식을 묶어서 알려요.",
            ConfigValueRule.toggle(), "true", null, false),

    // 이상 감지 (#167): 출처별 기준 조정은 출처 상태 화면 (여기 값은 기본값)
    HEALTH_CHECK_ENABLED(ConfigGroup.HEALTH, "이상 감지 켜기",
            "끄면 출처 수집 이상 판정을 쉬어요. 이미 있는 감지 항목은 그대로 남아요.",
            ConfigValueRule.toggle(), "true", null, false),
    HEALTH_STALL_EXPECTED_COUNT(ConfigGroup.HEALTH, "멈춤 판정 기대 건수 (건)",
            "평소라면 이만큼 새 글이 왔어야 하는데 하나도 없으면 멈춤으로 봐요. 5건이면 우연히 0건일 확률이 약 0.7%예요.",
            ConfigValueRule.decimalBetween("1", "100"), "5", null, false),
    HEALTH_STALL_MINIMUM_HOURS(ConfigGroup.HEALTH, "멈춤 판정 최소 시간 (시간)",
            "새 글이 없는 시간이 이보다 짧으면 멈춤으로 보지 않아요. 수집 주기의 3배보다 짧아도 보지 않아요.",
            ConfigValueRule.integerBetween(1, 168), "6", null, false),
    HEALTH_STALL_MAXIMUM_HOURS(ConfigGroup.HEALTH, "멈춤 최대 대기 시간 (시간)",
            "기준선이 아직 없거나 드문 출처도 이 시간 동안 새 글이 없으면 멈춤으로 봐요. 0 이면 이 기준을 쓰지 않아요.",
            ConfigValueRule.integerBetween(0, 8760), "720", null, false),
    HEALTH_FAILURE_CONSECUTIVE_COUNT(ConfigGroup.HEALTH, "수집 실패 연속 횟수 (회)",
            "배포 중단을 뺀 수집 실패(응답 오류·시간 초과·형식 읽기 실패)가 이만큼 이어지면 알려요.",
            ConfigValueRule.integerBetween(2, 100), "3", null, false),
    HEALTH_NOT_RUNNING_HOURS(ConfigGroup.HEALTH, "수집 안 돎 판정 시간 (시간)",
            "켜진 출처가 이 시간 동안 수집을 한 번도 못 끝내면 알려요. 수집 주기의 3배보다 짧으면 주기의 3배를 써요.",
            ConfigValueRule.integerBetween(1, 336), "24", null, false),
    HEALTH_FORMAT_REJECT_PERCENT(ConfigGroup.HEALTH, "못 읽은 항목 비율 (%)",
            "최근 수집 3회에서 받은 항목 중 제목·링크·날짜를 못 읽은 비율이 이 값 이상이면 형식 변경으로 봐요.",
            ConfigValueRule.integerBetween(1, 100), "50", null, false),
    HEALTH_SURGE_MULTIPLIER(ConfigGroup.HEALTH, "새 글 폭증 배수 (배)",
            "최근 6시간 새 글이 평소 기대 건수의 이 배수 이상이면 폭증으로 봐요.",
            ConfigValueRule.decimalBetween("2", "100"), "5", null, false),
    HEALTH_SURGE_MINIMUM_COUNT(ConfigGroup.HEALTH, "새 글 폭증 최소 건수 (건)",
            "최근 6시간 새 글이 이보다 적으면 배수가 커도 폭증으로 보지 않아요.",
            ConfigValueRule.integerBetween(5, 10000), "30", null, false),
    // 서버 오류 감시 (#267)
    HEALTH_SERVER_ERROR_COUNT(ConfigGroup.HEALTH, "서버 ERROR 로그 기준 (건/60분)",
            "최근 60분 ERROR 로그가 이 건수 이상이면 알려요.",
            ConfigValueRule.integerBetween(1, 10000), "10", null, false),
    HEALTH_SERVER_HTTP_FAILURE_COUNT(ConfigGroup.HEALTH, "5xx 응답 기준 (건/60분)",
            "최근 60분 5xx 응답이 이 건수 이상이면 알려요.",
            ConfigValueRule.integerBetween(1, 10000), "5", null, false),
    HEALTH_SCHEDULED_TASK_FAILURE_COUNT(ConfigGroup.HEALTH, "스케줄 작업 실패 기준 (건/60분)",
            "최근 60분 주기 작업 실패가 이 건수 이상이면 알려요.",
            ConfigValueRule.integerBetween(1, 10000), "1", null, false),
    HEALTH_AI_FAILURE_PERCENT(ConfigGroup.HEALTH, "AI 호출 실패율 기준 (%)",
            "최근 6시간 AI 호출이 20건 이상이고 실패율이 이 값 이상이면 알려요.",
            ConfigValueRule.integerBetween(1, 100), "50", null, false),
    OPERATOR_ALERT_ENABLED(ConfigGroup.HEALTH, "운영자 알림 보내기",
            "끄면 등록한 기기로 알림을 보내지 않아요. 관리자 화면 신호는 그대로 보여요.",
            ConfigValueRule.toggle(), "true", null, false),
    OPERATOR_ALERT_COOLDOWN_MINUTES(ConfigGroup.HEALTH, "회복 뒤 다시 알림 간격 (분)",
            "회복했다가 이 시간 안에 다시 생기면 바로 알리지 않아요. 이어지는 이상과 회복은 09시 이후 하루 1번 묶어 알려요.",
            ConfigValueRule.integerBetween(10, 10080), "360", null, false),
    OPERATOR_ALERT_HOURLY_LIMIT(ConfigGroup.HEALTH, "한 시간 알림 상한 (통)",
            "한 시간에 보내는 운영자 알림 수의 상한이에요. 넘으면 다음 판정 때 묶어서 보내요.",
            ConfigValueRule.integerBetween(1, 60), "6", null, false),
    // 저장 값: "공개키.개인키" (P-256 base64url), 서버가 처음 등록 때 만듦. 바꾸면 등록한 기기를 다시 등록해야 함
    OPERATOR_ALERT_VAPID_KEY_PAIR(ConfigGroup.HEALTH, "운영자 알림 서버 키",
            "브라우저 알림을 보낼 때 서버를 증명하는 키예요. 이상 감지 화면에서 처음 기기를 등록할 때 서버가 만들어요.",
            ConfigValueRule.secret(400), "", null, true),


    // 같은 사건 묶기 (#163): 기본값 근거는 운영 사본 실측 (docs/superpowers/specs/2026-11-29-story-clustering-design.md)
    STORY_CLUSTERING_ENABLED(ConfigGroup.STORY, "같은 사건 자동 묶기",
            "끄면 새 기사를 묶지도, 후보로 올리지도 않아요. 이미 묶은 묶음은 그대로 보여요.",
            ConfigValueRule.toggle(), "true", null, false),
    STORY_AUTO_SAME_SUBJECT_SIMILARITY(ConfigGroup.STORY, "같은 이름 바로 묶기 기준",
            "제목 속 회사·제품 이름이 같고 제목 유사도가 이 값 이상이면 바로 묶어요 (0~1).",
            ConfigValueRule.decimalBetween("0", "1"), "0.70", null, false),
    STORY_AUTO_SIMILARITY(ConfigGroup.STORY, "제목만으로 바로 묶기 기준",
            "이름이 달라도 제목 유사도가 이 값 이상이면 바로 묶어요 (0~1).",
            ConfigValueRule.decimalBetween("0", "1"), "0.85", null, false),
    STORY_CANDIDATE_SAME_SUBJECT_SIMILARITY(ConfigGroup.STORY, "같은 이름 후보 기준",
            "이름이 같고 제목 유사도가 이 값 이상이면 후보로 올려요 (0~1).",
            ConfigValueRule.decimalBetween("0", "1"), "0.65", null, false),
    STORY_CANDIDATE_SIMILARITY(ConfigGroup.STORY, "같은 매체 후보 기준",
            "같은 매체 기사끼리 제목 유사도가 이 값 이상이면 후보로 올려요 (0~1).",
            ConfigValueRule.decimalBetween("0", "1"), "0.80", null, false),
    STORY_CANDIDATE_OTHER_PUBLISHER_SIMILARITY(ConfigGroup.STORY, "다른 매체 후보 기준",
            "다른 매체 기사끼리 제목 유사도가 이 값 이상이면 후보로 올려요 (0~1). 영어·한글 이름이 달라도 같은 사건을 찾아요.",
            ConfigValueRule.decimalBetween("0", "1"), "0.75", null, false),

    // 보안 논문 (#193): 초록 요약 처리량, 국내 KCI 수집 설정
    PAPER_SUMMARY_BATCH_SIZE(ConfigGroup.PAPER, "논문 요약 한 틱 건수",
            "논문 요약 틱 한 번에 요약할 논문 수예요 (호출 한 번에 1편).",
            ConfigValueRule.integerBetween(1, 100), "10", null, false),
    PAPER_SUMMARY_DAILY_LIMIT(ConfigGroup.PAPER, "논문 요약 하루 상한",
            "하루(서울 날짜)에 논문 초록을 요약하는 AI 호출의 최대 수예요. 넘으면 남은 논문은 다음 날 요약해요. 0 이면 요약하지 않아요.",
            ConfigValueRule.integerBetween(0, 10000), "200", null, false),
    // 초록 없음 논문 초록 다시 받기 (#221, #225): 요청 간격(논문 사이 2초, arXiv 3.1초)은 운영 설정에 고정, 한 틱 시간 상한도 운영 설정
    PAPER_ABSTRACT_BACKFILL_BATCH_SIZE(ConfigGroup.PAPER, "초록 다시 받기 한 틱 건수",
            "초록 다시 받기 틱 한 번에 초록을 찾아볼 최대 논문 수예요. 요청 간격 때문에 한 틱 시간 상한에 닿으면 남은 논문은 다음 틱에 받아요.",
            ConfigValueRule.integerBetween(1, 500), "10", null, false),
    PAPER_ABSTRACT_BACKFILL_DAILY_LIMIT(ConfigGroup.PAPER, "초록 다시 받기 하루 상한",
            "하루(서울 날짜)에 초록을 찾아볼 최대 논문 수예요. 관리자가 직접 다시 받은 논문도 함께 세요. 0 이면 다시 받지 않아요.",
            ConfigValueRule.integerBetween(0, 10000), "300", null, false),
    PAPER_ABSTRACT_BACKFILL_PENDING_CEILING(ConfigGroup.PAPER, "초록 다시 받기를 쉬는 요약 대기 건수",
            "요약 대기 논문이 이 수 이상이면 초록 다시 받기를 쉬어요. 받은 학회 초록은 요약한 뒤 지우므로, 요약이 따라오는 만큼만 받아요.",
            ConfigValueRule.integerBetween(1, 10000), "30", null, false),
    // 공공데이터포털 KCI 논문정보서비스 인증키 (개발계정 하루 5,000건)
    KCI_API_KEY(ConfigGroup.PAPER, "KCI 논문정보 API 키",
            "공공데이터포털에서 받은 KCI 논문정보서비스 인증키예요. 없으면 KCI 출처는 수집하지 않고 논문 화면에 '키 필요'로 보여요.",
            ConfigValueRule.secret(500), "", null, false),
    // KCI 학술지 ID (sereId, 쉼표 구분): KCI 기관정보 서비스의 기관학술지 조회로 확인
    KCI_JOURNAL_IDS(ConfigGroup.PAPER, "KCI 학술지 ID 목록",
            "수집할 국내 보안 학술지의 KCI 학술지 ID(sereId)를 쉼표로 적어 주세요. 비어 있으면 KCI 출처는 수집하지 않아요.",
            ConfigValueRule.optionalText(500), "", null, false),

    // 앱 광고 원격 끄기 (#231): 앱은 GET /api/v1/ads/config 로 읽고, 꺼져 있으면 동의 창·광고 요청 모두 하지 않음
    AD_ENABLED(ConfigGroup.APP_AD, "앱 광고 보이기",
            "끄면 앱이 광고를 부르지 않고 동의 창도 띄우지 않아요. 앱은 다음 실행 때 바뀐 값을 읽어요.",
            ConfigValueRule.toggle(), "false", null, false),

    // 로그인 (#127): 계정 기능 전체 스위치 (앱은 GET /api/v1/auth/providers 의 isAccountFeatureEnabled 로 읽음)
    ACCOUNT_FEATURES_ENABLED(ConfigGroup.ACCOUNT, "계정 기능 보이기",
            "켜면 앱이 저장·좋아요 버튼과 로그인 화면을 보여요. 방침·스토어 선언을 갱신하고 세 가지 로그인을 확인한 뒤에 켜 주세요.",
            ConfigValueRule.toggle(), "false", null, false),
    FOLLOWED_STORY_ALERT_ENABLED(ConfigGroup.ACCOUNT, "관심 사안 후속 알림 보내기",
            "켜면 관심 있어요를 누른 사안에 새 소식이 들어올 때 알려요 (사안당 하루 1번). 계정 기능을 열고 지표를 확인한 뒤에 켜 주세요.",
            ConfigValueRule.toggle(), "false", null, false),
    CVE_CHANGE_ALERT_ENABLED(ConfigGroup.ACCOUNT, "구독 CVE 변경 알림 보내기",
            "켜면 사용자가 변경 알림을 켠 CVE의 점수·악용 확인 등재·영향 버전 변경을 알려요. 구독한 사람에게만 보내요.",
            ConfigValueRule.toggle(), "true", null, false),
    ACCOUNT_ALERT_DAILY_PUSH_LIMIT(ConfigGroup.ACCOUNT, "계정 알림 하루 상한",
            "구독 CVE 변경과 관심 사안 후속을 합쳐 한 계정에 하루(서울 날짜) 보내는 푸시의 최대 수예요. 넘친 것은 다음 날 아침 1통으로 묶어 알려요.",
            ConfigValueRule.integerBetween(1, 100), "10", null, false),
    INACTIVE_ACCOUNT_PUSH_ENABLED(ConfigGroup.ACCOUNT, "계정 정리 예정 알림 보내기",
            "2년 동안 접속하지 않아 정리를 30일 앞둔 계정의 알림 기기에 1번 알려요. 개인정보처리방침에 안내한 알림이라 평소에는 켜 두세요.",
            ConfigValueRule.toggle(), "true", null, false),
    AUTH_KAKAO_ENABLED(ConfigGroup.ACCOUNT, "카카오 로그인 보이기",
            "끄면 카카오 로그인만 숨겨요 (장애 때). 운영 설정에 카카오 키와 서비스 계정이 없으면 켜도 보이지 않아요.",
            ConfigValueRule.toggle(), "true", null, false),
    // 로그인 (#127): Android Apple 은 Firebase 웹 흐름 (Apple Services ID·키·Firebase Apple 설정이 끝난 뒤 켬)
    AUTH_APPLE_ON_ANDROID_ENABLED(ConfigGroup.ACCOUNT, "Android 에서 Apple 로그인 보이기",
            "켜면 Android 앱 로그인 시트에 Apple 버튼이 보여요. Apple Services ID·키를 Firebase 에 넣고 테스트 빌드에서 로그인을 확인한 뒤에 켜 주세요. iOS 는 늘 보여요.",
            ConfigValueRule.toggle(), "false", null, false);

    private final ConfigGroup group;
    // 화면 표시 이름·설명 (해요체)
    private final String label;
    private final String description;
    private final ConfigValueRule valueRule;
    // 설정 저장소·운영 설정에 값이 없을 때 쓰는 값 (SECRET 은 빈 값 = 없음)
    private final String defaultValue;
    // 같은 값을 받는 운영 설정 키 (application.yml, 없으면 null)
    private final String propertyName;
    // 전용 화면(AI 키)에서만 바꾸는 설정: 일반 설정 화면은 읽기 전용으로 보여 줌
    private final boolean isManagedOnDedicatedScreen;

    ConfigKey(ConfigGroup group, String label, String description, ConfigValueRule valueRule, String defaultValue,
              String propertyName, boolean isManagedOnDedicatedScreen) {
        this.group = group;
        this.label = label;
        this.description = description;
        this.valueRule = valueRule;
        this.defaultValue = defaultValue;
        this.propertyName = propertyName;
        this.isManagedOnDedicatedScreen = isManagedOnDedicatedScreen;
    }

    public ConfigValueType getValueType() {
        return valueRule.valueType();
    }

    public boolean isSecret() {
        return valueRule.valueType() == ConfigValueType.SECRET;
    }
}
