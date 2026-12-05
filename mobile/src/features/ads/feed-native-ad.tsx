import { useEffect, useState } from 'react';
import { type LayoutChangeEvent, Platform, StyleSheet, View } from 'react-native';
import { NativeAd, NativeAdEventType, NativeAdView, NativeAsset, NativeAssetType } from 'react-native-google-mobile-ads';

import { AD_SMOKE_LOG_MARKERS, isAdSmokeBuild, toFeedNativeAdUnitId } from '@/core/config/ad-config';
import { SbAdIcon, SbBadge, SbText, type SbColors, sbMaximumLines, sbSize, sbSpacing, useSbStyles, useSbTheme } from '@/design';

import { useAdReadiness } from './ad-readiness-store';
import { logAdSmoke } from './ad-smoke-log';
import { toFeedNativeAdView } from './feed-native-ad-view';

// 광고 표시 (Google 네이티브 광고 정책: 광고임을 알리는 표시 필수)
const AD_ATTRIBUTION_LABEL = '광고';

/**
 * 소식 목록 네이티브 광고 한 칸 (#231): (앱 아이콘) + 광고 배지·광고주 > 제목 > 설명 > 행동 버튼, 소식 조밀한 행과 같은 여백·구분선
 * 정책 (support.google.com/admob/answer/6329638): 필수 = 광고 표시·제목·행동 버튼·아이콘(있으면), 대표 이미지·영상은 필수 아님 > 그리지 않음
 * (iOS 는 대표 이미지를 보이려면 GADMediaView 필수라 이미지 자리를 두지 않음). AdChoices 는 SDK 가 오른쪽 위에 얹음 > 그 자리 비움
 * 준비 전·단위 없음·불러오기 실패면 아무것도 그리지 않음 (빈 자리 없음). 칸이 사라질 때 광고 해제
 */
export function FeedNativeAd() {
  const { canRequestAds } = useAdReadiness();
  const adUnitId = toFeedNativeAdUnitId(Platform.OS, __DEV__ || isAdSmokeBuild);
  const [nativeAd, setNativeAd] = useState<NativeAd | undefined>(undefined);

  useEffect(() => {
    if (!canRequestAds || adUnitId === undefined) return;
    let loadedAd: NativeAd | undefined;
    let isCancelled = false;
    logAdSmoke(AD_SMOKE_LOG_MARKERS.nativeAdRequested, adUnitId);
    NativeAd.createForAdRequest(adUnitId)
      .then((ad) => {
        if (isCancelled) {
          ad.destroy();
          return;
        }
        loadedAd = ad;
        logAdSmoke(AD_SMOKE_LOG_MARKERS.nativeAdLoaded, ad.headline);
        // 노출 기록 확인 (그리기 전에 등록, 해제는 destroy 가 함께)
        if (isAdSmokeBuild) ad.addAdEventListener(NativeAdEventType.IMPRESSION, () => logAdSmoke(AD_SMOKE_LOG_MARKERS.nativeAdImpression));
        setNativeAd(ad);
      })
      .catch((error: unknown) => {
        console.warn('[ads] native load failed', error);
        logAdSmoke(AD_SMOKE_LOG_MARKERS.nativeLoadFailed, error);
      });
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
  const adView = toFeedNativeAdView(nativeAd);
  return (
    <NativeAdView nativeAd={nativeAd} style={styles.row}>
      <View style={styles.content} onLayout={isAdSmokeBuild ? onAdSmokeLaidOut : undefined}>
        {adView.iconUrl !== undefined && (
          <NativeAsset assetType={NativeAssetType.ICON}>
            <View collapsable={false}>
              <SbAdIcon imageUrl={adView.iconUrl} />
            </View>
          </NativeAsset>
        )}
        <View style={styles.text}>
          <View style={styles.kicker}>
            <SbBadge label={AD_ATTRIBUTION_LABEL} tone="neutral" />
            {adView.advertiser !== undefined && (
              <NativeAsset assetType={NativeAssetType.ADVERTISER}>
                <View collapsable={false} style={styles.advertiser}>
                  <SbText variant="kicker" color={colors.tertiaryLabel} numberOfLines={sbMaximumLines.singleLine}>
                    {adView.advertiser}
                  </SbText>
                </View>
              </NativeAsset>
            )}
          </View>
          <NativeAsset assetType={NativeAssetType.HEADLINE}>
            <View collapsable={false}>
              <SbText variant="streamTitle" color={colors.label} numberOfLines={sbMaximumLines.compactTitle}>
                {adView.headline}
              </SbText>
            </View>
          </NativeAsset>
          {adView.body !== undefined && (
            <NativeAsset assetType={NativeAssetType.BODY}>
              <View collapsable={false}>
                <SbText variant="caption" color={colors.secondaryLabel} numberOfLines={sbMaximumLines.singleLine}>
                  {adView.body}
                </SbText>
              </View>
            </NativeAsset>
          )}
          {adView.callToAction !== undefined && (
            <NativeAsset assetType={NativeAssetType.CALL_TO_ACTION}>
              <View collapsable={false} style={styles.callToAction}>
                <SbText variant="button" color={colors.label}>
                  {adView.callToAction}
                </SbText>
              </View>
            </NativeAsset>
          )}
        </View>
      </View>
    </NativeAdView>
  );
}

/** 확인 빌드: 광고 칸이 높이를 갖고 그려짐 */
function onAdSmokeLaidOut(event: LayoutChangeEvent) {
  const { width, height } = event.nativeEvent.layout;
  if (height > 0) logAdSmoke(AD_SMOKE_LOG_MARKERS.nativeAdShown, `size ${Math.round(width)}x${Math.round(height)}`);
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    row: { paddingHorizontal: sbSpacing.pageHorizontal },
    content: {
      flexDirection: 'row',
      alignItems: 'flex-start',
      gap: sbSpacing.compact,
      minHeight: sbSize.minimumTouchTarget + sbSpacing.small,
      paddingVertical: sbSpacing.compact,
      borderBottomWidth: StyleSheet.hairlineWidth,
      borderBottomColor: colors.separator,
    },
    text: { flex: 1, gap: sbSpacing.extraSmall },
    // 오른쪽 위 AdChoices 자리를 비움 (광고주 글자가 그 밑으로 들어가지 않게)
    kicker: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small, paddingRight: sbSize.adChoicesInset },
    advertiser: { flexShrink: 1 },
    callToAction: { alignSelf: 'flex-start', paddingTop: sbSpacing.extraSmall },
  });
