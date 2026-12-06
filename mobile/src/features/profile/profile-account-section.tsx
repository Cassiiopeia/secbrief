import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import type { SignedInAccount } from '@/data/models/account';
import { SbProviderAvatar, SbSegmentedControl, SbTallyTile, SbText, sbSpacing, useSbTheme } from '@/design';

import { toAccountTitle } from '../account/account-texts';
import { useAccountSummary } from '../account/use-account-summary';
import { CVE_RESPONSE_TEXTS } from '../cve-response/cve-response-texts';
import { useSavedArticleEntries } from '../saved-articles/use-saved-articles';
import { ProfileCveResponseList } from './profile-cve-response-list';
import { ProfileFollowedList } from './profile-followed-list';
import { ProfileLikedList } from './profile-liked-list';
import { ProfileSavedList } from './profile-saved-list';
import { PROFILE_TEXTS } from './profile-texts';
import { toJoinedLabel } from './profile-view';

type ProfileSegment = 'saved' | 'liked' | 'followed' | 'cveResponse';

const SEGMENT_OPTIONS: { value: ProfileSegment; label: string }[] = [
  { value: 'saved', label: PROFILE_TEXTS.savedLabel },
  { value: 'liked', label: PROFILE_TEXTS.likedLabel },
  { value: 'followed', label: PROFILE_TEXTS.followedLabel },
  { value: 'cveResponse', label: CVE_RESPONSE_TEXTS.segmentLabel },
];
// 공급자 > 로고 모양
const AVATAR_PROVIDERS = { KAKAO: 'kakao', APPLE: 'apple', GOOGLE: 'google' } as const;

/** 로그인 상태 프로필: 계정 머리 > 숫자 3칸 > 세그먼트(4개, 대응 기록은 숫자 칸 없이 세그먼트만) > 고른 목록 (같은 화면) */
export function ProfileAccountSection({ account }: { account: SignedInAccount }) {
  const [segment, setSegment] = useState<ProfileSegment>('saved');
  const accountSummary = useAccountSummary().data;
  const counts = accountSummary?.counts;
  const { savedArticles, isLoaded } = useSavedArticleEntries();
  const followedWithNews = counts?.followedWithNews ?? 0;
  const tallies = [
    { value: 'saved' as const, title: PROFILE_TEXTS.savedLabel, count: isLoaded ? savedArticles.length : undefined, badgeLabel: undefined },
    { value: 'liked' as const, title: PROFILE_TEXTS.likedLabel, count: counts?.liked, badgeLabel: undefined },
    {
      value: 'followed' as const,
      title: PROFILE_TEXTS.followedLabel,
      count: counts?.followed,
      badgeLabel: followedWithNews > 0 ? PROFILE_TEXTS.toNewsBadgeLabel(followedWithNews) : undefined,
    },
  ];

  return (
    <>
      <AccountHead account={account} profileImageUrl={accountSummary?.profileImageUrl} />
      <View style={styles.tallies}>
        {tallies.map((tally) => {
          const valueLabel = tally.count === undefined ? PROFILE_TEXTS.unknownCountLabel : String(tally.count);
          return (
            <SbTallyTile
              key={tally.value}
              valueLabel={valueLabel}
              title={tally.title}
              badgeLabel={tally.badgeLabel}
              accessibilityLabel={[tally.title, valueLabel, tally.badgeLabel].filter((part) => part !== undefined).join(', ')}
              onPress={() => setSegment(tally.value)}
            />
          );
        })}
      </View>
      <SbSegmentedControl options={SEGMENT_OPTIONS} selectedValue={segment} onSelected={setSegment} />
      {segment === 'saved' && <ProfileSavedList />}
      {segment === 'liked' && <ProfileLikedList />}
      {segment === 'followed' && <ProfileFollowedList />}
      {segment === 'cveResponse' && <ProfileCveResponseList />}
    </>
  );
}

/** 계정 머리: 프로필 사진(없으면 공급자 로고) 원 + 계정 이름 + 함께한 시기 (이름·이메일은 보이지 않음) */
function AccountHead({ account, profileImageUrl }: { account: SignedInAccount; profileImageUrl?: string }) {
  const { colors } = useSbTheme();
  const joinedLabel = toJoinedLabel(account.createdAt);
  return (
    <View style={styles.head} accessible>
      <SbProviderAvatar provider={AVATAR_PROVIDERS[account.provider]} imageUrl={profileImageUrl} />
      <View style={styles.headText}>
        <SbText variant="headline" color={colors.label}>
          {toAccountTitle(account.provider)}
        </SbText>
        {joinedLabel !== undefined && (
          <SbText variant="caption" color={colors.secondaryLabel}>
            {joinedLabel}
          </SbText>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  head: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.medium, paddingHorizontal: sbSpacing.pageHorizontal, paddingBottom: sbSpacing.medium },
  headText: { flex: 1, gap: sbSpacing.hairline },
  tallies: { flexDirection: 'row', gap: sbSpacing.tileGap, paddingHorizontal: sbSpacing.tileHorizontal, paddingBottom: sbSpacing.compact },
});
