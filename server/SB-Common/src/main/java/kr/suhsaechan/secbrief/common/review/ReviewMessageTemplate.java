package kr.suhsaechan.secbrief.common.review;

/**
 * 처리 문구 자리표시 채우기 3개: {name} 대상 표기, {evidenceCount} 근거 수, {ignoreDays} 무시 기한(일, 영구면 빈 글자)
 */
public final class ReviewMessageTemplate {

    private ReviewMessageTemplate() {
    }

    public static String fill(String template, String displayName, long evidenceCount, Integer ignoreDays) {
        if (template == null) {
            return null;
        }
        return template.replace("{name}", displayName == null ? "" : displayName)
                .replace("{evidenceCount}", String.valueOf(evidenceCount))
                .replace("{ignoreDays}", ignoreDays == null ? "" : String.valueOf(ignoreDays));
    }
}
