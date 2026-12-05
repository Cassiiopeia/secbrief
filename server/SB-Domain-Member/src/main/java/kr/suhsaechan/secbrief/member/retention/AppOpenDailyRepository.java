package kr.suhsaechan.secbrief.member.retention;

import java.time.LocalDate;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 앱 연 기기 코호트 (app_open_daily): (연 날, 첫 실행 날, 플랫폼) 행에 +1 (식별값 없음)
 */
@Repository
@RequiredArgsConstructor
public class AppOpenDailyRepository {

    // 여러 서버가 같은 행에 더해도 합쳐지게 더하기
    private static final String ADD_OPEN_SQL = """
            insert into app_open_daily (open_date, first_opened_on, platform, open_count)
            values (:openDate, :firstOpenedOn, :platform, 1)
            on conflict (open_date, first_opened_on, platform)
            do update set open_count = app_open_daily.open_count + 1
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public void addOpen(LocalDate openDate, LocalDate firstOpenedOn, String platform) {
        namedParameterJdbcTemplate.update(ADD_OPEN_SQL, Map.of(
                "openDate", openDate, "firstOpenedOn", firstOpenedOn, "platform", platform));
    }
}
