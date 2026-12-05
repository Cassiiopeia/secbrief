package kr.suhsaechan.secbrief.application.account;

import java.util.List;

/**
 * 읽은 소식 더하기 (앞이 최근, 최대 50개)
 */
public record ReadArticlesRequest(List<Long> articleIds) {
}
