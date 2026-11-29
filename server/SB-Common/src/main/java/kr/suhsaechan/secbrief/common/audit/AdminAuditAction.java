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
    LOG_DOWNLOAD("로그 내려받기", "LOG"),
    STORY_PROPOSAL_APPROVE("묶음 후보 묶기", "STORY_PROPOSAL"),
    STORY_PROPOSAL_IGNORE("묶음 후보 무시", "STORY_PROPOSAL"),
    STORY_SPLIT("묶음에서 기사 나누기", "STORY"),
    STORY_MERGE("묶음 합치기", "STORY"),
    STORY_LEAD_CHANGE("묶음 대표 바꾸기", "STORY"),
    STORY_RECHECK("묶기 판정 다시 하기", "STORY");

    private final String label;
    private final String targetType;
}
