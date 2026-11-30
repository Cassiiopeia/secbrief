package kr.suhsaechan.secbrief.advisory.change;

/**
 * 값 1개의 변경: 종류 + 이전 값(없던 값은 null) + 지금 값 (원문 그대로, 설명·철회·브리핑은 둘 다 null)
 */
public record ArticleValueChange(ArticleChangeKind kind, String previousValue, String currentValue) {

    public static ArticleValueChange withoutValues(ArticleChangeKind kind) {
        return new ArticleValueChange(kind, null, null);
    }
}
