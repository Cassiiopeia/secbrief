-- CISA KEV 저장 글: 제품명에 제조사가 이미 들어간 경우 "Acronis Acronis Backup" 처럼 두 번 붙은 값 정리 (#326)
-- 수집 코드는 t22 수정으로 더는 중복을 만들지 않음 > 이미 저장된 글만 같은 모양으로 맞춤
-- 수집 코드 결과와 저장값을 맞춰 다음 수집 때 가짜 변경 알림이 생기지 않게 함
-- 대상: is_kev 글만, 앞쪽 같은 단어 반복만 (NVD CPE 값·버전 값은 건드리지 않음)

-- 원문 제목 (형식: "CVE-YYYY-NNNN: 제조사 제조사 제품 ...")
UPDATE article
SET title = regexp_replace(title, '^(CVE-[0-9]+-[0-9]+: )([A-Za-z0-9._-]+) \2 ', '\1\2 ')
WHERE is_kev
  AND title ~ '^CVE-[0-9]+-[0-9]+: ([A-Za-z0-9._-]+) \1 ';

-- 번역 제목 (형식: "제조사 제조사 제품 ...")
UPDATE article
SET translated_title = regexp_replace(translated_title, '^([A-Za-z0-9._-]+) \1 ', '\1 ')
WHERE is_kev
  AND translated_title ~ '^([A-Za-z0-9._-]+) \1 ';

-- 출처 사실 "제조사·제품" 값
UPDATE article
SET source_facts = regexp_replace(source_facts,
        '("제조사·제품","value":")([A-Za-z0-9._-]+) \2 ', '\1\2 ')
WHERE is_kev
  AND source_facts ~ '"제조사·제품","value":"([A-Za-z0-9._-]+) \1 ';
