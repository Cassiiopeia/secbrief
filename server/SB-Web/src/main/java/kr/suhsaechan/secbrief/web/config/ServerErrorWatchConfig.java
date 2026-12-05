package kr.suhsaechan.secbrief.web.config;

import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorCounter;
import kr.suhsaechan.secbrief.web.filter.ServerErrorStatusFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 5xx 응답 세기 필터 등록: 보안 필터보다 앞에 두어 필터 단계 오류도 셈 (#267)
 */
@Configuration
public class ServerErrorWatchConfig {

    @Bean
    FilterRegistrationBean<ServerErrorStatusFilter> serverErrorStatusFilterRegistration(ServerErrorCounter serverErrorCounter) {
        FilterRegistrationBean<ServerErrorStatusFilter> registration =
                new FilterRegistrationBean<>(new ServerErrorStatusFilter(serverErrorCounter));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }
}
