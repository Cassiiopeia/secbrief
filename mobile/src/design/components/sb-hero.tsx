import { StyleSheet, View } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbIconEmblem } from './sb-icon-emblem';
import { SbText } from './sb-text';

interface SbHeroProps {
  iconName: SbIconName;
  title: string;
  /** 제목 아래 안내 줄 (한 줄씩) */
  messages: string[];
}

/** 가운데 결과 안내: 그림 판 > 제목 > 안내 줄 (결과 화면) */
export function SbHero({ iconName, title, messages }: SbHeroProps) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.hero}>
      <SbIconEmblem iconName={iconName} />
      <View accessibilityRole="header">
        <SbText variant="detailTitle" color={colors.label} isCentered>
          {title}
        </SbText>
      </View>
      <View>
        {messages.map((message) => (
          <SbText key={message} variant="body" color={colors.secondaryLabel} isCentered>
            {message}
          </SbText>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  hero: { alignItems: 'center', gap: sbSpacing.medium, paddingHorizontal: sbSpacing.extraLarge },
});
