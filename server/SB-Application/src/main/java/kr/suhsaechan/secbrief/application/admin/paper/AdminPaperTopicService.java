package kr.suhsaechan.secbrief.application.admin.paper;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopic;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicRepository;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 연구 분야 관리 (#193): 전체 목록(숨김 포함, 논문 수), 추가, 이름·AI 설명·순서 고치기, 보이기·숨기기
 * 검증 4개: code 모양, code 중복, 이름 1~50자, AI 설명 300자 / 기타(OTHER)는 숨길 수 없음. 바꾼 내용은 감사 기록 (대상 = code)
 */
@Service
@RequiredArgsConstructor
public class AdminPaperTopicService {

    // 분야 code: 영어 대문자로 시작, 대문자·숫자·_ 32자 이내 (앱 API 값)
    private static final Pattern TOPIC_CODE_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]{0,31}$");

    private final PaperTopicRepository paperTopicRepository;
    private final AdminPaperQueryRepository adminPaperQueryRepository;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public List<AdminPaperTopicRow> findAllTopics() {
        Map<String, Long> paperCountByTopicCode = adminPaperQueryRepository.countPapersByTopicCode();
        return paperTopicRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .map(topic -> new AdminPaperTopicRow(topic.getId(), topic.getCode(), topic.getName(), topic.getAiDescription(),
                        topic.isVisible(), topic.getDisplayOrder(), paperCountByTopicCode.getOrDefault(topic.getCode(), 0L),
                        topic.isOther()))
                .toList();
    }

    /** 추가: 검증 > 저장 > 감사 기록 */
    @Transactional
    public PaperTopic create(String code, String name, String aiDescription, Integer displayOrder, String adminUsername) {
        String topicCode = code == null ? "" : code.trim();
        if (!TOPIC_CODE_PATTERN.matcher(topicCode).matches()) {
            throw new CustomException(ErrorCode.PAPER_TOPIC_CODE_INVALID);
        }
        if (paperTopicRepository.existsByCode(topicCode)) {
            throw new CustomException(ErrorCode.PAPER_TOPIC_DUPLICATED);
        }
        PaperTopic topic = paperTopicRepository.save(PaperTopic.create(topicCode, toValidName(name),
                toValidAiDescription(aiDescription), displayOrder == null ? 0 : displayOrder));
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TOPIC_CREATE, topic.getCode(), "name=" + topic.getName());
        return topic;
    }

    /** 이름·AI 설명·순서 고치기 (code 는 그대로) */
    @Transactional
    public PaperTopic update(long topicId, String name, String aiDescription, Integer displayOrder, String adminUsername) {
        PaperTopic topic = findTopic(topicId);
        topic.update(toValidName(name), toValidAiDescription(aiDescription),
                displayOrder == null ? topic.getDisplayOrder() : displayOrder);
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TOPIC_UPDATE, topic.getCode(), "name=" + topic.getName());
        return topic;
    }

    /** 보이기·숨기기: 기타 분야 숨기기는 PAPER_TOPIC_OTHER_LOCKED */
    @Transactional
    public PaperTopic changeVisible(long topicId, boolean isVisible, String adminUsername) {
        PaperTopic topic = findTopic(topicId);
        if (!isVisible && topic.isOther()) {
            throw new CustomException(ErrorCode.PAPER_TOPIC_OTHER_LOCKED);
        }
        topic.changeVisible(isVisible);
        adminAuditService.record(adminUsername, AdminAuditAction.PAPER_TOPIC_UPDATE, topic.getCode(), "visible=" + isVisible);
        return topic;
    }

    private PaperTopic findTopic(long topicId) {
        return paperTopicRepository.findById(topicId).orElseThrow(() -> new CustomException(ErrorCode.PAPER_TOPIC_NOT_FOUND));
    }

    private static String toValidName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > PaperTopic.MAXIMUM_NAME_LENGTH) {
            throw new CustomException(ErrorCode.PAPER_TOPIC_NAME_INVALID);
        }
        return trimmed;
    }

    // AI 설명 300자 초과 > 분류 주제와 같은 안내 코드
    private static String toValidAiDescription(String aiDescription) {
        String trimmed = aiDescription == null ? "" : aiDescription.trim();
        if (trimmed.length() > PaperTopic.MAXIMUM_AI_DESCRIPTION_LENGTH) {
            throw new CustomException(ErrorCode.PAPER_TOPIC_DESCRIPTION_TOO_LONG);
        }
        return trimmed;
    }
}
