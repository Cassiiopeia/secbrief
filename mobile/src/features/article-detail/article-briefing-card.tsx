import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { SbBriefParagraph, type SbColors, SbNumberedList, SbSourceCheckNote, SbText, sbLineWidth, toSbPanelStyle, sbSpacing, useSbStyles, useSbTheme } from '@/design';

import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { InterestSubscribePill } from '../interests/interest-subscribe-controls';
import { type AffectedTargetView, type ArticleBriefingView, BRIEFING_SECTION_TITLES, ORIGINAL_ARTICLE_LINK_LABEL, toProductTargetIndex } from './article-briefing-view';
import { useBriefingGlossary } from './use-briefing-glossary';

/**
 * AI 브리핑 카드 (기사 상세): 맨 위 한 줄 요약(제목 없음) > 무슨 일이 있었나요 > 왜 중요한가요 > 영향을 받는 대상 > 이렇게 대응해요 > AI 안내 한 줄 + 원문 보기
 * 카드 안 글은 모두 AI 가 쓴 것. AI 표시는 맨 아래 한 줄로만 (#257). 값이 없는 구역(대응 포함)은 숨김
 */
export function ArticleBriefingCard({ briefing, onOpenOriginal }: { briefing: ArticleBriefingView; onOpenOriginal: () => void }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const { renderText, sheet } = useBriefingGlossary();
  const lead = renderText(briefing.oneLine);
  const plainLead = typeof lead === 'string';
  return (
    <View style={styles.wrap}>
      <View style={styles.card}>
        <View style={styles.lead} accessible={plainLead}
          accessibilityLabel={plainLead ? briefing.oneLineAccessibilityLabel : undefined}>
          <SbText variant="briefLead" color={colors.label}>
            {lead}
          </SbText>
        </View>
        <View style={styles.sections}>
          {briefing.whatHappened !== undefined && (
            <BriefingSection title={BRIEFING_SECTION_TITLES.whatHappened}>
              <SbBriefParagraph text={renderText(briefing.whatHappened)} />
            </BriefingSection>
          )}
          {briefing.whyItMatters !== undefined && (
            <View style={styles.callout}>
              <BriefingSectionTitle title={BRIEFING_SECTION_TITLES.whyItMatters} color={colors.label} />
              <SbText variant="reading" color={colors.label}>
                {renderText(briefing.whyItMatters)}
              </SbText>
            </View>
          )}
          {briefing.affectedTargets.length > 0 && (
            <BriefingSection title={BRIEFING_SECTION_TITLES.affectedTargets}>
              <AffectedTargetList affectedTargets={briefing.affectedTargets} productCode={briefing.productCode} />
            </BriefingSection>
          )}
          {briefing.actions.length > 0 && (
            <BriefingSection title={BRIEFING_SECTION_TITLES.actions}>
              <SbNumberedList items={briefing.actions} renderItem={renderText} />
            </BriefingSection>
          )}
          <SbSourceCheckNote message={briefing.aiSourceNote} action={{ label: ORIGINAL_ARTICLE_LINK_LABEL, onPress: onOpenOriginal }} />
        </View>
      </View>
      {sheet}
    </View>
  );
}

/** 브리핑 구역: 구역 제목(머리글 역할) > 내용 */
function BriefingSection({ title, children }: { title: string; children: ReactNode }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.section}>
      <BriefingSectionTitle title={title} color={colors.label} />
      {children}
    </View>
  );
}

function BriefingSectionTitle({ title, color }: { title: string; color: string }) {
  return (
    <View accessibilityRole="header">
      <SbText variant="sectionTitle" color={color}>
        {title}
      </SbText>
    </View>
  );
}

/**
 * 영향을 받는 대상 목록: 대상 이름(굵게) > 버전 범위·조건(고정폭, 서버 값 그대로). 줄 사이 구분선
 * 카탈로그 제품 기사면 그 제품 이름이 든 줄에 알림 받기 알약 (없으면 끝에 제품 줄을 따로, #128 시안 b)
 */
function AffectedTargetList({ affectedTargets, productCode }: { affectedTargets: AffectedTargetView[]; productCode?: string }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const product = useTagCatalogIndex().findTag('PRODUCT', productCode);
  const productTargetIndex = product === undefined ? -1 : toProductTargetIndex(affectedTargets, [product.name, product.shortName]);
  const productPill = product === undefined ? undefined : <InterestSubscribePill tag={{ kind: 'PRODUCT', code: product.code }} />;
  return (
    <View role="list">
      {affectedTargets.map((affectedTarget, targetIndex) => (
        <View key={`${targetIndex}-${affectedTarget.target}`} style={[styles.affectedTargetRow, targetIndex > 0 && styles.affectedTargetSeparator]}>
          <View style={styles.affectedTarget} role="listitem" accessible accessibilityLabel={affectedTarget.accessibilityLabel}>
            <SbText variant="rowTitle" color={colors.label}>
              {affectedTarget.target}
            </SbText>
            {affectedTarget.detail !== undefined && (
              <SbText variant="factValue" color={colors.secondaryLabel}>
                {affectedTarget.detail}
              </SbText>
            )}
          </View>
          {targetIndex === productTargetIndex && productPill}
        </View>
      ))}
      {product !== undefined && productTargetIndex === -1 && (
        <View style={[styles.affectedTargetRow, affectedTargets.length > 0 && styles.affectedTargetSeparator]}>
          <View style={styles.affectedTarget} role="listitem">
            <SbText variant="rowTitle" color={colors.label}>
              {product.name}
            </SbText>
          </View>
          {productPill}
        </View>
      )}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    wrap: { paddingHorizontal: sbSpacing.tileHorizontal, paddingBottom: sbSpacing.tileGap },
    card: { ...toSbPanelStyle(colors), overflow: 'hidden' },
    lead: { padding: sbSpacing.medium, borderBottomWidth: sbLineWidth, borderBottomColor: colors.separator },
    sections: { gap: sbSpacing.large, padding: sbSpacing.medium },
    section: { gap: sbSpacing.small },
    // '왜 중요한가': 왼쪽 민트 선이 상태 표시
    callout: { gap: sbSpacing.extraSmall, paddingLeft: sbSpacing.compact, borderLeftWidth: sbSpacing.hairline, borderLeftColor: colors.urgent },
    affectedTargetRow: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
    affectedTarget: { flex: 1, gap: sbSpacing.hairline },
    // 둘째 줄부터 위 구분선 (첫 줄은 구역 제목 바로 아래에 붙음)
    affectedTargetSeparator: {
      marginTop: sbSpacing.small,
      paddingTop: sbSpacing.small,
      borderTopWidth: sbLineWidth,
      borderTopColor: colors.separator,
    },
  });
