import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbRadius, sbSize, sbSpacing, toSbArticleTitleColor } from '../tokens';
import { SbArticleImage, useSbArticleImageState } from './sb-article-image';
import { toSbArticleTitleMaximumLines } from './sb-article-image-layout';
import { type SbArticleSecondaryLine, SbArticleSecondaryLineText } from './sb-article-secondary-line';
import { SbArticleFootnote } from './sb-article-footnote';
import { SbArticleKicker, type SbArticleKickerContent } from './sb-article-kicker';
import { SbCardMetaAction } from './sb-card-meta-action';
import { SbCvssGauge, type SbCvssGaugeValue } from './sb-cvss-gauge';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';
import { SbUnreadDot } from './sb-unread-dot';

/** 제품 칩 (#128): 누르면 그 제품 화면. 이름 뒤에 › 를 붙여 넘어가는 칩임을 보임 */
export interface SbArticleProductChip {
  label: string;
  accessibilityLabel: string;
  onPress: () => void;
}

interface SbArticleRowProps {
  /** card 중간 카드(표면색 상자), compact 조밀한 행(구분선) */
  density: 'card' | 'compact';
  /** 크게 보이는 제목 (번역이 있으면 한국어 제목) */
  title: string;
  /** 제목 아래 작은 줄 (AI 한 줄 요약 또는 번역 항목의 원문 제목) */
  secondaryLine?: SbArticleSecondaryLine;
  /** 제목 위 머리 줄: 상태 배지 0~1개 + 분류 · 출처 · 시간 (#137) */
  kicker: SbArticleKickerContent;
  /** 카드 맨 아래 작은 줄 (예: 관련 보도 N건, 없으면 줄 없음) */
  footnote?: string;
  /** 왼쪽 CVSS 게이지 (점수가 있을 때) */
  cvss?: SbCvssGaugeValue;
  /** 오른쪽 썸네일 대표 이미지 주소 (없거나 못 불러오면 썸네일 없이 제목 전체) */
  imageUrl?: string;
  /** 이미 읽은 소식 (제목을 흐리게) */
  isRead?: boolean;
  /** 안 읽은 소식 제목 앞 점 (모아 보기, #128). 읽은 소식은 점 없이 같은 자리 */
  hasUnreadDot?: boolean;
  /** 제품 칩 (카탈로그 제품일 때만, #128) */
  productChip?: SbArticleProductChip;
  /** 카드 머리 줄 오른쪽 끝 따로 누르는 버튼 (예: 저장, #240). card 만, 있으면 머리 줄이 카드 너비 전체 */
  metaAction?: ReactNode;
  accessibilityLabel: string;
  onPress: () => void;
}

const PRODUCT_CHIP_SUFFIX = ' ›';
// 제품 칩 보이는 높이 (누름 상자는 SbPressable 이 44 로 넓힘)
const PRODUCT_CHIP_HEIGHT = 26;
const PRODUCT_CHIP_BORDER_WIDTH = 1;

/**
 * 소식 행 2종(중간 카드·조밀한 행): (CVSS 게이지) + 글 + (실제 이미지 썸네일), 문구는 화면이 넘김
 * 글 위계 (#137): 머리 줄(상태 배지 + 분류 · 출처 · 시간) > 제목 > (AI 한 줄 요약) > (아래 작은 줄) > (제품 칩). 해시태그는 상세에서만
 */
export function SbArticleRow({
  density,
  title,
  secondaryLine,
  kicker,
  footnote,
  cvss,
  imageUrl,
  isRead = false,
  hasUnreadDot = false,
  productChip,
  metaAction,
  accessibilityLabel,
  onPress,
}: SbArticleRowProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isCard = density === 'card';
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(imageUrl);
  const hasMetaAction = isCard && metaAction !== undefined;
  // 제품 칩은 누름 영역 밖에 둠 (누를 수 있는 것 안에 또 누를 수 있는 것을 넣지 않음)
  return (
    <View style={isCard ? styles.cardWrap : styles.compactWrap}>
      <View>
        <View style={isCard ? styles.card : styles.compact}>
          <SbPressable accessibilityLabel={accessibilityLabel} onPress={onPress} feedback="dim">
            <View style={styles.body}>
              {hasMetaAction && <SbArticleKicker kicker={kicker} hasTrailingAction />}
              <View style={styles.content}>
                {cvss !== undefined && <SbCvssGauge value={cvss} />}
                <View style={styles.text}>
                  {!hasMetaAction && <SbArticleKicker kicker={kicker} />}
                  <View>
                    {hasUnreadDot && (
                      <View style={styles.unreadDot}>
                        <SbUnreadDot isVisible={!isRead} />
                      </View>
                    )}
                    <SbText
                      variant="streamTitle"
                      color={toSbArticleTitleColor(colors, isRead)}
                      numberOfLines={toSbArticleTitleMaximumLines(
                        shownImageUrl !== undefined,
                        isCard ? sbMaximumLines.cardTitle : sbMaximumLines.compactTitle,
                      )}>
                      {title}
                    </SbText>
                  </View>
                  {secondaryLine !== undefined && <SbArticleSecondaryLineText secondaryLine={secondaryLine} />}
                  {footnote !== undefined && <SbArticleFootnote text={footnote} />}
                </View>
                {shownImageUrl !== undefined && (
                  <View style={[styles.thumbnail, !isCard && styles.compactThumbnail]}>
                    <SbArticleImage imageUrl={shownImageUrl} onImageFailed={onImageFailed} />
                  </View>
                )}
              </View>
            </View>
          </SbPressable>
          {productChip !== undefined && (
            <View style={styles.productChipRow}>
              <SbPressable accessibilityLabel={productChip.accessibilityLabel} onPress={productChip.onPress}>
                <View style={styles.productChip}>
                  <SbText variant="badgeLabel" color={colors.label} numberOfLines={sbMaximumLines.singleLine}>
                    {`${productChip.label}${PRODUCT_CHIP_SUFFIX}`}
                  </SbText>
                </View>
              </SbPressable>
            </View>
          )}
        </View>
        {hasMetaAction && <SbCardMetaAction placement="row">{metaAction}</SbCardMetaAction>}
      </View>
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    cardWrap: { paddingHorizontal: sbSpacing.tileHorizontal, paddingBottom: sbSpacing.tileGap },
    compactWrap: { paddingHorizontal: sbSpacing.pageHorizontal },
    content: { flexDirection: 'row', alignItems: 'flex-start', gap: sbSpacing.compact },
    // 카드 너비 머리 줄 + 글 줄
    body: { gap: sbSpacing.extraSmall },
    card: { gap: sbSpacing.compact, padding: sbSpacing.medium, borderRadius: sbRadius.tile, backgroundColor: colors.surface },
    // 구분선은 글 시작 위치에 맞춤 (화면 끝까지 긋지 않음)
    compact: {
      paddingVertical: sbSpacing.compact,
      borderBottomWidth: StyleSheet.hairlineWidth,
      borderBottomColor: colors.separator,
    },
    text: { flex: 1, gap: sbSpacing.extraSmall },
    thumbnail: {
      width: sbSize.articleThumbnail,
      height: sbSize.articleThumbnail,
      borderRadius: sbRadius.thumbnail,
      overflow: 'hidden',
      backgroundColor: colors.surfaceRaised,
    },
    compactThumbnail: { width: sbSize.compactThumbnail, height: sbSize.compactThumbnail },
    // 제목 첫 줄 가운데 높이, 글 시작 위치 왼쪽 바깥 (읽은 소식과 제목 시작이 같게)
    unreadDot: {
      position: 'absolute',
      left: -(sbSize.unreadDot + sbSpacing.extraSmall),
      top: sbSpacing.small - sbSpacing.hairline,
    },
    // 칩 누름 상자(44)가 위아래 여백을 품어 줄 사이는 띄우지 않음
    productChipRow: { flexDirection: 'row', marginVertical: -sbSpacing.small },
    productChip: {
      justifyContent: 'center',
      minHeight: PRODUCT_CHIP_HEIGHT,
      paddingHorizontal: sbSpacing.small,
      borderRadius: sbRadius.pill,
      borderWidth: PRODUCT_CHIP_BORDER_WIDTH,
      borderColor: colors.label,
    },
  });
