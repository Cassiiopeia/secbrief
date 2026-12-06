package kr.suhsaechan.secbrief.advisory.policy;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * CVE 번호 정리 (순수 함수): 앞뒤 공백·소문자 > 대문자 CVE-YYYY-NNNN, 번호는 4~7자리 (article_cve 트리거와 같은 범위)
 */
public final class CveIdPolicy {

    private static final Pattern CVE_ID = Pattern.compile("^CVE-\\d{4}-\\d{4,7}$");

    private CveIdPolicy() {
    }

    /** 올바른 CVE 번호면 대문자로, 아니면 빈 값 */
    public static Optional<String> normalize(String rawCveId) {
        if (rawCveId == null) {
            return Optional.empty();
        }
        String cveId = rawCveId.strip().toUpperCase(Locale.ROOT);
        return CVE_ID.matcher(cveId).matches() ? Optional.of(cveId) : Optional.empty();
    }
}
