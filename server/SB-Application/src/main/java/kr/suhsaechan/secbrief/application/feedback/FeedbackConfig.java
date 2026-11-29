package kr.suhsaechan.secbrief.application.feedback;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 제보 설정 등록 (FeedbackProperties)
 */
@Configuration
@EnableConfigurationProperties(FeedbackProperties.class)
public class FeedbackConfig {
}
