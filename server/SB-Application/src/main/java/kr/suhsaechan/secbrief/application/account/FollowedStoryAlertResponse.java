package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FollowedStoryAlertResponse(@JsonProperty("isEnabled") boolean isEnabled) {
}
