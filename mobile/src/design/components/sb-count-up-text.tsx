import { useEffect, useRef, useState } from 'react';

import { useIsMotionReduced } from '../theme/use-is-motion-reduced';
import { type SbTextVariant, sbMotion, toCountUpProgress } from '../tokens';
import { SbText } from './sb-text';

interface SbCountUpTextProps {
  targetValue: number;
  /** 숫자 뒤에 붙는 단위 (예: 일) */
  unit: string;
  /** 숫자 앞에 붙는 글자 (예: +) */
  prefix?: string;
  numberOfLines?: number;
  variant: SbTextVariant;
  color: string;
}

/**
 * 바뀐 숫자 세기: 처음 그릴 때는 값 그대로, 값이 실제로 바뀔 때만 이전 값 > 새 값으로 셈 (#140)
 * 화면에 돌아올 때마다 다시 세지 않음. 동작 줄이기가 켜져 있으면 새 값을 바로 보여 줌
 */
export function SbCountUpText({ targetValue, unit, prefix = '', variant, color, numberOfLines }: SbCountUpTextProps) {
  const isMotionReduced = useIsMotionReduced();
  const [shownValue, setShownValue] = useState(targetValue);
  // 마지막으로 다 센 값 (다음 변화의 출발점)
  const settledValueRef = useRef(targetValue);

  useEffect(() => {
    const startValue = settledValueRef.current;
    settledValueRef.current = targetValue;
    if (startValue === targetValue) return;
    if (isMotionReduced) {
      setShownValue(targetValue);
      return;
    }
    const startedAt = Date.now();
    let frameId = requestAnimationFrame(function advance() {
      const linearProgress = Math.min((Date.now() - startedAt) / sbMotion.countUpMilliseconds, 1);
      setShownValue(Math.round(startValue + (targetValue - startValue) * toCountUpProgress(linearProgress)));
      if (linearProgress < 1) frameId = requestAnimationFrame(advance);
    });
    return () => {
      cancelAnimationFrame(frameId);
      setShownValue(targetValue);
    };
  }, [isMotionReduced, targetValue]);

  return (
    <SbText variant={variant} color={color} numberOfLines={numberOfLines}>
      {`${prefix}${shownValue}${unit}`}
    </SbText>
  );
}
