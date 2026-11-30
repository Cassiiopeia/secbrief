/**
 * 원문 변경·EPSS 응답 읽기 (#153): 모르는 종류·깨진 날짜는 버림, 이전 서버(필드 없음)는 빈 목록·없음 (예시 값, 실제 기사 아님)
 */
import { toArticleDetail } from '@/data/mappers/article-detail-mapper';
import { toArticleEpss, toArticleSourceChanges } from '@/data/mappers/article-source-change-mapper';

const articleResponse = {
  id: 7,
  kind: 'VULNERABILITY',
  region: 'OVERSEAS',
  topic: 'VULNERABILITY',
  title: 'CVE-2026-1111: Example VPN remote code execution',
  translatedTitle: null,
  originalUrl: 'https://nvd.nist.gov/vuln/detail/CVE-2026-1111',
  publisherName: 'NVD',
  publishedAt: '2026-11-24T00:00:00Z',
  isPublishedAtEstimated: false,
  cveId: 'CVE-2026-1111',
  cvssScore: 8.7,
  cvssVersion: '3.1',
  isKev: false,
  isUrgent: true,
};

describe('원문 변경 읽기', () => {
  test('알맞은 항목만 읽고 빈 값은 없음으로', () => {
    expect(
      toArticleSourceChanges([
        { kind: 'CVSS_SCORE', label: 'CVSS 점수', previousValue: '9.3', currentValue: '8.7', detectedAt: '2026-11-29T03:00:00Z' },
        { kind: 'DESCRIPTION', label: '원문 설명', previousValue: null, currentValue: '', detectedAt: '2026-11-29T03:00:00Z' },
        { kind: 'UNKNOWN_KIND', label: '모름', detectedAt: '2026-11-29T03:00:00Z' },
        { kind: 'SEVERITY', label: '심각도', detectedAt: 'not-a-date' },
        'not-an-object',
      ]),
    ).toEqual([
      { kind: 'CVSS_SCORE', label: 'CVSS 점수', previousValue: '9.3', currentValue: '8.7', detectedAt: new Date('2026-11-29T03:00:00Z') },
      { kind: 'DESCRIPTION', label: '원문 설명', previousValue: undefined, currentValue: undefined, detectedAt: new Date('2026-11-29T03:00:00Z') },
    ]);
    expect(toArticleSourceChanges(undefined)).toEqual([]);
  });

  test('EPSS 는 0~1 숫자·날짜만 있는 기준일·출처 링크가 모두 있을 때만', () => {
    const epss = { score: 0.02861, percentile: 0.87498, scoredOn: '2026-11-28', sourceUrl: 'https://www.first.org/epss/' };
    expect(toArticleEpss(epss)).toEqual(epss);
    expect(toArticleEpss({ ...epss, score: 1.5 })).toBeUndefined();
    expect(toArticleEpss({ ...epss, scoredOn: '2026-11-28T00:00:00Z' })).toBeUndefined();
    expect(toArticleEpss(null)).toBeUndefined();
  });

  test('상세: 이 필드가 없는 이전 서버는 변경 없음·다시 쓰는 중 아님·EPSS 없음, 기사 응답의 변경 시각·철회를 읽음', () => {
    const previousServerDetail = toArticleDetail({ article: articleResponse });
    expect(previousServerDetail.sourceChanges).toEqual([]);
    expect(previousServerDetail.isBriefRefreshPending).toBe(false);
    expect(previousServerDetail.epss).toBeUndefined();
    expect(previousServerDetail.article.sourceChangedAt).toBeUndefined();
    expect(previousServerDetail.article.isWithdrawn).toBe(false);

    const detail = toArticleDetail({
      article: { ...articleResponse, sourceChangedAt: '2026-11-29T03:00:00Z', isWithdrawn: true },
      isBriefRefreshPending: true,
    });
    expect(detail.article.sourceChangedAt).toEqual(new Date('2026-11-29T03:00:00Z'));
    expect(detail.article.isWithdrawn).toBe(true);
    expect(detail.isBriefRefreshPending).toBe(true);
  });
});
