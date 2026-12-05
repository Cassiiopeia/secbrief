package kr.suhsaechan.secbrief.application.account;

import java.util.List;
import kr.suhsaechan.secbrief.member.account.SavedArticleEntry;
import kr.suhsaechan.secbrief.member.entity.AlertInterests;

/**
 * 합치기 단위 상태 (계정 또는 기기): 관심 기술, 받는 방식(기기가 안 보냈으면 null), 저장한 소식, 읽은 소식(앞이 최근)
 */
public record RetentionDataState(AlertInterests interests, DeliverySettings deliverySettings,
                                 List<SavedArticleEntry> savedArticles, List<Long> readArticleIds) {

    public RetentionDataState {
        interests = interests == null ? AlertInterests.none() : interests;
        savedArticles = savedArticles == null ? List.of() : List.copyOf(savedArticles);
        readArticleIds = readArticleIds == null ? List.of() : List.copyOf(readArticleIds);
    }
}
