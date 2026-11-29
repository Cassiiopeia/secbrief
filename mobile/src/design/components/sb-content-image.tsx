import { Image } from 'expo-image';
import { useMemo } from 'react';
import { StyleSheet } from 'react-native';

import { useIsMotionReduced } from '../theme/use-is-motion-reduced';
import { useSbStyles } from '../theme/use-sb-theme';
import { type SbColors, sbMotion } from '../tokens';

interface SbContentImageProps {
  /** 이미지 주소 (실패하면 부모가 자리를 치움: useSbArticleImageState) */
  imageUrl: string;
  /** 가로 / 세로 (서버가 준 크기로 자리를 먼저 잡아 글이 밀리지 않게) */
  aspectRatio: number;
  /** 화면 읽기 설명 (없으면 장식으로 건너뜀) */
  accessibilityLabel?: string;
  onImageFailed: () => void;
}

/** 내용 이미지 (공지 모달·공지 상세): 부모 너비 가득 + 비율 고정, 불러오는 동안은 바탕색 */
export function SbContentImage({ imageUrl, aspectRatio, accessibilityLabel, onImageFailed }: SbContentImageProps) {
  const styles = useSbStyles(createStyles);
  const isMotionReduced = useIsMotionReduced();
  // 비율은 이미지마다 달라 이름 붙인 스타일을 그 값으로 만듦
  const ratioStyles = useMemo(() => StyleSheet.create({ ratio: { aspectRatio } }), [aspectRatio]);
  return (
    <Image
      source={imageUrl}
      style={[styles.image, ratioStyles.ratio]}
      contentFit="cover"
      cachePolicy="disk"
      recyclingKey={imageUrl}
      transition={isMotionReduced ? null : sbMotion.imageFadeMilliseconds}
      accessible={accessibilityLabel !== undefined}
      accessibilityLabel={accessibilityLabel}
      accessibilityRole={accessibilityLabel === undefined ? undefined : 'image'}
      onError={onImageFailed}
    />
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    image: { width: '100%', backgroundColor: colors.surfaceRaised },
  });
