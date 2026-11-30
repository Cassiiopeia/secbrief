package kr.suhsaechan.secbrief.operation.alert;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatorAlertSubscriptionRepository extends JpaRepository<OperatorAlertSubscription, Long> {

    Optional<OperatorAlertSubscription> findByEndpoint(String endpoint);

    List<OperatorAlertSubscription> findAllByOrderByIdAsc();
}
