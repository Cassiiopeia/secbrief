import { StyleSheet, View } from 'react-native';

import { SbSubscribePill, SbText, sbMaximumLines, sbSpacing, useSbTheme } from '@/design';

import {
  PAPER_DIGEST_PILL_LABELS,
  isAllPaperTopicsSubscribed,
  isPaperTopicSubscribed,
  toPaperDigestScheduleLabel,
  toPaperDigestWithTopic,
} from './paper-digest-view-state';
import { usePaperDigestSettings } from './use-paper-digest-settings';

/**
 * 논문 탭 칩 아래 묶음 알림 줄 (#193, #128 알림 받기 알약): 무엇을 언제 받는지 + 알약
 * 분야를 골랐으면 그 분야, 전체면 모든 분야. 실패는 알림 막대(에러 코드)로 알리고 알약은 이전 값
 */
export function PaperTopicSubscribeLine({ topicCode }: { topicCode: string | undefined }) {
  const { colors } = useSbTheme();
  const editor = usePaperDigestSettings({ shouldToastFailure: true });
  const { settings } = editor;
  const topicName = topicCode === undefined ? '모든 분야' : (editor.topicNameByCode.get(topicCode) ?? '');
  if (topicName === '') return null;

  const isSubscribed = topicCode === undefined ? isAllPaperTopicsSubscribed(settings) : isPaperTopicSubscribed(settings, topicCode);
  const description = isSubscribed ? `매주 ${toPaperDigestScheduleLabel(settings)}에 모아 드려요` : `${topicName} 새 논문을 매주 모아 받아요`;
  const onPillPressed = () => {
    if (topicCode === undefined) {
      editor.save({ ...settings, cadence: isSubscribed ? 'OFF' : 'WEEKLY', topicCodes: [] });
      return;
    }
    const visibleTopicCodes = editor.topics.map((topic) => topic.code);
    editor.save(toPaperDigestWithTopic(settings, topicCode, !isSubscribed, visibleTopicCodes));
  };

  return (
    <View style={styles.line}>
      <View style={styles.description}>
        <SbText variant="caption" color={colors.secondaryLabel} numberOfLines={sbMaximumLines.singleLine}>
          {description}
        </SbText>
      </View>
      <SbSubscribePill
        label={isSubscribed ? PAPER_DIGEST_PILL_LABELS.on : PAPER_DIGEST_PILL_LABELS.off}
        isOn={isSubscribed}
        accessibilityLabel={`${topicName} 새 논문 주간 알림 받기`}
        onPress={onPillPressed}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  line: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: sbSpacing.small,
    paddingHorizontal: sbSpacing.pageHorizontal,
    paddingBottom: sbSpacing.small,
  },
  description: { flex: 1 },
});
