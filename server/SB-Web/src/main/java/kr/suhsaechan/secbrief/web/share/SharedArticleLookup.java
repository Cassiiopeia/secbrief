package kr.suhsaechan.secbrief.web.share;

import java.util.Optional;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;
import kr.suhsaechan.secbrief.advisory.service.ArticleSharePreviewQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 공유 경로 기사 번호(문자열) > 미리보기 값: 숫자 id 만 조회, 그 밖은 DB 를 거치지 않고 빈 값 (페이지·그림 공통)
 */
@Component
@RequiredArgsConstructor
public class SharedArticleLookup {

    // Long 범위 안 18자리까지, 0 으로 시작하지 않음
    private static final Pattern ARTICLE_ID_PATTERN = Pattern.compile("^[1-9][0-9]{0,17}$");

    private final ArticleSharePreviewQueryService articleSharePreviewQueryService;

    public Optional<ArticleSharePreview> findSharePreview(String articleId) {
        if (!ARTICLE_ID_PATTERN.matcher(articleId).matches()) {
            return Optional.empty();
        }
        return articleSharePreviewQueryService.findSharePreview(Long.parseLong(articleId));
    }
}
