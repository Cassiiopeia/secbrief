package kr.suhsaechan.secbrief.advisory.policy;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * CVE ID 모양 단일 원본: CVE-연도4자리-번호4~7자리, 대문자로 맞춤 (DB article_cve.cve_id, V0.10.5 와 같은 범위)
 */
public final class CveIdPolicy {

    // 글 안에서 CVE ID 찾기·한 개 검증 공통 (대소문자 무시)
    public static final Pattern CVE_ID_PATTERN = Pattern.compile("CVE-\\d{4}-\\d{4,7}", Pattern.CASE_INSENSITIVE);

    private CveIdPolicy() {
    }

    /** 사용자가 보낸 값 1개 > 대문자 CVE ID (앞뒤 공백 무시, 모양이 아니면 빈 값) */
    public static Optional<String> normalize(String rawCveId) {
        if (rawCveId == null) {
            return Optional.empty();
        }
        String stripped = rawCveId.strip();
        return CVE_ID_PATTERN.matcher(stripped).matches() ? Optional.of(stripped.toUpperCase(Locale.ROOT)) : Optional.empty();
    }
}
