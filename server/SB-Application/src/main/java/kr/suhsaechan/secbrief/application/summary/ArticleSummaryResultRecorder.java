package kr.suhsaechan.secbrief.application.summary;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeRepository;
import kr.suhsaechan.secbrief.advisory.change.ArticleValueChange;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.application.summary.quality.BriefQualityCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 요약 결과 기록: 성공(브리핑 반영 > DONE) / 실패(시도 횟수 +1, 3회면 FAILED) / 다시 받은 입력의 브리핑 / 관리자 다시 요약 대기, 끝나면 요약 입력을 비움
 * 건마다 짧은 트랜잭션 + 행 잠금 (수집 병합과 같은 행을 동시에 고치지 않게), API 호출 동안에는 트랜잭션을 잡지 않음
 * 브리핑을 반영하면 커밋 뒤 품질 점검 (저장할 때 쓴 원문 글로, #164)
 */
@Component
@RequiredArgsConstructor
public class ArticleSummaryResultRecorder {

    private final ArticleRepository articleRepository;
    private final ArticleChangeRepository articleChangeRepository;
    private final BriefQualityCheckService briefQualityCheckService;
    private final Clock clock;

    /**
     * 검증 통과한 브리핑 반영. 요약하는 사이 입력이 바뀌었으면(NVD 링크 교체·원문 다시 바뀜) 기록하지 않고 false: 새 입력으로 다음 틱에 다시
     * 원문 변경으로 다시 쓴 브리핑이면 변경 이력 BRIEF_REWRITTEN + 목록 업데이트 표시 (#153)
     */
    @Transactional
    public boolean recordSuccess(Long articleId, String summarizedSourceText, ArticleBrief acceptedBrief) {
        Article article = articleRepository.findByIdForUpdate(articleId).orElseThrow();
        if (!Objects.equals(article.getSummaryState().getSourceText(), summarizedSourceText)) {
            return false;
        }
        boolean isRewrittenForChangedSource = article.getSummaryState().isRefreshPending();
        article.getSummaryState().applyBrief(acceptedBrief);
        if (isRewrittenForChangedSource) {
            Instant rewrittenAt = clock.instant();
            article.markBriefRewritten(rewrittenAt);
            articleChangeRepository.save(ArticleChange.of(articleId,
                    ArticleValueChange.withoutValues(ArticleChangeKind.BRIEF_REWRITTEN), article.getSource().getCode(),
                    null, false, rewrittenAt));
        }
        checkQualityAfterCommit(articleId, summarizedSourceText);
        return true;
    }

    /**
     * 다시 받은 입력으로 만든 브리핑 반영 (서버 다시 요약): 그 사이 브리핑이 생겼거나 새 입력으로 대기 중이면 기록하지 않고 false
     */
    @Transactional
    public boolean recordRefetchedBrief(Long articleId, String refetchedSourceText, ArticleBrief acceptedBrief) {
        ArticleSummaryState summaryState = articleRepository.findByIdForUpdate(articleId).orElseThrow().getSummaryState();
        if (summaryState.getOneLine() != null || summaryState.getSourceText() != null) {
            return false;
        }
        summaryState.applyBrief(acceptedBrief);
        checkQualityAfterCommit(articleId, refetchedSourceText);
        return true;
    }

    /**
     * 실패 기록 (사유는 관리자 AI 브리핑 화면용). 요약하는 사이 입력이 바뀌었으면 새 입력의 시도 횟수를 쓰지 않음
     */
    @Transactional
    public void recordFailure(Long articleId, String summarizedSourceText, String failureReason) {
        Article article = articleRepository.findByIdForUpdate(articleId).orElseThrow();
        if (Objects.equals(article.getSummaryState().getSourceText(), summarizedSourceText)) {
            article.getSummaryState().recordFailure(failureReason);
        }
    }

    // 커밋 뒤 품질 점검 (롤백된 브리핑을 점검하지 않게, 점검 실패는 요약 결과에 영향 없음)
    private void checkQualityAfterCommit(Long articleId, String summarizedSourceText) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            briefQualityCheckService.checkSavedBrief(articleId, summarizedSourceText);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                briefQualityCheckService.checkSavedBrief(articleId, summarizedSourceText);
            }
        });
    }

    /**
     * 관리자 다시 요약: 다시 받은 입력으로 대기 (그 사이 요약이 생겼거나 대기 중이면 false, 기사 그대로)
     */
    @Transactional
    public boolean requeueWithSourceText(Long articleId, String refetchedSourceText) {
        return articleRepository.findByIdForUpdate(articleId).orElseThrow().requestResummary(refetchedSourceText);
    }
}
