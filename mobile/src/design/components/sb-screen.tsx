import { createContext, type ReactNode, useContext } from 'react';
import { StyleSheet } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { useSbStyles } from '../theme/use-sb-theme';
import type { SbColors } from '../tokens';

/** 탭 화면 안인지: 탭 틀이 true 로 감싼다 (아래 안전 영역을 탭바가 이미 받침) */
export const SbTabSceneContext = createContext(false);

/** 화면 바탕: 테마 바탕색 + 안전 영역 (위, 탭 밖 화면은 아래도: 마지막 줄이 하단 버튼 막대에 가리지 않게 #411) */
export function SbScreen({ children }: { children: ReactNode }) {
  const styles = useSbStyles(createStyles);
  const isTabScene = useContext(SbTabSceneContext);
  return (
    <SafeAreaView edges={isTabScene ? ['top'] : ['top', 'bottom']} style={styles.screen}>
      {children}
    </SafeAreaView>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    screen: { flex: 1, backgroundColor: colors.background },
  });
