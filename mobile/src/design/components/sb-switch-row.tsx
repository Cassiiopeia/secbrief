import { Switch } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { playSbHaptic } from './sb-haptics';
import { SbPressable } from './sb-pressable';
import { SbRowFrame, type SbRowIconName } from './sb-row-frame';

interface SbSwitchRowProps {
  /** 줄 앞 아이콘 */
  iconName?: SbRowIconName;
  title: string;
  detail?: string;
  isOn: boolean;
  /** 바꿀 수 없는 상태 (스위치 흐리게, 누름 없음) */
  isDisabled?: boolean;
  accessibilityLabel: string;
  onToggled: (isOn: boolean) => void;
}

/**
 * 설정 스위치 행: 제목 + (설명) + 오른쪽 스위치 + 아래 구분선 (SbListRow 와 같은 틀)
 * 행 전체가 누름 대상 (스위치만 누르면 31pt 로 작음, #141). 읽기 도우미에는 행 하나가 스위치로 읽힘
 */
export function SbSwitchRow({ iconName, title, detail, isOn, isDisabled = false, accessibilityLabel, onToggled }: SbSwitchRowProps) {
  const { colors } = useSbTheme();
  const onValueChange = (isNextOn: boolean) => {
    playSbHaptic('light');
    onToggled(isNextOn);
  };
  return (
    <SbPressable
      accessibilityLabel={accessibilityLabel}
      accessibilityRole="switch"
      accessibilityState={{ checked: isOn, disabled: isDisabled }}
      onPress={isDisabled ? undefined : () => onValueChange(!isOn)}
      feedback="dim">
      <SbRowFrame
        iconName={iconName}
        title={title}
        detail={detail}
        isTitleDimmed={isDisabled}
        trailing={
          <Switch
            value={isOn}
            disabled={isDisabled}
            onValueChange={onValueChange}
            // 행이 스위치 역할을 하므로 스위치는 읽기 도우미에서 숨김 (같은 것을 두 번 읽지 않게)
            accessible={false}
            importantForAccessibility="no-hide-descendants"
            trackColor={{ false: colors.surfaceRaised, true: colors.accent }}
            thumbColor={isOn ? colors.onAccent : colors.tertiaryLabel}
            // iOS 꺼진 궤도 바탕 (trackColor.false 가 iOS 에서는 적용되지 않음)
            ios_backgroundColor={colors.surfaceRaised}
          />
        }
      />
    </SbPressable>
  );
}
