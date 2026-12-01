import { useEffect, useState } from 'react';
import { Platform, StyleSheet, View } from 'react-native';
import { NativeAd, NativeAdView, NativeAsset, NativeAssetType } from 'react-native-google-mobile-ads';

import { toFeedNativeAdUnitId } from '@/core/config/ad-config';
import { SbBadge, SbText, type SbColors, sbMaximumLines, sbSize, sbSpacing, useSbStyles, useSbTheme } from '@/design';

import { useAdReadiness } from './ad-readiness-store';

// 광고 표시 (Google 네이티브 광고 정책: 광고임을 알리는 표시 필수)
const AD_ATTRIBUTION_LABEL = '광고';

/**
 * 소식 목록 네이티브 광고 한 칸 (#231): 광고 배지 + 광고주 > 제목 > 설명 > 행동 버튼, 소식 조밀한 행과 같은 여백·구분선
 * 준비 전·단위 없음·불러오기 실패면 아무것도 그리지 않음 (빈 자리 없음). 칸이 사라질 때 광고 해제
 */
export function FeedNativeAd() {
  const { canRequestAds } = useAdReadiness();
  const adUnitId = toFeedNativeAdUnitId(Platform.OS, __DEV__);
  const [nativeAd, setNativeAd] = useState<NativeAd | undefined>(undefined);

  useEffect(() => {
    if (!canRequestAds || adUnitId === undefined) return;
    let loadedAd: NativeAd | undefined;
    let isCancelled = false;
    NativeAd.createForAdRequest(adUnitId)
      .then((ad) => {
        if (isCancelled) {
          ad.destroy();
          return;
        }
        loadedAd = ad;
        setNativeAd(ad);
      })
      .catch((error: unknown) => console.warn('[ads] native load failed', error));
    return () => {
      isCancelled = true;
      loadedAd?.destroy();
    };
  }, [canRequestAds, adUnitId]);

  if (nativeAd === undefined) return null;
  return <FeedNativeAdContent nativeAd={nativeAd} />;
}

/** 불러온 광고 그리기 (글 자산은 View 로 감싸 등록: SbText 는 ref 를 넘기지 않음) */
function FeedNativeAdContent({ nativeAd }: { nativeAd: NativeAd }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <NativeAdView nativeAd={nativeAd} style={styles.row}>
      <View style={styles.content}>
        <View style={styles.kicker}>
          <SbBadge label={AD_ATTRIBUTION_LABEL} tone="neutral" />
          {nativeAd.advertiser !== null && (
            <NativeAsset assetType={NativeAssetType.ADVERTISER}>
              <View collapsable={false} style={styles.advertiser}>
                <SbText variant="kicker" color={colors.tertiaryLabel} numberOfLines={sbMaximumLines.singleLine}>
                  {nativeAd.advertiser}
                </SbText>
              </View>
            </NativeAsset>
          )}
        </View>
        <NativeAsset assetType={NativeAssetType.HEADLINE}>
          <View collapsable={false}>
            <SbText variant="streamTitle" color={colors.label} numberOfLines={sbMaximumLines.compactTitle}>
              {nativeAd.headline}
            </SbText>
          </View>
        </NativeAsset>
        {nativeAd.body !== '' && (
          <NativeAsset assetType={NativeAssetType.BODY}>
            <View collapsable={false}>
              <SbText variant="caption" color={colors.secondaryLabel} numberOfLines={sbMaximumLines.singleLine}>
                {nativeAd.body}
              </SbText>
            </View>
          </NativeAsset>
        )}
        {nativeAd.callToAction !== '' && (
          <NativeAsset assetType={NativeAssetType.CALL_TO_ACTION}>
            <View collapsable={false} style={styles.callToAction}>
              <SbText variant="button" color={colors.label}>
                {nativeAd.callToAction}
              </SbText>
            </View>
          </NativeAsset>
        )}
      </View>
    </NativeAdView>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    row: { paddingHorizontal: sbSpacing.pageHorizontal },
    content: {
      gap: sbSpacing.extraSmall,
      minHeight: sbSize.minimumTouchTarget + sbSpacing.small,
      paddingVertical: sbSpacing.compact,
      borderBottomWidth: StyleSheet.hairlineWidth,
      borderBottomColor: colors.separator,
    },
    kicker: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
    advertiser: { flexShrink: 1 },
    callToAction: { alignSelf: 'flex-start', paddingTop: sbSpacing.extraSmall },
  });
