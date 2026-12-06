package kr.suhsaechan.secbrief.advisory.story;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;

/**
 * 묶기 판정 대상·비교 대상 1행 (조회 결과): 기사 id, 종류, 출처 code, 게시자, 게시일, 제목 속 이름, 카탈로그 제품, 제목
 */
public record StorySnapshotRow(Long articleId, ArticleKind kind, String sourceCode, String publisherName,
                               Instant publishedAt, String subjectName, String productCode, String title) {
}
