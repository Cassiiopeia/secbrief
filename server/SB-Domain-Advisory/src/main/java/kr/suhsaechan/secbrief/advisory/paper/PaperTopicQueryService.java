package kr.suhsaechan.secbrief.advisory.paper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTopicChoice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 연구 분야 조회 (paper_topic 원본): 보이는 분야(앱·구독), AI 분야 선택지, 분야 code 확인
 * 행이 10여 개라 매번 읽음 (관리자 변경이 바로 반영)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaperTopicQueryService {

    private final PaperTopicRepository paperTopicRepository;

    /** 전체 분야 (숨긴 분야 포함, 순서대로): 관리자 화면 */
    public List<PaperTopic> findAllTopics() {
        return paperTopicRepository.findAllByOrderByDisplayOrderAscIdAsc();
    }

    /** 보이는 분야 (순서대로): 앱 분야 칩·구독 선택지 */
    public List<PaperTopic> findVisibleTopics() {
        return findAllTopics().stream().filter(PaperTopic::isVisible).toList();
    }

    public List<PaperTopicChoice> findTopicChoices() {
        return findVisibleTopics().stream()
                .map(topic -> new PaperTopicChoice(topic.getCode(), topic.getAiDescription()))
                .toList();
    }

    /** 보이는 분야 code 중 주어진 것만 (모르는·숨긴 code 는 뺌) */
    public Set<String> retainVisibleTopicCodes(Set<String> topicCodes) {
        Set<String> visibleTopicCodes = findVisibleTopics().stream().map(PaperTopic::getCode).collect(Collectors.toSet());
        return topicCodes.stream().filter(visibleTopicCodes::contains).collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
