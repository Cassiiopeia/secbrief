import { useState } from 'react';
import { Platform, StyleSheet, TextInput, type TextInputProps, type TextStyle, View } from 'react-native';

import { toSbCappedTextSize, useSbAllowsFontScaling } from '../theme/use-sb-font-scale';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumFontScale, sbRadius, sbSize, sbSpacing, sbTypography } from '../tokens';
import { SbText } from './sb-text';

interface SbTextFieldProps {
  label: string;
  value: string;
  placeholder: string;
  maximumLength: number;
  /** 여러 줄 (제보 내용) */
  isMultiline?: boolean;
  /** 글자 수 표시 (n / 최대) */
  shouldShowCount?: boolean;
  /** 칸 아래 안내 (오류면 errorText 가 우선) */
  helperText?: string;
  errorText?: string;
  keyboardType?: TextInputProps['keyboardType'];
  onChangeText: (text: string) => void;
}

const BORDER_WIDTH = 1;
const FOCUS_BORDER_WIDTH = 2;
// 웹 브라우저 기본 초점 고리 끄기 (SbSearchField 와 같은 값). 웹 전용 CSS 값이라 React Native 타입에 없음
const webFocusRingOffStyle = (Platform.OS === 'web' ? { outlineStyle: 'none' } : {}) as unknown as TextStyle;

/** 입력칸 (#149): 칸 이름 + 테두리 칸(초점이면 굵게) + 아래 안내·오류·글자 수 */
export function SbTextField({
  label,
  value,
  placeholder,
  maximumLength,
  isMultiline = false,
  shouldShowCount = false,
  helperText,
  errorText,
  keyboardType,
  onChangeText,
}: SbTextFieldProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const [isFocused, setIsFocused] = useState(false);
  const bottomText = errorText ?? helperText;
  const allowsFontScaling = useSbAllowsFontScaling('body');
  return (
    <View style={styles.wrap}>
      <SbText variant="sectionTitle" color={colors.label}>
        {label}
      </SbText>
      <View style={[styles.field, isFocused && styles.focusedField, errorText !== undefined && styles.errorField]}>
        <TextInput
          value={value}
          onChangeText={onChangeText}
          onFocus={() => setIsFocused(true)}
          onBlur={() => setIsFocused(false)}
          placeholder={placeholder}
          placeholderTextColor={colors.tertiaryLabel}
          accessibilityLabel={label}
          accessibilityHint={bottomText}
          maxLength={maximumLength}
          maxFontSizeMultiplier={sbMaximumFontScale.text}
          allowFontScaling={allowsFontScaling}
          multiline={isMultiline}
          textAlignVertical={isMultiline ? 'top' : 'center'}
          keyboardType={keyboardType}
          autoCapitalize="none"
          selectionColor={colors.feature}
          style={[styles.input, !allowsFontScaling && toSbCappedTextSize('body'), isMultiline && styles.multilineInput]}
        />
      </View>
      {(bottomText !== undefined || shouldShowCount) && (
        <View style={styles.bottomLine}>
          <View style={styles.bottomText}>
            {bottomText !== undefined && (
              <SbText variant="caption" color={errorText !== undefined ? colors.urgent : colors.tertiaryLabel}>
                {bottomText}
              </SbText>
            )}
          </View>
          {shouldShowCount && (
            <SbText variant="timeLabel" color={colors.tertiaryLabel}>
              {`${value.length} / ${maximumLength}`}
            </SbText>
          )}
        </View>
      )}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    wrap: { gap: sbSpacing.small },
    field: {
      minHeight: sbSize.minimumTouchTarget,
      justifyContent: 'center',
      paddingHorizontal: sbSpacing.compact,
      borderRadius: sbRadius.button,
      borderWidth: BORDER_WIDTH,
      borderColor: colors.separator,
      backgroundColor: colors.surface,
    },
    focusedField: { borderWidth: FOCUS_BORDER_WIDTH, borderColor: colors.feature },
    errorField: { borderColor: colors.urgent },
    input: { ...sbTypography.body, color: colors.label, paddingVertical: sbSpacing.small, ...webFocusRingOffStyle },
    multilineInput: { minHeight: sbSize.multilineInputMinimumHeight },
    bottomLine: { flexDirection: 'row', alignItems: 'flex-start', gap: sbSpacing.small },
    bottomText: { flex: 1 },
  });
