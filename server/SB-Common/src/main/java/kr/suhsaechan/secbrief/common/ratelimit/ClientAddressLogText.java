package kr.suhsaechan.secbrief.common.ratelimit;

import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.text.TextTruncation;

/**
 * 접속 주소 > 로그용 글 (IP 글자 밖의 문자 > ?, 45자 제한): 전달 헤더에서 온 값이라 그대로 남기지 않음
 */
public final class ClientAddressLogText {

    // IPv6 글 최대 길이
    private static final int MAXIMUM_ADDRESS_LENGTH = 45;
    private static final Pattern NOT_ADDRESS_CHARACTER = Pattern.compile("[^0-9a-fA-F.:]");

    private ClientAddressLogText() {
    }

    public static String toLogText(String clientAddress) {
        return TextTruncation.truncateKeepingSurrogatePairs(
                NOT_ADDRESS_CHARACTER.matcher(String.valueOf(clientAddress)).replaceAll("?"), MAXIMUM_ADDRESS_LENGTH);
    }
}
