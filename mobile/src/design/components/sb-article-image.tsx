import { Image } from 'expo-image';
import { useState } from 'react';
import { type LayoutChangeEvent, PixelRatio, StyleSheet, View } from 'react-native';

import { toSizedArticleImageUrl } from '@/core/config/article-image-width';

import { useIsMotionReduced } from '../theme/use-is-motion-reduced';
import { useSbStyles } from '../theme/use-sb-theme';
import { type SbColors, sbMotion } from '../tokens';
import { toSbShownArticleImageUrl } from './sb-article-image-layout';
import { SbTopicCover } from './sb-topic-cover';
import type { SbTopicCoverSelection } from './sb-topic-cover-sources';

/** 소식 대표 이미지 상태: 보일 주소(없거나 실패면 없음) + 실패 알림 */
export interface SbArticleImageState {
  shownImageUrl?: string;
  onImageFailed: () => void;
}

/**
 * 소식 대표 이미지 주소 > 보일 주소 (불러오기 실패한 주소는 없음으로, 주소가 바뀌면 다시 시도)
 * 이미지를 품는 부품이 이 값으로 그림 자리 유무와 제목 줄 수를 정함 (실패하면 글만 있는 배치)
 */
export function useSbArticleImageState(imageUrl: string | undefined): SbArticleImageState {
  const [failedImageUrl, setFailedImageUrl] = useState<string>();
  return { shownImageUrl: toSbShownArticleImageUrl(imageUrl, failedImageUrl), onImageFailed: () => setFailedImageUrl(imageUrl) };
}

interface SbArticleImageProps {
  /** 소식 대표 이미지 주소 (실제 이미지만, 대신 보일 그림 없음) */
  imageUrl: string;
  /** 불러오기 실패 (부모가 그림 자리를 치우거나 주제 커버로 바꿈) */
  onImageFailed: () => void;
}

/**
 * 소식 대표 이미지: 부모 크기를 가득 채움, 불러오는 동안은 바탕색
 * 자리 폭을 잰 뒤 그 폭에 맞는 서버 사본을 요청 (#152, 목록 썸네일은 240px 사본)
 */
export function SbArticleImage({ imageUrl, onImageFailed }: SbArticleImageProps) {
  const styles = useSbStyles(createStyles);
  const isMotionReduced = useIsMotionReduced();
  const [displayWidthPoints, setDisplayWidthPoints] = useState(0);
  const onFrameLayout = (event: LayoutChangeEvent) => setDisplayWidthPoints(event.nativeEvent.layout.width);
  const sizedImageUrl = displayWidthPoints > 0 ? toSizedArticleImageUrl(imageUrl, displayWidthPoints, PixelRatio.get()) : undefined;
  return (
    <View style={styles.image} onLayout={onFrameLayout}>
      {sizedImageUrl === undefined ? null : (
        <Image
          source={sizedImageUrl}
          style={styles.fill}
          contentFit="cover"
          cachePolicy="disk"
          recyclingKey={sizedImageUrl}
          transition={isMotionReduced ? null : sbMotion.imageFadeMilliseconds}
          // 장식 그림 (제목이 같은 내용을 읽어 줌)
          accessible={false}
          onError={onImageFailed}
        />
      )}
    </View>
  );
}

interface SbArticleCoverProps {
  /** 소식 대표 이미지 주소 (없거나 못 불러오면 주제 커버) */
  imageUrl?: string;
  topicCover: SbTopicCoverSelection;
}

/** 큰 카드 그림 자리 (#125): 실제 이미지 > (없음·불러오기 실패) 주제 커버. 부모 크기를 가득 채움 */
export function SbArticleCover({ imageUrl, topicCover }: SbArticleCoverProps) {
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(imageUrl);
  return shownImageUrl === undefined ? <SbTopicCover {...topicCover} /> : <SbArticleImage imageUrl={shownImageUrl} onImageFailed={onImageFailed} />;
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    image: { width: '100%', height: '100%', backgroundColor: colors.surfaceRaised },
    fill: { width: '100%', height: '100%' },
  });
