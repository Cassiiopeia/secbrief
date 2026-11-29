package kr.suhsaechan.secbrief.web.controller;

import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.dto.CatalogTagsResponse;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 분류 태그 API (인증 없음): 기술 분야·생태계·제품·인기 묶음 목록, ETag = 판 (같으면 304)
 * 약한 ETag 로 응답: Tomcat 은 강한 ETag 응답을 gzip 하지 않음 (noCompressionStrongETag, #170)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/catalog")
public class CatalogController {

    // 약한 ETag 접두어 (RFC 9110 약한 비교: W/"v" 와 "v" 는 같은 판)
    private static final String WEAK_ENTITY_TAG_PREFIX = "W/";
    private static final String ENTITY_TAG_LIST_DELIMITER = ",";

    private final TagCatalogProvider tagCatalogProvider;

    @GetMapping("/tags")
    public ResponseEntity<ApiResponse<CatalogTagsResponse>> getCatalogTags(
            @RequestHeader(name = "If-None-Match", required = false) String ifNoneMatch) {
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        String opaqueTag = "\"" + catalog.getVersion() + "\"";
        String weakEntityTag = WEAK_ENTITY_TAG_PREFIX + opaqueTag;
        if (hasMatchingEntityTag(ifNoneMatch, opaqueTag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(weakEntityTag).build();
        }
        return ResponseEntity.ok().eTag(weakEntityTag).body(ApiResponse.of(CatalogTagsResponse.from(catalog)));
    }

    /**
     * If-None-Match <-> 현재 판 약한 비교 (이전 앱의 강한 "v", 새 W/"v", 쉼표 목록 모두 허용)
     */
    private static boolean hasMatchingEntityTag(String ifNoneMatch, String opaqueTag) {
        if (ifNoneMatch == null) {
            return false;
        }
        for (String candidateTag : ifNoneMatch.split(ENTITY_TAG_LIST_DELIMITER)) {
            String trimmedTag = candidateTag.trim();
            if (trimmedTag.startsWith(WEAK_ENTITY_TAG_PREFIX)) {
                trimmedTag = trimmedTag.substring(WEAK_ENTITY_TAG_PREFIX.length());
            }
            if (trimmedTag.equals(opaqueTag)) {
                return true;
            }
        }
        return false;
    }
}
