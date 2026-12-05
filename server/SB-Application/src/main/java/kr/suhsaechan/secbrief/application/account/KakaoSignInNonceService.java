package kr.suhsaechan.secbrief.application.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.common.crypto.RandomSecret;
import kr.suhsaechan.secbrief.member.account.KakaoSignInNonceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 카카오 로그인 1회용 nonce: 발급(10분), 교환 때 소비 + 교환한 ID 토큰 해시 기록
 * DB 보관 (Blue-Green 전환 중 다른 서버에서 교환해도 통함), 원문 대신 SHA-256 만 저장
 */
@Service
@RequiredArgsConstructor
public class KakaoSignInNonceService {

    // 카카오톡 전환·계정 로그인까지 걸리는 시간
    static final Duration NONCE_VALID_DURATION = Duration.ofMinutes(10);
    // 교환한 토큰 해시 보관 시간 (카카오 ID 토큰 수명보다 길게)
    static final Duration USED_TOKEN_RETENTION_DURATION = Duration.ofHours(24);

    private final KakaoSignInNonceRepository kakaoSignInNonceRepository;
    private final Clock clock;

    /** 만료분 정리 > 새 nonce 저장 */
    @Transactional
    public KakaoNonceResponse issue() {
        Instant now = clock.instant();
        kakaoSignInNonceRepository.deleteExpired(now);
        String nonce = RandomSecret.generate();
        kakaoSignInNonceRepository.save(RandomSecret.toSha256Hex(nonce), now.plus(NONCE_VALID_DURATION));
        return new KakaoNonceResponse(nonce, NONCE_VALID_DURATION.toSeconds());
    }

    /** nonce 소비 > 토큰 해시 기록. 거부면 사유 (nonce unknown or used, token reused) */
    @Transactional
    public Optional<String> consume(String nonce, String idToken) {
        Instant now = clock.instant();
        if (!kakaoSignInNonceRepository.consume(RandomSecret.toSha256Hex(nonce), now)) {
            return Optional.of("nonce unknown or used");
        }
        boolean isFirstUse = kakaoSignInNonceRepository.recordUsedIdToken(RandomSecret.toSha256Hex(idToken), now.plus(USED_TOKEN_RETENTION_DURATION));
        return isFirstUse ? Optional.empty() : Optional.of("token reused");
    }
}
