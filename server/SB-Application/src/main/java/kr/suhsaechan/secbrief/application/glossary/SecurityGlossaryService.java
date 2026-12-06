package kr.suhsaechan.secbrief.application.glossary;

import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SecurityGlossaryService {
    public static final String REVIEW_KIND = "GLOSSARY_DEFINITION";
    public static final String ADMIN_PATH = "/admin/glossary";
    private static final Set<String> SOURCE_HOSTS = Set.of("terms.tta.or.kr", "www.cisa.gov", "www.kisa.or.kr",
            "www.krcert.or.kr", "nvd.nist.gov", "csrc.nist.gov", "cwe.mitre.org", "www.first.org", "learn.microsoft.com",
            "www.sentinelone.com");

    private final JdbcTemplate jdbc;
    private final ReviewItemRecorder reviews;
    private final Clock clock;

    public List<Term> terms() {
        return jdbc.query("select code, name from security_glossary_term order by name",
                (row, index) -> new Term(row.getString("code"), row.getString("name")));
    }

    public List<PublishedTerm> publishedTerms() {
        // 대기 중인 풀이에는 공개 시각이 없어요. 같은 용어의 기존 공개본은 계속 읽혀요.
        return jdbc.query("""
                select distinct on (term.code) term.code, term.name, term.aliases, definition.definition, definition.source_url
                from security_glossary_term term
                join security_glossary_definition definition on term.code = definition.term_code
                where definition.published_at is not null
                order by term.code, definition.published_at desc, definition.id desc
                """, (row, index) -> new PublishedTerm(row.getString("code"), row.getString("name"),
                List.of(row.getString("aliases").split("\\|")), row.getString("definition"), row.getString("source_url")));
    }

    @Transactional
    public long propose(String code, String definition, String sourceUrl, boolean isAiDraft) {
        String text = definition.strip();
        String url = sourceUrl.strip();
        if (text.isBlank() || text.length() > 400 || url.length() > 800 || !isOfficialSource(url)) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        Term term = terms().stream().filter(candidate -> candidate.code().equals(code)).findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_REQUEST));
        Long id = jdbc.queryForObject("""
                insert into security_glossary_definition (term_code, definition, source_url)
                values (?, ?, ?) returning id
                """, Long.class, term.code(), text, url);
        return reviews.record(new ReviewSignal(REVIEW_KIND, String.valueOf(id), term.name(),
                isAiDraft ? "AI_DRAFT" : "EDITOR_DRAFT", ReviewEvidence.ofCount("definition", text, 1)));
    }

    public Optional<Definition> findDefinition(long id) {
        return jdbc.query("""
                select definition.id, term.name, definition.definition, definition.source_url,
                       definition.published_at is not null as published
                from security_glossary_definition definition
                join security_glossary_term term on term.code = definition.term_code
                where definition.id = ?
                """, (row, index) -> new Definition(row.getLong("id"), row.getString("name"),
                row.getString("definition"), row.getString("source_url"), row.getBoolean("published")), id)
                .stream().findFirst();
    }

    // 공통 검토 큐의 행 잠금·감사 트랜잭션 안에서만 공개돼요.
    void publish(long id) {
        int changed = jdbc.update("update security_glossary_definition set published_at = ? where id = ? and published_at is null",
                OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC), id);
        if (changed != 1) {
            throw new CustomException(ErrorCode.REVIEW_ITEM_NOT_FOUND);
        }
    }

    private static boolean isOfficialSource(String value) {
        try {
            URI uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && SOURCE_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT))
                    && uri.getUserInfo() == null && (uri.getPort() == -1 || uri.getPort() == 443);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public record Term(String code, String name) {}

    public record PublishedTerm(String code, String name, List<String> aliases, String definition, String sourceUrl) {}

    public record Definition(long id, String name, String definition, String sourceUrl, boolean published) {}
}
