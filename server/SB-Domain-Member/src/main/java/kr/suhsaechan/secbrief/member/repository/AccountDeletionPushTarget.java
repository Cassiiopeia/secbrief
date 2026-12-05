package kr.suhsaechan.secbrief.member.repository;

import java.time.Instant;
import kr.suhsaechan.secbrief.member.entity.PushDevice;

/**
 * 계정 정리 예정 푸시 대상 1건 (#299): 계정에 연결된 기기, 그 계정의 마지막 접속
 */
public record AccountDeletionPushTarget(PushDevice pushDevice, Instant accountLastSeenAt) {
}
