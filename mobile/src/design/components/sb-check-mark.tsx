import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { useEffect, useRef } from 'react';
import Animated, { useAnimatedStyle, useSharedValue, withSpring } from 'react-native-reanimated';

import { useIsMotionReduced } from '../theme/use-is-motion-reduced';
import { sbMotion } from '../tokens';

interface SbCheckMarkProps {
  isChecked: boolean;
  size: number;
  color: string;
}

/** 체크 표시: 켤 때만 살짝 튀어나옴 (처음부터 켜져 있던 것과 동작 줄이기는 그대로 보임) */
export function SbCheckMark({ isChecked, size, color }: SbCheckMarkProps) {
  const isMotionReduced = useIsMotionReduced();
  const scale = useSharedValue(1);
  const previousChecked = useRef(isChecked);
  useEffect(() => {
    const isNewlyChecked = isChecked && !previousChecked.current;
    previousChecked.current = isChecked;
    if (!isNewlyChecked || isMotionReduced) return;
    scale.set(sbMotion.checkPopStartScale);
    scale.set(withSpring(1, sbMotion.checkPopSpring));
  }, [isChecked, isMotionReduced, scale]);
  const animatedStyle = useAnimatedStyle(() => ({ transform: [{ scale: scale.value }] }));
  if (!isChecked) return null;
  return (
    <Animated.View style={animatedStyle}>
      <MaterialIcons name="check" size={size} color={color} />
    </Animated.View>
  );
}
