-- 관련 기사·대응 모아보기 조회 인덱스 (#136): 행마다 정규식으로 전체를 훑던 "같은 CVE" 를 표 조회로, 키워드·회사 이름 비교에 인덱스

-- 기사 <-> CVE ID: cve_id 열 + 제목에 적힌 CVE ID 전부 (대문자, 번호 4~7자리만: 조회하는 쪽 RelatedArticlePolicy.findCveIds 와 같은 범위)
-- 같은 CVE 판정 "내 CVE ID 가 상대 cve_id·제목에 있고 뒤에 숫자가 이어지지 않음" <-> "상대에서 뽑은 CVE ID(숫자 끝까지) = 내 CVE ID"
create table article_cve (
    article_id  bigint      not null references article (id) on delete cascade,
    cve_id      varchar(16) not null,
    primary key (article_id, cve_id)
);
create index idx_article_cve_cve_id on article_cve (cve_id, article_id);

-- 기사 1건 > article_cve 다시 채움 (수집·병합·관리자 수정 등 모든 저장 경로 공통, 서버 코드와 무관)
create function refresh_article_cve() returns trigger
    language plpgsql as $$
begin
    delete from article_cve where article_id = new.id;
    insert into article_cve (article_id, cve_id)
    select distinct new.id, found.cve_id
      from (select matched[1] as cve_id
              from regexp_matches(upper(coalesce(new.cve_id, '') || ' ' || coalesce(new.title, '')),
                                  '(CVE-[0-9]{4}-[0-9]+)', 'g') as matched) found
     where found.cve_id ~ '^CVE-[0-9]{4}-[0-9]{4,7}$';
    return null;
end;
$$;

-- 새 행은 항상, 고친 행은 cve_id·제목이 바뀔 때만 (JPA 는 모든 열을 다시 써서 열 지정만으로는 매번 돎)
create trigger trg_article_cve_after_insert
    after insert on article
    for each row execute function refresh_article_cve();
create trigger trg_article_cve_after_update
    after update of cve_id, title on article
    for each row
    when (old.cve_id is distinct from new.cve_id or old.title is distinct from new.title)
    execute function refresh_article_cve();

-- 기존 행 채우기 (트리거와 같은 규칙)
insert into article_cve (article_id, cve_id)
select distinct a.id, found.cve_id
  from article a
 cross join lateral (select matched[1] as cve_id
                       from regexp_matches(upper(coalesce(a.cve_id, '') || ' ' || coalesce(a.title, '')),
                                           '(CVE-[0-9]{4}-[0-9]+)', 'g') as matched) found
 where found.cve_id ~ '^CVE-[0-9]{4}-[0-9]{4,7}$';

-- 겹치는 키워드 찾기·키워드별 기사 수 (관련 기사, 저장된 표기 그대로 비교)
create index idx_article_keyword_keyword on article_keyword (keyword, article_id);

-- 같은 회사·제품 이름 (관련 기사, 소문자 비교) + 기간
create index idx_article_lower_subject_name_published_at on article (lower(subject_name), published_at desc);
