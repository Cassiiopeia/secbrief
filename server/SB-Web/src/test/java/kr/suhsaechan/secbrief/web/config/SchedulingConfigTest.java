package kr.suhsaechan.secbrief.web.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import kr.suhsaechan.secbrief.web.scheduler.PaperScheduler;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.context.ActiveProfiles;

/**
 * 주기 작업 실행기 2개 (#225): 기본 실행기(기사 틱) 1 스레드 · 논문 실행기 3 스레드, 논문 틱 5개는 모두 논문 실행기
 * 풀이 2개 이상이어도 같은 틱이 겹쳐 돌지 않게 모든 틱은 fixedDelay (끝난 뒤 다음 틱 예약)
 */
@SpringBootTest
@ActiveProfiles("test")
class SchedulingConfigTest extends PostgresContainerTestSupport {

    // 주기 작업 클래스 패키지 (server/CLAUDE.md: 주기 작업은 web.scheduler)
    private static final String SCHEDULER_PACKAGE = "kr.suhsaechan.secbrief.web.scheduler";

    @Autowired
    @Qualifier("taskScheduler")
    private ThreadPoolTaskScheduler taskScheduler;
    @Autowired
    @Qualifier(SchedulingConfig.PAPER_TASK_SCHEDULER)
    private ThreadPoolTaskScheduler paperTaskScheduler;

    @Test
    void paperTicksRunOnSeparateSchedulerFromArticleTicks() {
        assertThat(taskScheduler).isNotSameAs(paperTaskScheduler);
        assertThat(taskScheduler.getThreadNamePrefix()).isEqualTo("scheduling-");
        assertThat(paperTaskScheduler.getThreadNamePrefix()).isEqualTo("paper-scheduling-");
        assertThat(paperTaskScheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(3);
        assertThat(taskScheduler.getScheduledThreadPoolExecutor().getCorePoolSize()).isEqualTo(1);
    }

    @Test
    void everyPaperTickUsesPaperSchedulerWithFixedDelay() {
        List<Scheduled> paperTicks = Arrays.stream(PaperScheduler.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(Scheduled.class))
                .filter(scheduled -> scheduled != null)
                .toList();

        assertThat(paperTicks).hasSize(5);
        // fixedDelay = 끝난 뒤 다음 틱 예약 (같은 틱이 겹쳐 돌지 않음)
        assertThat(paperTicks).allSatisfy(scheduled -> {
            assertThat(scheduled.scheduler()).isEqualTo(SchedulingConfig.PAPER_TASK_SCHEDULER);
            assertThat(scheduled.fixedDelayString()).isNotEmpty();
            assertThat(scheduled.fixedRateString()).isEmpty();
            assertThat(scheduled.cron()).isEmpty();
        });
    }

    @Test
    void everyTickUsesFixedDelaySoSameTickNeverOverlaps() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        List<Scheduled> allTicks = scanner.findCandidateComponents(SCHEDULER_PACKAGE).stream()
                .map(beanDefinition -> ClassUtils.resolveClassName(beanDefinition.getBeanClassName(), getClass().getClassLoader()))
                .flatMap(schedulerClass -> Arrays.stream(schedulerClass.getDeclaredMethods()))
                .map(method -> method.getAnnotation(Scheduled.class))
                .filter(scheduled -> scheduled != null)
                .toList();

        assertThat(allTicks).hasSizeGreaterThan(5);
        assertThat(allTicks).allSatisfy(scheduled -> {
            assertThat(scheduled.fixedDelayString()).isNotEmpty();
            assertThat(scheduled.fixedRateString()).isEmpty();
            assertThat(scheduled.cron()).isEmpty();
        });
    }
}
