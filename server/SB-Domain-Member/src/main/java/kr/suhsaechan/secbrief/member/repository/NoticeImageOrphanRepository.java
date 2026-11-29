package kr.suhsaechan.secbrief.member.repository;

import java.util.List;
import kr.suhsaechan.secbrief.member.entity.NoticeImageOrphan;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeImageOrphanRepository extends JpaRepository<NoticeImageOrphan, Long> {

    // 정리 대상 (오래된 것 먼저)
    List<NoticeImageOrphan> findAllByOrderByIdAsc(Limit limit);

    boolean existsByObjectKey(String objectKey);
}
