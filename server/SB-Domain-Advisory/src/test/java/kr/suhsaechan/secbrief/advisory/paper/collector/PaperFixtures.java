package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.support.SourceFixtures.createSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 논문 수집 테스트 공통: 시험용 고정 응답 읽기, 논문 출처·수집 요청 만들기
 */
final class PaperFixtures {

    private PaperFixtures() {
    }

    static byte[] readFixture(String fileName) {
        try (InputStream stream = PaperFixtures.class.getResourceAsStream("/fixtures/paper/" + fileName)) {
            return stream.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static Source createPaperSource(FeedFormat feedFormat, String feedUrl) {
        Source source = createSource("paper-" + feedFormat.name().toLowerCase(), ArticleKind.PAPER,
                ArticleRegion.OVERSEAS, feedFormat, null);
        ReflectionTestUtils.setField(source, "feedUrl", feedUrl);
        return source;
    }

    static PaperCollectRequest createRequest(Source source, Instant since, Instant now, Set<String> knownExternalIds) {
        return new PaperCollectRequest(source, since, now, knownExternalIds::contains);
    }
}
