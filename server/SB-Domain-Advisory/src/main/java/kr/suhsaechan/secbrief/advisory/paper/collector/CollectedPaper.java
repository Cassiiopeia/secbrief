package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.time.Instant;
import java.util.List;

/**
 * 출처에서 받은 논문 1건 (정규화 전 원본 값): 식별자, 서지 정보, 공식 출판처 링크, 초록, 초록 보관 여부
 * 초록은 요약 입력으로만 쓰고 API 로 내보내지 않음 (#193)
 *
 * @param externalId           출처 안 식별자 (arXiv 2611.35031, ePrint 2026/3090, DOI, 학회 페이지는 제목 정규화 값)
 * @param doi                  DOI (없으면 null, "10." 으로 시작하는 값만)
 * @param title                원문 제목
 * @param authorNames          저자 이름 순서대로 (소속 제외)
 * @param venueName            학회·학술지 이름 (arXiv 는 "arXiv 프리프린트")
 * @param publishedAt          게시일 (모르면 null: 저장 때 수집 시각으로 대체)
 * @param landingUrl           공식 출판처 링크 (http·https, 필수)
 * @param contentLicenseUrl    원문 라이선스 주소 (없으면 null)
 * @param abstractText         초록 평문 (없으면 null, 태그 제거·공백 정리 끝난 값)
 * @param isAbstractRetained   요약 뒤에도 초록을 서버에 보관하는지 (메타데이터 CC0 출처만 true: arXiv, ePrint)
 * @param isPreprint           프리프린트인지 (출판본 링크 병합 기준: arXiv, ePrint)
 * @param subjectHints         출처가 준 분야 표시 (arXiv 분류 cs.CR, ePrint 주제 등, AI 분야 선택 참고용)
 */
public record CollectedPaper(
        String externalId,
        String doi,
        String title,
        List<String> authorNames,
        String venueName,
        Instant publishedAt,
        String landingUrl,
        String contentLicenseUrl,
        String abstractText,
        boolean isAbstractRetained,
        boolean isPreprint,
        List<String> subjectHints
) {

    public CollectedPaper {
        authorNames = authorNames == null ? List.of() : List.copyOf(authorNames);
        subjectHints = subjectHints == null ? List.of() : List.copyOf(subjectHints);
    }

    /** 초록만 바꾼 사본 (null 이면 초록 없음: 제목·링크만) */
    public CollectedPaper withAbstractText(String replacedAbstractText) {
        return new CollectedPaper(externalId, doi, title, authorNames, venueName, publishedAt, landingUrl,
                contentLicenseUrl, replacedAbstractText, isAbstractRetained, isPreprint, subjectHints);
    }
}
