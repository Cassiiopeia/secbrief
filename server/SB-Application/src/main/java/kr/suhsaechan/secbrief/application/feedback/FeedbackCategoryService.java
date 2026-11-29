package kr.suhsaechan.secbrief.application.feedback;

import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.feedback.FeedbackCategory;
import kr.suhsaechan.secbrief.member.feedback.FeedbackCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 제보 종류 (서버 데이터): 앱 목록, 접수 시 종류 확인(없으면 기본 종류), 관리자 추가·고치기
 */
@Service
@RequiredArgsConstructor
public class FeedbackCategoryService {

    // 종류 코드 모양: 영어 소문자·숫자·- (첫 글자는 영어), 32자 이하
    private static final Pattern CODE_PATTERN = Pattern.compile("[a-z][a-z0-9-]{0,31}");

    private final FeedbackCategoryRepository feedbackCategoryRepository;
    private final Clock clock;

    /** 앱 목록: 켜진 종류만, 순서대로 */
    @Transactional(readOnly = true)
    public List<FeedbackCategoryRow> findEnabledCategories() {
        return feedbackCategoryRepository.findAllByIsEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .map(FeedbackCategoryRow::from)
                .toList();
    }

    /** 관리자 표: 전부 */
    @Transactional(readOnly = true)
    public List<FeedbackCategory> findAllCategories() {
        return feedbackCategoryRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    /**
     * 접수 종류: 비었으면 기본 종류 (기본 종류가 꺼졌으면 켜진 첫 종류), 있으면 켜진 종류여야 함
     */
    @Transactional(readOnly = true)
    public String toSubmittableCategoryCode(String categoryCode) {
        if (categoryCode == null || categoryCode.isBlank()) {
            return feedbackCategoryRepository.findFirstByIsEnabledTrueAndIsDefaultTrueOrderBySortOrderAsc()
                    .or(() -> feedbackCategoryRepository.findAllByIsEnabledTrueOrderBySortOrderAscIdAsc().stream().findFirst())
                    .map(FeedbackCategory::getCode)
                    .orElseThrow(() -> new CustomException(ErrorCode.FEEDBACK_CATEGORY_NOT_FOUND, "no enabled category"));
        }
        return feedbackCategoryRepository.findByCode(categoryCode.strip())
                .filter(FeedbackCategory::isEnabled)
                .map(FeedbackCategory::getCode)
                .orElseThrow(() -> new CustomException(ErrorCode.FEEDBACK_CATEGORY_NOT_FOUND));
    }

    /** 추가: 코드 모양·중복 > 이름·설명 길이 > 저장 (켜진 상태) */
    @Transactional
    public FeedbackCategory create(String code, FeedbackCategoryForm form) {
        String normalizedCode = code == null ? "" : code.strip();
        if (!CODE_PATTERN.matcher(normalizedCode).matches()) {
            throw new CustomException(ErrorCode.FEEDBACK_CATEGORY_CODE_INVALID);
        }
        if (feedbackCategoryRepository.existsByCode(normalizedCode)) {
            throw new CustomException(ErrorCode.FEEDBACK_CATEGORY_CODE_DUPLICATED);
        }
        FeedbackCategoryForm validForm = toValidForm(form);
        return feedbackCategoryRepository.save(FeedbackCategory.create(normalizedCode, validForm.name(),
                validForm.description(), validForm.sortOrder(), validForm.isBugReport(), clock.instant()));
    }

    /** 고치기: 이름·설명·순서·켜짐·버그 제보 여부 (코드는 그대로, 이미 온 제보는 코드로 이어짐) */
    @Transactional
    public FeedbackCategory update(long categoryId, FeedbackCategoryForm form) {
        FeedbackCategory category = feedbackCategoryRepository.findById(categoryId)
                .orElseThrow(() -> new CustomException(ErrorCode.FEEDBACK_CATEGORY_NOT_FOUND));
        FeedbackCategoryForm validForm = toValidForm(form);
        category.update(validForm.name(), validForm.description(), validForm.sortOrder(), validForm.isEnabled(),
                validForm.isBugReport(), clock.instant());
        return category;
    }

    // 이름 1~40자, 설명 200자 이하 (앞뒤 공백 제거)
    private static FeedbackCategoryForm toValidForm(FeedbackCategoryForm form) {
        String name = form.name() == null ? "" : form.name().strip();
        String description = form.description() == null ? "" : form.description().strip();
        if (name.isEmpty() || name.length() > FeedbackCategoryForm.MAXIMUM_NAME_LENGTH
                || description.length() > FeedbackCategoryForm.MAXIMUM_DESCRIPTION_LENGTH) {
            throw new CustomException(ErrorCode.FEEDBACK_CATEGORY_NAME_INVALID);
        }
        return new FeedbackCategoryForm(name, description, form.sortOrder(), form.isEnabled(), form.isBugReport());
    }
}
