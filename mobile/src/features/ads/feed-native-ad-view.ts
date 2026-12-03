/** 네이티브 광고 자산 중 칸에 그리는 값 (SDK NativeAd 의 필요한 칸만) */
export interface FeedNativeAdAssets {
  headline: string;
  body: string;
  callToAction: string;
  advertiser: string | null;
  icon: { url: string } | null;
}

/** 광고 칸 표시 내용: 정책 필수(광고 표시·제목·행동 버튼·아이콘 있으면) + 있으면 광고주·설명. 대표 이미지·영상은 그리지 않음 */
export interface FeedNativeAdView {
  headline: string;
  iconUrl: string | undefined;
  advertiser: string | undefined;
  body: string | undefined;
  callToAction: string | undefined;
}

/** 광고 자산 > 칸 표시 내용 (빈 글자는 줄을 그리지 않음) */
export function toFeedNativeAdView(assets: FeedNativeAdAssets): FeedNativeAdView {
  return {
    headline: assets.headline,
    iconUrl: assets.icon === null || assets.icon.url === '' ? undefined : assets.icon.url,
    advertiser: toVisibleText(assets.advertiser),
    body: toVisibleText(assets.body),
    callToAction: toVisibleText(assets.callToAction),
  };
}

function toVisibleText(text: string | null): string | undefined {
  return text === null || text.trim() === '' ? undefined : text;
}
