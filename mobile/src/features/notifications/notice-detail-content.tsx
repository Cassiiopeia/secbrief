import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { type Href, router } from 'expo-router';
import { StyleSheet, View } from 'react-native';

import type { AppNotificationDetail } from '@/data/models/app-notification';
import {
  SbContentImage,
  SbEntrance,
  SbFilledButton,
  SbText,
  sbRadius,
  sbSize,
  sbSpacing,
  useSbArticleImageState,
  useSbTheme,
} from '@/design';

import { openOriginalArticle } from '../articles/open-original-article';
import type { NoticeCallToActionTarget } from '../notice-modal/notice-call-to-action-target';
import { NOTICE_MODAL_TEXTS } from '../notice-modal/notice-modal-texts';
import { toNoticeDetailView } from './notification-detail-view';

// 등장 순번: 머리(고정·제목·날짜) > 이미지·본문 > 버튼
const HEADING_ORDER = 0;
const BODY_ORDER = 1;
const LINK_ORDER = 2;

/** 공지사항 상세 본문: (고정) > 제목 > 날짜 > (이미지) > 본문(줄바꿈 그대로) > (버튼). 덩어리별로 차례로 올라오며 나타남 */
export function NoticeDetailContent({ detail }: { detail: AppNotificationDetail }) {
  const { colors } = useSbTheme();
  const detailView = toNoticeDetailView(detail);
  const callToAction = detailView.callToAction;
  // 못 불러온 이미지는 자리째 치움 (글만 보임)
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(detailView.image?.url);
  return (
    <View style={styles.content}>
      <SbEntrance order={HEADING_ORDER}>
        <View style={styles.heading}>
          {detailView.isPinned && (
            <View style={styles.pinned}>
              <MaterialIcons name="push-pin" size={sbSize.rowIcon} color={colors.urgent} />
              <SbText variant="capsLabel" color={colors.urgent}>
                고정된 공지
              </SbText>
            </View>
          )}
          <View accessibilityRole="header">
            <SbText variant="detailTitle" color={colors.label}>
              {detailView.title}
            </SbText>
          </View>
          <SbText variant="timeLabel" color={colors.tertiaryLabel}>
            {detailView.dateLabel}
          </SbText>
        </View>
      </SbEntrance>
      <SbEntrance order={BODY_ORDER}>
        {shownImageUrl !== undefined && detailView.image !== undefined && (
          <View style={styles.image}>
            <SbContentImage
              imageUrl={shownImageUrl}
              aspectRatio={detailView.image.aspectRatio}
              accessibilityLabel={detailView.image.accessibilityLabel}
              onImageFailed={onImageFailed}
            />
          </View>
        )}
        <View style={styles.body}>
          <SbText variant="reading" color={colors.secondaryLabel}>
            {detailView.body}
          </SbText>
        </View>
      </SbEntrance>
      {callToAction !== undefined && (
        <SbEntrance order={LINK_ORDER}>
          <SbFilledButton
            label={callToAction.label}
            trailingIconName={callToAction.target.kind === 'webUrl' ? 'open-in-new' : 'chevron-right'}
            accessibilityLabel={
              callToAction.target.kind === 'webUrl'
                ? `${callToAction.label}${NOTICE_MODAL_TEXTS.webUrlAccessibilitySuffix}`
                : callToAction.label
            }
            onPress={() => openCallToActionTarget(callToAction.target)}
          />
        </SbEntrance>
      )}
    </View>
  );
}

// 버튼이 여는 곳: 앱 화면은 위에 쌓고, 웹 주소는 인앱 브라우저
function openCallToActionTarget(target: NoticeCallToActionTarget): void {
  if (target.kind === 'appRoute') router.push(target.route as Href);
  else void openOriginalArticle(target.url);
}

const styles = StyleSheet.create({
  content: { gap: sbSpacing.small, paddingHorizontal: sbSpacing.pageHorizontal, paddingTop: sbSpacing.small },
  heading: { gap: sbSpacing.small },
  pinned: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.hairline },
  body: { paddingVertical: sbSpacing.medium },
  image: { marginTop: sbSpacing.small, overflow: 'hidden', borderRadius: sbRadius.tile },
});
