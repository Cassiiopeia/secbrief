package kr.suhsaechan.secbrief.advisory.paper;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PaperTrendWeekRepository extends JpaRepository<PaperTrendWeek, Long> {

    List<PaperTrendWeek> findAllByWeekStartDate(LocalDate weekStartDate);

    Optional<PaperTrendWeek> findByWeekStartDateAndTopicCode(LocalDate weekStartDate, String topicCode);

    /** 트렌드가 있는 주 (최신순) */
    @Query("select distinct t.weekStartDate from PaperTrendWeek t order by t.weekStartDate desc")
    List<LocalDate> findWeekStartDates();
}
