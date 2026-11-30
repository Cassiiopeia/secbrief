package kr.suhsaechan.secbrief.member.constant;

/**
 * 논문 묶음 알림 주기 (push_device.paper_digest_cadence 값 = 이름, #193): OFF 안 받음(기본), WEEKLY 주간 묶음
 * 주기를 더할 때 값 1개 + PushDevice.isPaperDigestDueAt 판정 1곳
 */
public enum PaperDigestCadence {
    OFF,
    WEEKLY
}
