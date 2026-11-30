package kr.suhsaechan.secbrief.common.review;

import java.util.List;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;

/**
 * 처리 동작 1개 (처리 메뉴 폼 1개): code, 폼 제목(null 이면 없음), 칸, 버튼 글자·모양, 확인 창(제목·버튼·문구), 처리한 표의 결과 이름, 감사 동작, 무시인지
 * 확인 문구 자리표시 3개: {name} 대상 표기, {evidenceCount} 근거 수, {ignoreDays} 종류의 무시 기한(일)
 */
public record ReviewAction(String code, String title, List<ReviewActionField> fields, String buttonLabel,
                           ReviewButtonTone buttonTone, String confirmTitle, String confirmLabel, String confirmMessage,
                           String resultLabel, AdminAuditAction auditAction, boolean isIgnore, String ignoredMessage) {

    // 무시 동작 code (모든 종류 공통, 처리기 handle 을 부르지 않고 공통이 처리)
    public static final String IGNORE_CODE = "ignore";

    /** 처리기가 실행하는 동작 */
    public static ReviewAction of(String code, String title, List<ReviewActionField> fields, String buttonLabel,
                                  ReviewButtonTone buttonTone, String confirmTitle, String confirmLabel, String confirmMessage,
                                  String resultLabel, AdminAuditAction auditAction) {
        return new ReviewAction(code, title, List.copyOf(fields), buttonLabel, buttonTone, confirmTitle, confirmLabel,
                confirmMessage, resultLabel, auditAction, false, null);
    }

    /** 무시 (공통 처리, 종류의 무시 기한): 확인 문구 + 처리 뒤 안내 문구({name}) */
    public static ReviewAction ignore(String confirmTitle, String confirmMessage, String ignoredMessage,
                                      AdminAuditAction auditAction) {
        return new ReviewAction(IGNORE_CODE, null, List.of(), "무시", ReviewButtonTone.GHOST, confirmTitle, "무시",
                confirmMessage, "무시", auditAction, true, ignoredMessage);
    }
}
