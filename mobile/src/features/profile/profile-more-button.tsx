import { StyleSheet, View } from 'react-native';

import { SbFilledButton, sbSpacing } from '@/design';

import { PROFILE_TEXTS } from './profile-texts';

/** 목록 아래 [더 보기] */
export function ProfileMoreButton({ onPress }: { onPress: () => void }) {
  return (
    <View style={styles.wrap}>
      <SbFilledButton label={PROFILE_TEXTS.moreLabel} tone="quiet" onPress={onPress} />
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { paddingHorizontal: sbSpacing.pageHorizontal, paddingVertical: sbSpacing.small },
});
