import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';

import { type AppFailure, toAppFailure } from '@/core/error/app-failure';
import type { FeedbackDiagnostics, FeedbackImageAttachment } from '@/data/models/feedback';
import { collectFeedbackDiagnostics } from '@/data/sources/device-diagnostics-source';
import { pickFeedbackImages } from '@/data/sources/feedback-image-source';
import {
  SbAttachmentAddTile,
  SbAttachmentThumbnail,
  SbBottomActionBar,
  SbDisclosureRow,
  SbRowGroup,
  SbFilledButton,
  SbInlineErrorState,
  SbInlineNotice,
  SbPickButton,
  SbScreen,
  SbScreenHeader,
  SbSectionHeader,
  SbSwitchRow,
  SbText,
  SbTextField,
  sbSpacing,
  showSbToast,
  useSbTheme,
} from '@/design';

import { goBackOrHome } from '../navigation/go-back-or-home';
import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import { readHeldScreenCapture } from './feedback-attachment-store';
import {
  ALWAYS_SENT_NOTE,
  MAXIMUM_FEEDBACK_IMAGE_COUNT,
  MAXIMUM_FEEDBACK_MESSAGE_LENGTH,
  MAXIMUM_REPLY_EMAIL_LENGTH,
  checkFeedbackForm,
  toDiagnosticsPreviewLines,
  toErrorAttachmentNotice,
  toRemainingImageCount,
} from './feedback-form-view';
import { sendOrQueueFeedback } from './feedback-submit-service';
import { useFeedbackCategories } from './use-feedback-categories';

// 버그 제보 종류의 내용 칸 안내 (재현에 필요한 것)
const BUG_MESSAGE_PLACEHOLDER = '어떤 화면에서 무엇을 눌렀을 때 어떻게 됐는지 적어 주세요. 기대한 모습도 함께 적어 주면 빨리 고칠 수 있어요.';
const OPINION_MESSAGE_PLACEHOLDER = '바라는 점이나 불편한 점을 편하게 적어 주세요.';

/**
 * 의견 보내기·버그 제보 화면 (#149, 탭 밖 스택): 종류(서버 데이터) > 내용 > 사진(최대 3장) > 진단 정보(기본 켬, 펼쳐 보기) > 회신 이메일 > 아래 고정 보내기
 * 오류 화면에서 열면 에러 코드·화면 경로·지금 화면 캡처가 붙어 있음. 연결이 안 되면 기기에 보관했다가 다시 보냄
 */
export function FeedbackScreen() {
  const { colors } = useSbTheme();
  const { errorCode, screenPath } = useLocalSearchParams<{ errorCode?: string; screenPath?: string }>();
  const categoriesQuery = useFeedbackCategories();
  const [pickedCategoryCode, setPickedCategoryCode] = useState<string>();
  const [message, setMessage] = useState('');
  const [replyEmail, setReplyEmail] = useState('');
  // 오류 화면에서 찍은 캡처를 첫 사진으로
  const [images, setImages] = useState<FeedbackImageAttachment[]>(() => {
    const heldScreenCapture = readHeldScreenCapture();
    return heldScreenCapture === undefined ? [] : [heldScreenCapture];
  });
  const [shouldIncludeDiagnostics, setShouldIncludeDiagnostics] = useState(true);
  const [isDiagnosticsExpanded, setIsDiagnosticsExpanded] = useState(false);
  const [diagnosticsPreview, setDiagnosticsPreview] = useState<FeedbackDiagnostics>();
  const [isSending, setIsSending] = useState(false);
  const [sendFailure, setSendFailure] = useState<AppFailure>();

  // 종류: 고른 것이 없으면 오류 화면에서 연 경우 버그 제보 종류, 아니면 첫 종류
  const categories = categoriesQuery.data ?? [];
  const defaultCategory = (errorCode !== undefined ? categories.find((category) => category.isBugReport) : undefined) ?? categories[0];
  const selectedCategory = categories.find((category) => category.code === pickedCategoryCode) ?? defaultCategory;
  const formCheck = checkFeedbackForm({ message, replyEmail, imageCount: images.length });
  const remainingImageCount = toRemainingImageCount(images.length);

  const onDiagnosticsExpandPressed = async () => {
    if (!isDiagnosticsExpanded) setDiagnosticsPreview(await collectFeedbackDiagnostics());
    setIsDiagnosticsExpanded(!isDiagnosticsExpanded);
  };

  const onAddImagePressed = async () => {
    const pickedImages = await pickFeedbackImages(remainingImageCount).catch(() => []);
    setImages((currentImages) => [...currentImages, ...pickedImages].slice(0, MAXIMUM_FEEDBACK_IMAGE_COUNT));
  };

  const onSubmitPressed = async () => {
    if (isSending) return;
    if (!formCheck.canSubmit) {
      showSbToast(message.trim().length === 0 ? '내용을 적어 주세요' : '입력한 내용을 다시 확인해 주세요');
      return;
    }
    setIsSending(true);
    setSendFailure(undefined);
    try {
      const outcome = await sendOrQueueFeedback({
        categoryCode: selectedCategory?.code,
        message,
        replyEmail,
        errorCode,
        screenPath,
        images,
        shouldIncludeDiagnostics,
      });
      showSbToast(outcome.kind === 'sent' ? `보내 주셔서 고마워요. 제보 번호 #${outcome.feedbackId}` : '지금은 연결이 어려워 기기에 담아 뒀어요. 연결되면 자동으로 보낼게요');
      if (router.canGoBack()) router.back();
      else goBackOrHome();
    } catch (error) {
      setSendFailure(toAppFailure(error));
    } finally {
      setIsSending(false); // (성공·실패 공통)
    }
  };

  return (
    <SbScreen>
      <SbScreenHeader title="의견 보내기" backAccessibilityLabel="뒤로" onBackPress={goBackOrHome} />
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <View style={styles.block}>
          <SbText variant="body" color={colors.secondaryLabel}>
            불편한 점이나 바라는 점을 알려 주세요. 보내 주신 내용으로 시큐브리프를 고쳐 나가요.
          </SbText>
          {errorCode !== undefined && <SbInlineNotice message={toErrorAttachmentNotice(errorCode, screenPath)} />}
        </View>

        {categories.length > 0 && (
          <>
            <SbSectionHeader title="종류" />
            <View style={[styles.block, styles.chips]}>
              {categories.map((category) => (
                <SbPickButton
                  key={category.code}
                  label={category.name}
                  accessibilityLabel={`${category.name}, ${category.description}`}
                  isPicked={category.code === selectedCategory?.code}
                  onPress={() => setPickedCategoryCode(category.code)}
                />
              ))}
            </View>
          </>
        )}

        <View style={styles.block}>
          <SbTextField
            label="내용"
            value={message}
            placeholder={selectedCategory?.isBugReport === true ? BUG_MESSAGE_PLACEHOLDER : OPINION_MESSAGE_PLACEHOLDER}
            maximumLength={MAXIMUM_FEEDBACK_MESSAGE_LENGTH}
            isMultiline
            shouldShowCount
            errorText={formCheck.messageErrorText}
            onChangeText={setMessage}
          />
        </View>

        <SbSectionHeader title="사진" caption={`최대 ${MAXIMUM_FEEDBACK_IMAGE_COUNT}장 · 크기를 줄여 보내요`} />
        <View style={[styles.block, styles.attachments]}>
          {images.map((image, imageIndex) => (
            <SbAttachmentThumbnail
              key={image.uri}
              imageUri={image.uri}
              accessibilityLabel={`붙인 사진 ${imageIndex + 1}`}
              removeAccessibilityLabel={`붙인 사진 ${imageIndex + 1} 빼기`}
              onRemove={() => setImages((currentImages) => currentImages.filter((currentImage) => currentImage.uri !== image.uri))}
            />
          ))}
          {remainingImageCount > 0 && <SbAttachmentAddTile label="사진 더하기" accessibilityLabel={`사진 더하기, ${remainingImageCount}장 더 붙일 수 있어요`} onPress={onAddImagePressed} />}
        </View>

        <SbSectionHeader title="진단 정보" />
        <SbRowGroup>
        <SbSwitchRow
          iconName={SETTINGS_ROW_ICONS.diagnostics}
          title="진단 정보 함께 보내기"
          detail="앱 버전, 기기, 최근 화면 이동, API 호출과 오류 기록을 보내 문제를 다시 만들어 볼 수 있어요"
          isOn={shouldIncludeDiagnostics}
          accessibilityLabel="진단 정보 함께 보내기"
          onToggled={setShouldIncludeDiagnostics}
        />
        {shouldIncludeDiagnostics && (
          <SbDisclosureRow
            iconName={SETTINGS_ROW_ICONS.diagnosticsPreview}
            title="무엇을 보내는지 보기"
            trailingLabel={isDiagnosticsExpanded ? '접기' : '펼치기'}
            isExpanded={isDiagnosticsExpanded}
            accessibilityLabel="보내는 진단 정보 보기"
            onPress={onDiagnosticsExpandPressed}
          />
        )}
        </SbRowGroup>
        {shouldIncludeDiagnostics && isDiagnosticsExpanded && diagnosticsPreview !== undefined && (
          <View style={[styles.block, styles.previewLines]}>
            {toDiagnosticsPreviewLines(diagnosticsPreview).map((previewLine) => (
              <View key={previewLine.label} style={styles.previewLine}>
                <SbText variant="caption" color={colors.tertiaryLabel}>
                  {previewLine.label}
                </SbText>
                <SbText variant="caption" color={colors.label}>
                  {previewLine.value}
                </SbText>
              </View>
            ))}
          </View>
        )}
        <View style={styles.block}>
          <SbText variant="caption" color={colors.tertiaryLabel}>
            {ALWAYS_SENT_NOTE}
          </SbText>
        </View>

        <View style={styles.block}>
          <SbTextField
            label="답을 받을 이메일 (선택)"
            value={replyEmail}
            placeholder="name@example.com"
            maximumLength={MAXIMUM_REPLY_EMAIL_LENGTH}
            keyboardType="email-address"
            helperText="적어 주시면 답할 때만 써요"
            errorText={formCheck.replyEmailErrorText}
            onChangeText={setReplyEmail}
          />
        </View>
        {sendFailure !== undefined && <SbInlineErrorState message={sendFailure.userMessage} errorCode={sendFailure.errorCode} onRetry={onSubmitPressed} />}
      </ScrollView>
      <SbBottomActionBar primaryAction={<SbFilledButton label={isSending ? '보내는 중이에요' : '보내기'} accessibilityLabel="의견 보내기" onPress={onSubmitPressed} />} />
    </SbScreen>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge, gap: sbSpacing.medium },
  block: { paddingHorizontal: sbSpacing.pageHorizontal, gap: sbSpacing.small },
  chips: { flexDirection: 'row', flexWrap: 'wrap' },
  attachments: { flexDirection: 'row', flexWrap: 'wrap' },
  previewLines: { gap: sbSpacing.extraSmall },
  previewLine: { gap: sbSpacing.hairline },
});
