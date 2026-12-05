import { Image } from 'expo-image';
import { StyleSheet } from 'react-native';

import { useSbStyles } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize } from '../tokens';

/** 네이티브 광고 앱 아이콘 (#231): 둥근 정사각, 불러오는 동안 바탕색. 광고 SDK 가 이 자리를 아이콘 자산으로 등록 */
export function SbAdIcon({ imageUrl }: { imageUrl: string }) {
  const styles = useSbStyles(createStyles);
  return <Image source={imageUrl} style={styles.icon} contentFit="cover" cachePolicy="memory-disk" recyclingKey={imageUrl} accessible={false} />;
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    icon: { width: sbSize.adIcon, height: sbSize.adIcon, borderRadius: sbRadius.thumbnail, backgroundColor: colors.skeleton },
  });
