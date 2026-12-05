package kr.suhsaechan.secbrief.web.controller;

import jakarta.validation.Valid;
import kr.suhsaechan.secbrief.application.account.AccountSignInRequest;
import kr.suhsaechan.secbrief.application.account.AccountSignInResponse;
import kr.suhsaechan.secbrief.application.account.AccountSignInService;
import kr.suhsaechan.secbrief.application.account.AccountSignOutService;
import kr.suhsaechan.secbrief.application.account.AuthProviderListResponse;
import kr.suhsaechan.secbrief.application.account.AuthProviderService;
import kr.suhsaechan.secbrief.application.account.SignOutRequest;
import kr.suhsaechan.secbrief.application.account.SignedInUser;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;
import kr.suhsaechan.secbrief.web.auth.SignedInFirebaseUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인 API (#127): 보일 공급자(인증 없음), 로그인(기기 상태 합치기), 로그아웃(기기 연결 끊기)
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthProviderService authProviderService;
    private final AccountSignInService accountSignInService;
    private final AccountSignOutService accountSignOutService;

    @GetMapping("/providers")
    public ApiResponse<AuthProviderListResponse> findProviders(@RequestParam ClientPlatform platform) {
        return ApiResponse.of(authProviderService.findProviders(platform));
    }

    @PostMapping("/sign-in")
    public ApiResponse<AccountSignInResponse> signIn(@SignedInFirebaseUser SignedInUser signedInUser,
                                                     @Valid @RequestBody AccountSignInRequest request) {
        return ApiResponse.of(accountSignInService.signIn(signedInUser, request));
    }

    @PostMapping("/sign-out")
    public ResponseEntity<Void> signOut(@SignedInFirebaseUser SignedInUser signedInUser,
                                        @RequestBody(required = false) SignOutRequest request) {
        accountSignOutService.signOut(signedInUser, request);
        return ResponseEntity.noContent().build();
    }
}
