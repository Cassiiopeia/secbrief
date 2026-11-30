package kr.suhsaechan.secbrief.operation.alert.webpush;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 웹 알림 설정 값 묶기
 */
@Configuration
@EnableConfigurationProperties(WebPushProperties.class)
public class WebPushConfig {
}
