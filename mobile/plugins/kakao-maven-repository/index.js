// 카카오 SDK Maven 저장소 등록 plugin: android/build.gradle 의 allprojects 에 com.kakao 그룹 전용 저장소 추가 (#406)
// extraMavenRepos 는 내용 필터가 없어 모든 의존성을 카카오 서버에 물어보고, 접속 시간 초과가 빌드 실패가 됨
const { withProjectBuildGradle } = require('expo/config-plugins');

const KAKAO_ANDROID_MAVEN_REPOSITORY_URL = 'https://devrepo.kakao.com/nexus/content/groups/public/';
// 중복 삽입 방지 표시
const INSERTED_BLOCK_MARKER = '// kakao-maven-repository';
const KAKAO_REPOSITORY_BLOCK = `
${INSERTED_BLOCK_MARKER}
def kakaoLocalMavenDirectory = System.getenv('KAKAO_LOCAL_MAVEN_DIRECTORY')
allprojects {
  repositories {
    // 받아 둔 SDK 폴더가 있으면 먼저 (CI·배포: .github/actions/kakao-sdk)
    if (kakaoLocalMavenDirectory) {
      maven {
        url uri(kakaoLocalMavenDirectory)
        content { includeGroupByRegex 'com\\\\.kakao(\\\\..+)?' }
      }
    }
    maven {
      url '${KAKAO_ANDROID_MAVEN_REPOSITORY_URL}'
      content { includeGroupByRegex 'com\\\\.kakao(\\\\..+)?' }
    }
  }
}
`;

module.exports = function withKakaoMavenRepository(config) {
  return withProjectBuildGradle(config, (gradleConfig) => {
    if (gradleConfig.modResults.language !== 'groovy') throw new Error('android/build.gradle 이 Groovy 가 아님: 카카오 저장소 등록 불가');
    if (!gradleConfig.modResults.contents.includes(INSERTED_BLOCK_MARKER)) gradleConfig.modResults.contents += KAKAO_REPOSITORY_BLOCK;
    return gradleConfig;
  });
};
