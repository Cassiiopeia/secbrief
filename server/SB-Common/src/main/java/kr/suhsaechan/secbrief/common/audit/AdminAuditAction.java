package kr.suhsaechan.secbrief.common.audit;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 관리자 동작 종류 (admin_audit_log.action 값 = 이름): 화면 표시 이름, 대상 종류
 */
@Getter
@RequiredArgsConstructor
public enum AdminAuditAction {
    LOGIN_SUCCESS("로그인", "ADMIN"),
    LOGIN_LOCKED("로그인 잠금", "ADMIN"),
    PASSWORD_CHANGE("비밀번호 변경", "ADMIN"),
    CONFIG_UPDATE("설정 변경", "CONFIG"),
    CONFIG_RESET("설정 기본값 복원", "CONFIG"),
    AI_KEY_ADD("AI 키 추가", "AI_KEY"),
    AI_KEY_REMOVE("AI 키 삭제", "AI_KEY"),
    AI_KEY_MOVE("AI 키 우선순위 변경", "AI_KEY"),
    AI_KEY_TOGGLE("AI 키 켜기·끄기", "AI_KEY"),
    AI_KEY_REPLACE("AI 키 값 교체", "AI_KEY"),
    AI_KEY_RENAME("AI 키 별명 변경", "AI_KEY"),
    SOURCE_UPDATE("출처 설정 변경", "SOURCE"),
    NOTICE_CREATE("공지사항 올리기", "NOTICE"),
    NOTICE_UPDATE("공지사항 고치기", "NOTICE"),
    NOTICE_PIN("공지사항 고정 바꾸기", "NOTICE"),
    NOTICE_DELETE("공지사항 삭제", "NOTICE"),
    NOTICE_IMAGE_CLEANUP("공지 이미지 정리", "NOTICE"),
    FEEDBACK_HANDLING_CHANGE("제보 상태·메모 바꾸기", "FEEDBACK"),
    FEEDBACK_CATEGORY_CREATE("제보 종류 추가", "FEEDBACK_CATEGORY"),
    FEEDBACK_CATEGORY_UPDATE("제보 종류 고치기", "FEEDBACK_CATEGORY"),
    CATALOG_TAG_CREATE("분류 항목 추가", "CATALOG_TAG"),
    CATALOG_TAG_UPDATE("분류 항목 고치기", "CATALOG_TAG"),
    CATALOG_TAG_VISIBILITY("분류 항목 보이기·숨기기", "CATALOG_TAG"),
    CATALOG_RECLASSIFY("기사 전체 다시 분류", "CATALOG_TAG"),
    ARTICLE_RESUMMARIZE("기사 다시 요약", "ARTICLE"),
    CATALOG_TOPIC_CREATE("주제 추가", "CATALOG_TOPIC"),
    CATALOG_TOPIC_UPDATE("주제 고치기", "CATALOG_TOPIC"),
    CATALOG_TOPIC_VISIBILITY("주제 보이기·숨기기", "CATALOG_TOPIC"),
    CATALOG_PROPOSAL_APPROVE("분류 후보 승인", "CATALOG_PROPOSAL"),
    CATALOG_PROPOSAL_MERGE("분류 후보 합치기", "CATALOG_PROPOSAL"),
    CATALOG_PROPOSAL_IGNORE("분류 후보 무시", "CATALOG_PROPOSAL"),
    CATALOG_PROPOSAL_COLLECT("제품 후보 모으기", "CATALOG_PROPOSAL"),
    ARTICLE_TOPIC_REANALYZE("일반 주제 AI 다시 판단", "ARTICLE"),
    ARTICLE_TRANSLATION_REANALYZE("번역 없는 해외 기사 다시 번역", "ARTICLE"),
    HEALTH_ALERT_ACKNOWLEDGE("이상 감지 확인", "REVIEW_ITEM"),
    HEALTH_RULE_UPDATE("이상 감지 기준 조정", "HEALTH_RULE"),
    OPERATOR_ALERT_DEVICE_REGISTER("운영자 알림 기기 등록", "OPERATOR_ALERT"),
    OPERATOR_ALERT_DEVICE_REMOVE("운영자 알림 기기 해제", "OPERATOR_ALERT"),
    OPERATOR_ALERT_TEST_SEND("운영자 시험 알림", "OPERATOR_ALERT"),
        LOG_DOWNLOAD("로그 내려받기", "LOG"),
    REVIEW_ITEM_IGNORE("검토 후보 무시", "REVIEW_ITEM"),
    GLOSSARY_DEFINITION_PUBLISH("보안 용어 풀이 공개", "REVIEW_ITEM"),
    GLOSSARY_DEFINITION_REJECT("보안 용어 풀이 반려", "REVIEW_ITEM"),
    SEARCH_QUERY_ALIAS_ADD("검색어 별칭 추가", "REVIEW_ITEM"),
    SEARCH_QUERY_PRODUCT_ADD("검색어로 제품 추가", "REVIEW_ITEM"),
    BRIEF_QUALITY_APPROVE("의심 브리핑 문제 없음", "REVIEW_ITEM"),
    BRIEF_QUALITY_REWRITE("의심 브리핑 다시 쓰기", "REVIEW_ITEM"),
    BRIEF_QUALITY_HIDE("의심 브리핑 숨기기", "REVIEW_ITEM"),
    BRIEF_QUALITY_BATCH_CHECK("브리핑 일괄 품질 점검", "ARTICLE"),
    ARTICLE_BRIEF_HIDE("브리핑 숨기기", "ARTICLE"),
    ARTICLE_BRIEF_SHOW("브리핑 다시 보이기", "ARTICLE"),
    STORY_PAIR_JOIN("같은 사건 후보 묶기", "REVIEW_ITEM"),
    STORY_SPLIT("묶음에서 기사 나누기", "STORY"),
    STORY_MERGE("묶음 합치기", "STORY"),
    STORY_LEAD_CHANGE("묶음 대표 바꾸기", "STORY"),
    STORY_RECHECK("묶기 판정 다시 하기", "STORY"),
    ALERT_MISMATCH_ALIAS_REMOVE("알림 오탐 별칭 빼기", "REVIEW_ITEM"),
    ALERT_MISMATCH_ARTICLE_TAG_REMOVE("알림 오탐 기사 태그 빼기", "REVIEW_ITEM"),
    // 보안 논문 (#193)
    PAPER_SUMMARY_RETRY("논문 다시 요약", "PAPER"),
    PAPER_SUMMARY_TITLE_ONLY("논문 제목·링크만 공개", "PAPER"),
    PAPER_HIDE("논문 숨기기", "PAPER"),
    PAPER_SHOW("논문 다시 보이기", "PAPER"),
    PAPER_TOPIC_CHANGE("논문 분야 바꾸기", "PAPER"),
    PAPER_TREND_GENERATE("논문 트렌드 다시 만들기", "PAPER_TREND"),
    PAPER_TREND_EDIT("논문 트렌드 단락 고치기", "PAPER_TREND"),
    PAPER_TREND_PUBLISH("논문 트렌드 게시", "PAPER_TREND"),
    PAPER_TREND_HIDE("논문 트렌드 숨기기", "PAPER_TREND"),
    PAPER_TOPIC_CREATE("연구 분야 추가", "PAPER_TOPIC"),
    PAPER_TOPIC_UPDATE("연구 분야 고치기", "PAPER_TOPIC"),
    PAPER_SOURCE_ABSTRACT_USE_CHANGE("논문 출처 초록 범위 바꾸기", "SOURCE"),
    // 앱 계정 (#127): 이메일 요청 삭제
    ACCOUNT_DELETE("앱 계정 삭제", "ACCOUNT");

    private final String label;
    private final String targetType;
}
