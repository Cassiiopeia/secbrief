package kr.suhsaechan.secbrief.application.notification;

import kr.suhsaechan.secbrief.member.account.AccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 알림 발송 틱 잠금: 서버 2대(Blue-Green)가 같은 알림을 두 번 보내지 않게 DB advisory lock 을 잡은 쪽만 실행
 * 잠금 트랜잭션은 틱 동안 열어 두고, 발송 작업은 그 밖에서 실행 (기록 커밋 시점은 잠금이 없을 때와 같음)
 */
@Slf4j
@Component
public class PushTickLock {

    static final long PUSH_TICK_LOCK_KEY = 240_000_001L;

    private final AccountRepository accountRepository;
    private final TransactionTemplate lockTransaction;
    private final TransactionTemplate outsideTransaction;

    public PushTickLock(AccountRepository accountRepository, PlatformTransactionManager transactionManager) {
        this.accountRepository = accountRepository;
        this.lockTransaction = new TransactionTemplate(transactionManager);
        this.outsideTransaction = new TransactionTemplate(transactionManager);
        this.outsideTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
    }

    /**
     * @return 잠금을 잡아 실행했는지 (다른 서버가 실행 중이면 false)
     */
    public boolean runIfAcquired(Runnable pushTick) {
        return Boolean.TRUE.equals(lockTransaction.execute(lockStatus -> {
            if (!accountRepository.tryAcquireTransactionLock(PUSH_TICK_LOCK_KEY)) {
                log.info("[push tick] skipped : another server holds the lock");
                return false;
            }
            outsideTransaction.executeWithoutResult(status -> pushTick.run());
            return true;
        }));
    }
}
