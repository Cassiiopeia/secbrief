package kr.suhsaechan.secbrief.advisory.catalog;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 분류 이름 비교 값: 소문자 + 공백·가운뎃점·-·_·. 제거 ("악성 코드" = "악성코드", "Node.js" = "nodejs")
 * 후보 중복 막기와 기존 항목(code·이름·짧은 이름·별칭) 일치 확인이 같이 씀
 */
public final class CatalogNameNormalizer {

    // 비교 값 최대 길이 (분류 후보 대상 키 review_item.target_key 안)
    public static final int MAXIMUM_NORMALIZED_LENGTH = 80;
    private static final Pattern IGNORED_CHARACTERS = Pattern.compile("[\\s·ㆍ\\-_.]+");

    private CatalogNameNormalizer() {
    }

    /** 이름 > 비교 값 (null·빈 값은 빈 글자, 80자에서 자름) */
    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String normalizedName = IGNORED_CHARACTERS.matcher(name.strip().toLowerCase(Locale.ROOT)).replaceAll("");
        return normalizedName.length() > MAXIMUM_NORMALIZED_LENGTH
                ? normalizedName.substring(0, MAXIMUM_NORMALIZED_LENGTH) : normalizedName;
    }
}
