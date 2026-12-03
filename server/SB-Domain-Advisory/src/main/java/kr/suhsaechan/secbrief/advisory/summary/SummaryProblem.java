package kr.suhsaechan.secbrief.advisory.summary;

/**
 * 검증에 걸린 곳 1개: 출력 필드 이름(oneLine, whatHappened, whyItMatters, affected.target, affected.detail, actions),
 * 사유(로그용 영어 고정 문구), 걸린 글 조각(없으면 null). 고쳐 쓰기 요청에 그대로 넘김
 * fragment: 입력에 없는 숫자 표기 목록, 입력과 똑같은 구간, 글 자체를 가리킨 말, 긴 문장은 "길이 characters, maximum 상한",
 * 그 밖에는 걸린 목록 항목의 글
 */
public record SummaryProblem(String fieldName, String reason, String fragment) {
}
