package kr.suhsaechan.secbrief.web.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 인자 SignedInUser 를 Authorization: Bearer <Firebase ID 토큰> 에서 채움
 * isRequired true: 헤더 없으면 AUTH_TOKEN_MISSING, false: 헤더 없으면 null (있는데 틀리면 둘 다 AUTH_TOKEN_INVALID)
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface SignedInFirebaseUser {

    boolean isRequired() default true;
}
