package kr.suhsaechan.secbrief.common.review;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 종류 code > 처리기 (스프링 빈 전부): 같은 code 처리기가 2개면 기동 실패
 * review_kind 행은 있는데 처리기가 없는 종류는 처리 메뉴 없이 목록만 보임
 */
@Slf4j
@Component
public class ReviewKindHandlerRegistry {

    private final Map<String, ReviewKindHandler> handlerByKindCode;

    public ReviewKindHandlerRegistry(List<ReviewKindHandler> handlers) {
        this.handlerByKindCode = handlers.stream()
                .collect(Collectors.toUnmodifiableMap(ReviewKindHandler::getKindCode, Function.identity(), (first, second) -> {
                    throw new IllegalStateException("duplicate review kind handler: " + first.getKindCode());
                }));
        log.info("[review queue] handlers registered : kinds={}", handlerByKindCode.keySet().stream().sorted().toList());
    }

    public Optional<ReviewKindHandler> find(String kindCode) {
        return Optional.ofNullable(handlerByKindCode.get(kindCode));
    }
}
