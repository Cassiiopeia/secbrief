package kr.suhsaechan.secbrief.web.config;

import kr.suhsaechan.secbrief.web.errorwatch.ScheduledTaskErrorHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.task.ThreadPoolTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 주기 작업(@Scheduled) 켜기와 실행기 2개 (#225): 기본(기사·알림·정리, spring.task.scheduling) · 논문(PaperScheduler 전용)
 * 논문 요약·초록 다시 받기가 길어져도 기사 작업이 밀리지 않게 나눔, 같은 작업은 fixedDelay 라 겹쳐 돌지 않음
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {

    // @Scheduled(scheduler = ...) 에 적는 논문 실행기 빈 이름
    public static final String PAPER_TASK_SCHEDULER = "paperTaskScheduler";
    // 논문 실행기 스레드 이름 앞부분 (로그에서 기본 실행기 scheduling-N 과 구분)
    private static final String PAPER_THREAD_NAME_PREFIX = "paper-scheduling-";

    /** 기본 실행기: 빈 이름 taskScheduler 를 @Scheduled 가 기본으로 씀 (직접 만들면 Boot 자동 구성이 빠지므로 같은 설정으로 만듦) */
    @Bean
    public ThreadPoolTaskScheduler taskScheduler(ThreadPoolTaskSchedulerBuilder threadPoolTaskSchedulerBuilder,
            ScheduledTaskErrorHandler scheduledTaskErrorHandler) {
        return withErrorHandler(threadPoolTaskSchedulerBuilder.build(), scheduledTaskErrorHandler);
    }

    /** 논문 실행기: 수집·요약·초록 다시 받기·트렌드·묶음 알림 틱이 서로도 덜 기다리게 풀 크기 설정 */
    @Bean(PAPER_TASK_SCHEDULER)
    public ThreadPoolTaskScheduler paperTaskScheduler(ThreadPoolTaskSchedulerBuilder threadPoolTaskSchedulerBuilder,
            @Value("${secbrief.paper.scheduler-pool-size}") int paperSchedulerPoolSize,
            ScheduledTaskErrorHandler scheduledTaskErrorHandler) {
        return withErrorHandler(threadPoolTaskSchedulerBuilder.poolSize(paperSchedulerPoolSize)
                .threadNamePrefix(PAPER_THREAD_NAME_PREFIX)
                .build(), scheduledTaskErrorHandler);
    }

    // 주기 작업 실패를 한곳에서 기록 (#293)
    private static ThreadPoolTaskScheduler withErrorHandler(ThreadPoolTaskScheduler scheduler,
            ScheduledTaskErrorHandler scheduledTaskErrorHandler) {
        scheduler.setErrorHandler(scheduledTaskErrorHandler);
        return scheduler;
    }
}
