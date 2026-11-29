package kr.suhsaechan.secbrief.application.admin.catalog;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTag;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopic;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopicContent;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopicRepository;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주제 관리 (관리자 화면, #144): 목록, 추가, 고치기(code 그대로), 보이기·숨기기(일반은 숨길 수 없음), 별칭 더하기
 * 바꾸면 스냅샷을 바로 버려 AI 선택지·앱 목록에 다음 조회부터 반영
 */
@Service
@RequiredArgsConstructor
public class AdminCatalogTopicService {

    private final CatalogTopicRepository catalogTopicRepository;
    private final TagCatalogProvider tagCatalogProvider;

    /** 전체 (숨긴 주제 포함, 순서대로) */
    @Transactional(readOnly = true)
    public List<CatalogTopic> findAll() {
        return catalogTopicRepository.findAllByOrderByDisplayOrderAscCodeAsc();
    }

    /** 추가: code 모양·중복 > 내용 검증 > 저장 */
    @Transactional
    public CatalogTopic create(String code, CatalogTopicContent content) {
        String normalizedCode = code == null ? "" : code.strip();
        if (!ArticleTopicCode.isValidCode(normalizedCode)) {
            throw new CustomException(ErrorCode.CATALOG_TOPIC_CODE_INVALID);
        }
        if (catalogTopicRepository.findByCode(normalizedCode).isPresent()) {
            throw new CustomException(ErrorCode.CATALOG_TAG_CODE_DUPLICATED);
        }
        CatalogTopic catalogTopic = catalogTopicRepository.save(CatalogTopic.create(normalizedCode, toValidContent(content)));
        tagCatalogProvider.invalidate();
        return catalogTopic;
    }

    @Transactional
    public CatalogTopic update(long catalogTopicId, CatalogTopicContent content) {
        CatalogTopic catalogTopic = findById(catalogTopicId);
        catalogTopic.update(toValidContent(content));
        tagCatalogProvider.invalidate();
        return catalogTopic;
    }

    /** 보이기·숨기기 (숨긴 주제의 기사는 주제 code 를 그대로 가짐, 앱은 일반 그림으로 그림) */
    @Transactional
    public CatalogTopic changeVisible(long catalogTopicId, boolean isVisible) {
        CatalogTopic catalogTopic = findById(catalogTopicId);
        if (!isVisible && ArticleTopicCode.GENERAL.equals(catalogTopic.getCode())) {
            throw new CustomException(ErrorCode.CATALOG_TOPIC_GENERAL_REQUIRED);
        }
        catalogTopic.changeVisible(isVisible);
        tagCatalogProvider.invalidate();
        return catalogTopic;
    }

    /** 별칭 더하기 (후보 합치기): 없는 code 면 합칠 대상 오류 */
    @Transactional
    public CatalogTopic addMatchTerm(String code, String term) {
        CatalogTopic catalogTopic = catalogTopicRepository.findByCode(code)
                .orElseThrow(() -> new CustomException(ErrorCode.CATALOG_PROPOSAL_TARGET_INVALID));
        catalogTopic.addMatchTerm(term);
        tagCatalogProvider.invalidate();
        return catalogTopic;
    }

    private CatalogTopic findById(long catalogTopicId) {
        return catalogTopicRepository.findById(catalogTopicId)
                .orElseThrow(() -> new CustomException(ErrorCode.CATALOG_TAG_NOT_FOUND));
    }

    // 이름 공백 정리·길이 (짧은 이름이 비면 이름), AI 설명 300자
    private static CatalogTopicContent toValidContent(CatalogTopicContent content) {
        String name = content.name() == null ? "" : content.name().strip();
        String shortName = content.shortName() == null || content.shortName().isBlank() ? name : content.shortName().strip();
        if (name.isEmpty() || name.length() > CatalogTag.MAXIMUM_NAME_LENGTH
                || shortName.length() > CatalogTag.MAXIMUM_SHORT_NAME_LENGTH) {
            throw new CustomException(ErrorCode.CATALOG_TAG_NAME_INVALID);
        }
        String aiDescription = content.aiDescription() == null ? "" : content.aiDescription().strip();
        if (aiDescription.length() > CatalogTopic.MAXIMUM_AI_DESCRIPTION_LENGTH) {
            throw new CustomException(ErrorCode.CATALOG_TOPIC_DESCRIPTION_TOO_LONG);
        }
        String matchTerms = content.matchTerms() == null ? "" : content.matchTerms().strip();
        return new CatalogTopicContent(name, shortName, aiDescription, matchTerms, content.displayOrder());
    }
}
