package kr.suhsaechan.secbrief.advisory.policy;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 해요체 문장 검사 (기사 브리핑·논문 요약·트렌드 단락 공통): 문장 끝 "~요" 확인
 * 개조식("~함", "~음", "~됨")·신문 제목("~공개")·합쇼체("~습니다")는 통과하지 않음
 */
public final class PoliteSentencePolicy {

    // 해요체 문장 끝: "~요" 뒤 마침표·느낌표·물음표 1개까지
    private static final Pattern POLITE_SENTENCE_ENDING = Pattern.compile("요[.!?]?$");
    // 한국어 문장 끝 (한글 뒤의 마침표·물음표·느낌표 + 공백): 버전 숫자 사이의 점은 문장 끝이 아님
    private static final Pattern SENTENCE_BOUNDARY = Pattern.compile("(?<=[가-힣])[.!?]\\s+");

    private PoliteSentencePolicy() {
    }

    /** 문장 1개가 해요체로 끝나는지 */
    public static boolean isPoliteSentence(String sentence) {
        return POLITE_SENTENCE_ENDING.matcher(sentence.strip()).find();
    }

    /** 글 > 문장 목록 (한국어 문장 끝 기준) */
    public static String[] splitSentences(String text) {
        return SENTENCE_BOUNDARY.split(text.strip());
    }

    /** 해요체로 끝나지 않는 첫 문장 (모두 해요체면 빈 값) */
    public static Optional<String> findNonPoliteSentence(String text) {
        for (String sentence : splitSentences(text)) {
            if (!sentence.isBlank() && !isPoliteSentence(sentence)) {
                return Optional.of(sentence.strip());
            }
        }
        return Optional.empty();
    }
}
