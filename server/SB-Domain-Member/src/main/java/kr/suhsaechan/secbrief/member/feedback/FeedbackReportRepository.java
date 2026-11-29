package kr.suhsaechan.secbrief.member.feedback;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedbackReportRepository extends JpaRepository<FeedbackReport, Long> {

    // 속도 제한: 기기별 시각 이후 제보 수
    long countByInstallationIdHashAndCreatedAtAfter(String installationIdHash, Instant createdAfter);

    // 속도 제한: 전체 시각 이후 제보 수
    long countByCreatedAtAfter(Instant createdAfter);

    // 대시보드·목록 탭: 상태별 수
    long countByStatus(FeedbackStatus status);

    @EntityGraph(attributePaths = "images")
    Optional<FeedbackReport> findWithImagesById(long id);

    /**
     * 관리자 목록: 조건 6개(상태, 종류, 플랫폼, 앱 버전, 에러 코드, 요청 id) 모두 선택, 최신순
     * 요청 id 는 진단 JSON 안 글자 찾기 (서버 로그의 요청 id > 제보)
     */
    @Query(value = "select r from FeedbackReport r where (:status is null or r.status = :status)"
            + " and (:categoryCode is null or r.categoryCode = :categoryCode)"
            + " and (:platform is null or r.platform = :platform)"
            + " and (:appVersion is null or r.appVersion = :appVersion)"
            + " and (:errorCode is null or r.errorCode = :errorCode)"
            + " and (:requestIdPattern is null or r.diagnosticsJson like :requestIdPattern)"
            + " order by r.createdAt desc, r.id desc")
    Page<FeedbackReport> search(@Param("status") FeedbackStatus status, @Param("categoryCode") String categoryCode,
                                @Param("platform") String platform, @Param("appVersion") String appVersion,
                                @Param("errorCode") String errorCode, @Param("requestIdPattern") String requestIdPattern,
                                Pageable pageable);

    // 같은 에러 코드의 다른 제보 (최신순)
    List<FeedbackReport> findByErrorCodeAndIdNotOrderByCreatedAtDesc(String errorCode, long id, Limit limit);

    // 같은 앱 버전·플랫폼 제보 수 (자기 빼고)
    long countByAppVersionAndPlatformAndIdNot(String appVersion, String platform, long id);

    // 같은 기기 제보 수 (자기 빼고)
    long countByInstallationIdHashAndIdNot(String installationIdHash, long id);

    // 목록 거르기 칸: 지금까지 온 앱 버전 (최신 제보 순)
    @Query("select r.appVersion from FeedbackReport r group by r.appVersion order by max(r.createdAt) desc")
    List<String> findAppVersions(Limit limit);

    // 보관 정리 대상: 시각 이전 제보 번호 (사진 객체를 먼저 지우려고 번호로 받음)
    @Query("select r.id from FeedbackReport r where r.createdAt < :createdBefore order by r.id")
    List<Long> findIdsCreatedBefore(@Param("createdBefore") Instant createdBefore, Limit limit);

    // 제보 번호들의 사진 객체 키
    @Query("select i.objectKey from FeedbackImage i where i.feedbackReport.id in :reportIds")
    List<String> findImageObjectKeys(@Param("reportIds") List<Long> reportIds);

    // 보관 정리: 번호로 삭제 (사진 행은 DB 가 함께 지움)
    @Modifying
    @Query(nativeQuery = true, value = "delete from feedback_report where id in (:reportIds)")
    int deleteAllByIdIn(@Param("reportIds") List<Long> reportIds);
}
