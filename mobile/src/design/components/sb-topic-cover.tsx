import { Image } from 'expo-image';
import { StyleSheet, View } from 'react-native';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';

import { useSbTheme } from '../theme/use-sb-theme';
import { type SbTopicCoverSelection, toSbTopicCoverSource } from './sb-topic-cover-sources';

// 판 그라데이션 id (한 Svg 안에서만 쓰여 카드마다 같아도 됨)
const PANEL_GRADIENT_ID = 'sbTopicCoverPanel';

/** 주제 커버 (#125): 주제 색조 판(부모 가득) + 3D 주제 그림(투명, 잘리지 않게 가운데 맞춤). 꾸밈이라 읽기 도우미는 건너뜀 */
export function SbTopicCover({ kind, variantSeed }: SbTopicCoverSelection) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.fill} accessible={false} importantForAccessibility="no-hide-descendants">
      {/* Svg 는 크기를 직접 줘야 웹에서 기본 300x150 으로 줄지 않음 */}
      <Svg width="100%" height="100%" style={StyleSheet.absoluteFill}>
        <Defs>
          <LinearGradient id={PANEL_GRADIENT_ID} x1="0" y1="0" x2="1" y2="1">
            <Stop offset="0" stopColor={colors.topicCoverPanelStart} />
            <Stop offset="1" stopColor={colors.topicCoverPanelEnd} />
          </LinearGradient>
        </Defs>
        <Rect width="100%" height="100%" fill={`url(#${PANEL_GRADIENT_ID})`} />
      </Svg>
      <Image source={toSbTopicCoverSource({ kind, variantSeed })} style={StyleSheet.absoluteFill} contentFit="contain" />
    </View>
  );
}

const styles = StyleSheet.create({
  fill: { width: '100%', height: '100%' },
});
