package kr.suhsaechan.secbrief.application.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/v1/push-devices/unlink: 푸시 토큰 + 연결할 때 받은 해제 키 */
public record PushDeviceUnlinkRequest(@NotBlank @Size(max = 255) String pushToken,
                                      @NotBlank @Size(max = 100) String unlinkKey) {
}
