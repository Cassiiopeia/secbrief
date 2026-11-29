package kr.suhsaechan.secbrief.advisory.constant;

/**
 * 분류 태그 종류 5개 (이름 = API·DB 값, 값 목록은 서버 데이터): FIELD 기술 분야, ECOSYSTEM 생태계, PRODUCT_GROUP 인기 묶음, PRODUCT 제품
 * (catalog_tag), TOPIC 기사 주제 (catalog_topic)
 */
public enum CatalogTagKind {
    FIELD,
    ECOSYSTEM,
    PRODUCT_GROUP,
    PRODUCT,
    TOPIC;

    /** catalog_tag 표에 행이 있는 종류인지 (TOPIC 은 catalog_topic) */
    public boolean isStoredInCatalogTag() {
        return this != TOPIC;
    }
}
