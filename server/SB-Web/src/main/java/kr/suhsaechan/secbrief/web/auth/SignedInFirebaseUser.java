package kr.suhsaechan.secbrief.web.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 인자 SignedInUser 를 Authorization: Bearer <Firebase ID 토큰> 에서 채움
 * isRequired true: 헤더 없으면 AUTH_TOKEN_MISSING, false: 헤더 없으면 null (있는데 틀리면 둘 다 AUTH_TOKEN_INVALID)
 * isInvalidTokenIgnored: 공개 조회 전용, 틀리거나 만료된 토큰도 null (설정을 바꾸는 API 에는 쓰지 않음)
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface SignedInFirebaseUser {

    boolean isRequired() default true;

    boolean isInvalidTokenIgnored() default false;
}
