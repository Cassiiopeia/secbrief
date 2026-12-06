-- CVE 대응 기록 (#243): 계정당 CVE 1개에 상태 1개, 메모 없음 (회사 내부 정보가 들어가지 않게)
create table account_cve_response (
    account_id  bigint       not null references account (id) on delete cascade,
    cve_id      varchar(16)  not null,   -- article_cve.cve_id 와 같은 모양 (대문자, 번호 4~7자리)
    status      varchar(16)  not null check (status in ('CHECKED', 'ACTIONED', 'NOT_APPLICABLE')),
    created_at  timestamptz  not null,
    updated_at  timestamptz  not null,
    primary key (account_id, cve_id)
);
-- 프로필 목록: 계정별 최근 바꾼 순
create index ix_account_cve_response_updated on account_cve_response (account_id, updated_at desc);
