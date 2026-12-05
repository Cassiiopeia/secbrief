# Android 릴리스 R8 keep 규칙 원본: app.config.js 가 expo-build-properties extraProguardRules 로 넣음
# 확인: tests/config/android-release-keep-rules.test.ts, 실기 확인: 릴리스 실행 확인 워크플로 (#270)

# Room 데이터베이스 구현 생성자 (리플렉션 newInstance 로 만듦)
# play-services-ads > work-runtime 2.7.0 > room-runtime 2.2.5 규칙은 생성자 keep 없음 > R8 full mode 가 지움 > 앱 시작 시 WorkDatabase 생성 실패
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# WorkManager 입력 병합기 생성자 (클래스 이름으로 newInstance, work-runtime 2.7.0 규칙에 생성자 없음)
-keep class * extends androidx.work.InputMerger { <init>(); }

# 카카오 SDK (#239, 카카오 Android 문서의 R8 규칙): 응답 모델 필드, Gson 어댑터, 선택 의존성 경고
-keep class com.kakao.sdk.**.model.* { <fields>; }
-keep class * extends com.google.gson.TypeAdapter
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.*
-dontwarn org.openjsse.**
