// React Query 캐시 키 (계정 서버 값, 첫 칸이 같아 로그아웃 때 한 번에 지움): 상태(프로필 숫자), 좋아요 목록, 관심 사안, CVE 대응 기록, 구독 CVE
export const ACCOUNT_QUERY_KEY_ROOT = ['account'] as const;
export const ACCOUNT_STATE_QUERY_KEY = [...ACCOUNT_QUERY_KEY_ROOT, 'state'] as const;
export const LIKED_ARTICLES_QUERY_KEY = [...ACCOUNT_QUERY_KEY_ROOT, 'liked-articles'] as const;
export const FOLLOWED_STORIES_QUERY_KEY = [...ACCOUNT_QUERY_KEY_ROOT, 'followed-stories'] as const;
export const CVE_RESPONSES_QUERY_KEY = [...ACCOUNT_QUERY_KEY_ROOT, 'cve-responses'] as const;
export const CVE_SUBSCRIPTIONS_QUERY_KEY = [...ACCOUNT_QUERY_KEY_ROOT, 'cve-subscriptions'] as const;
