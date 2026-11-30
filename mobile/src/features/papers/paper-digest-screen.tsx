import { useLocalSearchParams } from 'expo-router';
import { StyleSheet } from 'react-native';

import { RESOURCE_NOT_FOUND_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import {
  SbEmptyState,
  SbErrorState,
  SbListEntrance,
  SbLoadingSkeleton,
  SbScreen,
  SbScreenHeader,
  SbSectionHeader,
  SbVirtualList,
  sbSpacing,
} from '@/design';

import { goBackOrHome } from '../navigation/go-back-or-home';
import { NotFoundState } from '../navigation/not-found-state';
import { PaperCardItem } from './paper-card-item';
import { toPaperCardView, toPaperTopicNameByCode } from './paper-card-view';
import { usePaperDigestNotification, usePaperTopics } from './use-paper-queries';

const SCREEN_TITLE = '새 논문 묶음';
const BACK_ACCESSIBILITY_LABEL = '뒤로';

/**
 * 논문 묶음 알림 (탭 밖, #193): 푸시 PAPER_DIGEST 를 누르면 열림 > 담긴 편수 > 논문 카드 목록 (누르면 논문 상세)
 * 로딩 뼈대 / 찾지 못함 / 오류(에러 코드) / 빈 묶음
 */
export function PaperDigestScreen() {
  const { notificationId } = useLocalSearchParams<{ notificationId: string }>();
  const paperDigestQuery = usePaperDigestNotification(notificationId ?? '');
  const topicNameByCode = toPaperTopicNameByCode(usePaperTopics().data);
  const now = new Date();
  const cardViews = (paperDigestQuery.data?.papers ?? []).map((card) => toPaperCardView(card, topicNameByCode, now));

  return (
    <SbScreen>
      <SbScreenHeader title={SCREEN_TITLE} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <SbVirtualList
        data={cardViews}
        keyExtractor={(cardView) => cardView.id}
        renderItem={({ item: cardView, index }) => (
          <SbListEntrance itemIndex={index}>
            <PaperCardItem cardView={cardView} />
          </SbListEntrance>
        )}
        ListHeaderComponent={
          paperDigestQuery.data === undefined || cardViews.length === 0 ? undefined : (
            <SbSectionHeader title={`새 논문 ${paperDigestQuery.data.paperCount}편`} caption="고른 분야의 지난 7일 논문을 모았어요" />
          )
        }
        ListEmptyComponent={renderListState()}
        contentContainerStyle={styles.content}
      />
    </SbScreen>
  );

  function renderListState() {
    if (paperDigestQuery.isPending) return <SbLoadingSkeleton variant="listRows" />;
    if (paperDigestQuery.isError) {
      const failure = toAppFailure(paperDigestQuery.error);
      if (failure.errorCode === RESOURCE_NOT_FOUND_ERROR_CODE) {
        return <NotFoundState title="알림을 찾지 못했어요" description="보관 기간(30일)이 지나 지워졌을 수 있어요." errorCode={failure.errorCode} />;
      }
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => paperDigestQuery.refetch()} />;
    }
    return <SbEmptyState illustration="feedEmpty" title="이 묶음에 담긴 논문이 없어요" description="논문 탭에서 최신 논문을 볼 수 있어요." />;
  }
}

const styles = StyleSheet.create({
  content: { flexGrow: 1, paddingBottom: sbSpacing.large },
});
