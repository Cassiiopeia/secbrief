import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { Image } from 'expo-image';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize, sbSpacing } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbAttachmentThumbnailProps {
  imageUri: string;
  accessibilityLabel: string;
  removeAccessibilityLabel: string;
  onRemove: () => void;
}

/** 붙인 사진 썸네일 (#149): 정사각 사진 + 오른쪽 위 지우기 버튼 */
export function SbAttachmentThumbnail({ imageUri, accessibilityLabel, removeAccessibilityLabel, onRemove }: SbAttachmentThumbnailProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.thumbnail}>
      <Image source={{ uri: imageUri }} style={styles.image} contentFit="cover" accessibilityLabel={accessibilityLabel} />
      <View style={styles.removeCorner}>
        <SbPressable accessibilityLabel={removeAccessibilityLabel} onPress={onRemove} feedback="dim" hitSlop={REMOVE_HIT_SLOP}>
          <View style={styles.removeButton}>
            <MaterialIcons name="close" size={sbSize.attachmentRemoveIcon} color={colors.background} />
          </View>
        </SbPressable>
      </View>
    </View>
  );
}

/** 사진 더하기 칸 (#149): 썸네일과 같은 크기의 점선 칸 + 아이콘 + 글 */
export function SbAttachmentAddTile({ label, accessibilityLabel, onPress }: { label: string; accessibilityLabel: string; onPress: () => void }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <SbPressable accessibilityLabel={accessibilityLabel} accessibilityRole="button" onPress={onPress}>
      <View style={[styles.thumbnail, styles.addTile]}>
        <MaterialIcons name="add-photo-alternate" size={sbSize.rowIcon} color={colors.secondaryLabel} />
        <SbText variant="caption" color={colors.secondaryLabel}>
          {label}
        </SbText>
      </View>
    </SbPressable>
  );
}

// 지우기 버튼 터치 영역 넓히기 (보이는 크기는 작게)
const REMOVE_HIT_SLOP = { top: sbSpacing.compact, right: sbSpacing.compact, bottom: sbSpacing.compact, left: sbSpacing.compact };

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    thumbnail: {
      width: sbSize.attachmentThumbnail,
      height: sbSize.attachmentThumbnail,
      borderRadius: sbRadius.thumbnail,
      overflow: 'hidden',
      backgroundColor: colors.surfaceRaised,
    },
    image: { width: '100%', height: '100%' },
    removeCorner: { position: 'absolute', top: sbSpacing.extraSmall, right: sbSpacing.extraSmall },
    removeButton: { padding: sbSpacing.hairline, borderRadius: sbRadius.pill, backgroundColor: colors.label },
    addTile: {
      alignItems: 'center',
      justifyContent: 'center',
      gap: sbSpacing.extraSmall,
      borderWidth: StyleSheet.hairlineWidth,
      borderStyle: 'dashed',
      borderColor: colors.secondaryLabel,
    },
  });
