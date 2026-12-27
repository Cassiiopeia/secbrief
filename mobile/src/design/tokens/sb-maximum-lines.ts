/** 줄 수 제한 토큰 (넘치면 말줄임) */
export const sbMaximumLines = {
  /** 한 줄 글 (게시자·날짜, 원문 제목, 배지, 버튼, 칩) */
  singleLine: 1,
  /** 큰 글씨의 머리 줄·시각 줄 (끝에 붙은 시각이 잘리지 않게) */
  largeTextMetaLine: 2,
  /** 조밀한 행·타임라인·상태 띠 제목 */
  compactTitle: 2,
  /** 카드·행의 제목 아래 한 줄 결론 */
  articleSummary: 2,
  /** 카드·스트림 제목 */
  cardTitle: 3,
} as const;
