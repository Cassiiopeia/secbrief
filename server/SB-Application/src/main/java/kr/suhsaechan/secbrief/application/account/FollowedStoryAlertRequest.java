package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

public record FollowedStoryAlertRequest(@NotNull @JsonProperty("isEnabled") Boolean isEnabled) {
}
