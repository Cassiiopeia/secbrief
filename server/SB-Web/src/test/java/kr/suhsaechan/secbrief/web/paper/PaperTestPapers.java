package kr.suhsaechan.secbrief.web.paper;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperNormalizer;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveOutcome;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.collector.CollectedPaper;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 논문 시험 자료 (직접 지은 제목·초록): 출처별 받은 논문 만들기, 저장, 표 비우기
 */
final class PaperTestPapers {

    // 지어낸 초록 (수치 45.0%, 664 포함: 요약 수치 검증용)
    static final String INVENTED_ABSTRACT = "We study an imaginary defense for a fictional message broker and evaluate it on a "
            + "made-up benchmark. The invented attacker succeeds on 45.0% of trials before the defense and the defense "
            + "blocks 664 synthetic attempts in our toy setting.";

    private final PaperSaveService paperSaveService;
    private final PaperRepository paperRepository;
    private final SourceRepository sourceRepository;
    private final JdbcTemplate jdbcTemplate;

    PaperTestPapers(PaperSaveService paperSaveService, PaperRepository paperRepository, SourceRepository sourceRepository,
                    JdbcTemplate jdbcTemplate) {
        this.paperSaveService = paperSaveService;
        this.paperRepository = paperRepository;
        this.sourceRepository = sourceRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 논문·연결·트렌드·묶음 기록 비우기 (다른 테스트 클래스와 공유하는 표) */
    void clear() {
        jdbcTemplate.update("delete from notification where kind = 'PAPER_DIGEST'");
        jdbcTemplate.update("delete from review_item where kind_code = 'PAPER_SUMMARY'");
        jdbcTemplate.update("delete from paper_trend_week");
        jdbcTemplate.update("delete from paper_source_item");
        jdbcTemplate.update("delete from paper");
    }

    static CollectedPaper arxivPaper(String externalId, String title, Instant publishedAt) {
        return new CollectedPaper(externalId, null, title, List.of("Kim Imaginary", "Lee Fictional"), "arXiv 프리프린트",
                publishedAt, "https://arxiv.org/abs/" + externalId, "http://arxiv.org/licenses/nonexclusive-distrib/1.0/",
                INVENTED_ABSTRACT, true, true, List.of("cs.CR"));
    }

    static CollectedPaper crossrefPaper(String doi, String title, Instant publishedAt, String abstractText) {
        return new CollectedPaper(doi, doi, title, List.of("Park Sample"), "Invented Security Journal", publishedAt,
                "https://doi.org/" + doi, null, abstractText, false, false, List.of());
    }

    PaperSaveOutcome save(String sourceCode, CollectedPaper collectedPaper, Instant collectedAt) {
        Source source = sourceRepository.findByCode(sourceCode).orElseThrow();
        return paperSaveService.saveOrMerge(source, PaperNormalizer.normalize(collectedPaper, collectedAt).orElseThrow(),
                collectedAt);
    }

    Paper findByLandingUrl(String landingUrl) {
        return paperRepository.findAll().stream()
                .filter(paper -> paper.getLandingUrl().equals(landingUrl))
                .findFirst()
                .orElseThrow();
    }
}
