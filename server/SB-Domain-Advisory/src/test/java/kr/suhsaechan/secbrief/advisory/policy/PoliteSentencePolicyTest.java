package kr.suhsaechan.secbrief.advisory.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 해요체 문장 검사: "~요" 끝만 통과, 개조식·합쇼체·신문 제목은 걸림, 글은 문장마다 확인 (버전 숫자 점은 문장 끝 아님)
 */
class PoliteSentencePolicyTest {

    @Test
    void acceptsOnlyPoliteEndings() {
        assertThat(PoliteSentencePolicy.isPoliteSentence("격자 서명 연구가 많았어요.")).isTrue();
        assertThat(PoliteSentencePolicy.isPoliteSentence("새 방어가 통할까요?")).isTrue();
        assertThat(PoliteSentencePolicy.isPoliteSentence("적용 가능하게 함")).isFalse();
        assertThat(PoliteSentencePolicy.isPoliteSentence("두 갈래로 나뉘었음.")).isFalse();
        assertThat(PoliteSentencePolicy.isPoliteSentence("패치를 배포했습니다.")).isFalse();
        assertThat(PoliteSentencePolicy.isPoliteSentence("Example Corp, 보안 서밋 개최")).isFalse();
    }

    @Test
    void findsFirstNonPoliteSentenceInParagraph() {
        assertThat(PoliteSentencePolicy.findNonPoliteSentence("버전 2.4.1 연구가 나왔어요. 다른 연구도 있었어요.")).isEmpty();
        assertThat(PoliteSentencePolicy.findNonPoliteSentence("첫 연구가 나왔어요. 둘째 연구는 확인됨. 셋째도 있었음."))
                .contains("둘째 연구는 확인됨");
    }
}
