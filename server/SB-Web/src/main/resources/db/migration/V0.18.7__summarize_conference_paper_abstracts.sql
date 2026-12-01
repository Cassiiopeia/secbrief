-- 4대 학회·KCI 초록 요약 (#221): 사용자가 이용 조건을 확인 (2026-11-30) > 제목·링크만에서 초록 요약으로
-- 학회 초록은 요약 입력으로만 쓰고 요약 뒤 지움 (is_abstract_retained false, 해시만 남김)
update source set paper_abstract_use = 'SUMMARIZE'
where code in ('ACM_CCS', 'USENIX_SECURITY', 'IEEE_SP', 'NDSS', 'KCI_PAPERS');

-- 초록 다시 받기 마지막 시도 시각 (#221): 못 찾은 논문은 30일 뒤에 다시 (null 이면 아직 시도 안 함)
alter table paper add column abstract_fetch_attempted_at timestamptz;
