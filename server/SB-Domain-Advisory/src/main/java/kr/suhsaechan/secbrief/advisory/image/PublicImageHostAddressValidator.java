package kr.suhsaechan.secbrief.advisory.image;

import java.net.InetAddress;
import kr.suhsaechan.secbrief.advisory.net.PublicHostAddresses;
import org.springframework.stereotype.Component;

/**
 * 이미지 내려받기의 주소 허용: 공인 주소만 (판정은 외부 요청 공통 PublicHostAddresses)
 */
@Component
public class PublicImageHostAddressValidator implements ImageHostAddressValidator {

    @Override
    public boolean isAllowed(InetAddress address) {
        return PublicHostAddresses.isPublic(address);
    }
}
