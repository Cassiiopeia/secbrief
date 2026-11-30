/**
 * 소식 주제 (앱 값: 서버 주제 code 의 lowerCamel, 예: REMOTE_ACCESS > remoteAccess). 목록·이름은 서버 카탈로그 TOPIC (#144)
 * 늘어날 수 있는 값이라 고정 목록을 두지 않음. 코드가 뜻을 거는 주제 2개만 상수
 */
export type BriefingTopic = string;

/** 맞는 주제가 없을 때 기본값 (모아 보기·배지에서 뺌) */
export const GENERAL_TOPIC: BriefingTopic = 'general';
/** 행사 소식 (소식 탭 행사 카테고리) */
export const EVENT_TOPIC: BriefingTopic = 'event';

/** 소식 종류: news 뉴스, advisory 보안 공지, vulnerability 취약점(KEV·NVD·GHSA) */
export type ArticleKind = 'news' | 'advisory' | 'vulnerability';

/** 지역: domestic 국내, overseas 해외 */
export type ArticleRegion = 'domestic' | 'overseas';

/**
 * 중요도 3단 (AI 가 제목으로 판단, 서버 ArticleImportance 와 같은 값)
 * headline 큰 소식(널리 쓰는 제품의 악용 중 취약점·대규모 사고·국가 경보), notable 주목할 소식, routine 그 밖(판단 전 포함)
 */
export type ArticleImportance = 'headline' | 'notable' | 'routine';

/** 소식 한 건 (서버 ArticleResponse 와 같은 필드 이름) */
export interface BriefingItem {
  id: string;
  kind: ArticleKind;
  region: ArticleRegion;
  topic: BriefingTopic;
  importance: ArticleImportance;
  /** 제목에 나온 회사·제품 이름 (예: VMware). AI 가 뽑음, 없으면 없음 */
  subjectName?: string;
  /** 출처 코드 (예: KISA_REPORT, CISA_KEV). 이 필드가 생기기 전 서버는 안 줌 */
  sourceCode?: string;
  /** AI 가 제목에서 뽑은 키워드 (0~5개, # 없이). 이 필드가 생기기 전 서버는 빈 배열 */
  keywords: string[];
  /** 원문 제목 */
  title: string;
  /** AI 한국어 제목 (해외 항목이고 검증 통과한 경우만) */
  translatedTitle?: string;
  /** AI 가 쓴 한 줄 결론 (약 60자). 브리핑이 아직 없거나 이 필드가 생기기 전 서버면 없음 */
  oneLine?: string;
  originalUrl: string;
  /** 대표 이미지 서버 경로 (예: /api/v1/articles/123/image). 이미지가 없으면 없음 */
  imagePath?: string;
  publisherName: string;
  publishedAt: Date;
  /** 출처가 게시일을 안 줘서 수집 시각으로 대신함 */
  isPublishedAtEstimated: boolean;
  cveId?: string;
  cvssScore?: number;
  /** 점수 버전 (예: 3.1, 4.0) */
  cvssVersion?: string;
  /** CISA KEV 등재 */
  isKev: boolean;
  isUrgent: boolean;
  /** 분류 태그 (#93, 카탈로그 code). 분류 전·이전 서버면 없음 */
  fieldCode?: string;
  ecosystemCode?: string;
  /** GitHub 권고 패키지 이름 (원문 표기) */
  packageName?: string;
  productCode?: string;
  /** 주요 (KEV·널리 쓰는 제품·CVSS 9.0 이상이면서 AI 일반 아님·AI 헤드라인). 이전 서버면 false */
  isNotable: boolean;
  /** 화면에 보일 원문 변경을 서버가 마지막으로 반영한 시각 (#153, 목록 업데이트 배지). 없거나 이전 서버면 없음 */
  sourceChangedAt?: Date;
  /** 원문에서 철회됨 (#153, NVD Rejected). 없으면 철회 아님 */
  isWithdrawn?: boolean;
  /** 같은 사건 묶음 (#163). 묶음 없음·이전 서버면 없음 */
  story?: ArticleStorySummary;
}

/** 같은 사건 묶음 요약: 묶음 번호 + 묶음 기사 수 (이 기사 포함, 2 이상) */
export interface ArticleStorySummary {
  id: string;
  articleCount: number;
}

/** 목록 필터 (값이 없으면 전체) */
export interface ArticleFilter {
  kind?: ArticleKind;
  region?: ArticleRegion;
  topic?: BriefingTopic;
  /** 이 중요도 이상만 (notable 이면 notable + headline) */
  minimumImportance?: Exclude<ArticleImportance, 'routine'>;
  /** 출처 1곳만 */
  sourceCode?: string;
  /** 이 키워드가 붙은 소식만 (# 없이) */
  keyword?: string;
  /** 출처 여러 곳 중 하나 (#93) */
  sourceCodes?: string[];
  /** 분류 태그 1개씩 (#93, 카탈로그 code) */
  fieldCode?: string;
  ecosystemCode?: string;
  /** true 주요만, false 주요 아닌 것만 */
  isNotable?: boolean;
  /** 내 기술: 셋 중 하나라도 맞는 소식 (비면 조건 없음) */
  interestCodes?: { productCodes: string[]; fieldCodes: string[]; ecosystemCodes: string[] };
  /** 이 시각 이후 수집분 (오늘) */
  collectedSince?: Date;
  /** true 면 긴급 소식만 (경보단계 화면의 이번 주 긴급 건수에서 들어옴) */
  isUrgent?: boolean;
  /** true 면 CISA KEV 등재(악용 중) 소식만 (#128 모아 보기 빠른 거르기) */
  isKev?: boolean;
}
