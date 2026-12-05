package kr.suhsaechan.secbrief.application.retention;

import java.time.Clock;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.member.retention.AppOpenDailyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 앱 열림 1번 세기: 검사 통과한 보고만 (서울 오늘, 코호트, 플랫폼) 행에 +1 (식별값 저장 없음)
 */
@Service
@RequiredArgsConstructor
public class AppOpenRecordService {

    private final AppOpenDailyRepository appOpenDailyRepository;
    private final Clock clock;

    public void recordOpen(AppOpenRequest request) {
        AppOpenReportPolicy.toCountedAppOpen(request, SeoulCalendar.toSeoulDate(clock.instant()))
                .ifPresent(countedOpen -> appOpenDailyRepository.addOpen(countedOpen.openDate(),
                        countedOpen.firstOpenedOn(), countedOpen.platform().name()));
    }
}
