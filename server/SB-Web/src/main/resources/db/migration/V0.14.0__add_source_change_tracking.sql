-- 원문 변경 추적 (#153): 기사 열 8개 + 변경 이력 + 추적 실행 기록
-- 기존 열의 enum 값은 늘리지 않음 (배포 전환 중 이전 서버가 읽지 못함), 새 열은 모두 null 허용

-- 기사: 원문 변경 반영 상태 3개, 요약 입력 해시·다시 요약 대기 2개, EPSS 3개
alter table article
    add column source_modified_at timestamptz,
    add column source_changed_at timestamptz,
    add column withdrawn_at timestamptz,
    add column summary_input_hash varchar(64),
    add column summary_refresh_requested_at timestamptz,
    add column epss_score numeric(6, 5),
    add column epss_percentile numeric(6, 5),
    add column epss_scored_on date;

comment on column article.source_modified_at is '반영한 원문의 마지막 수정 시각 (NVD lastModified)';
comment on column article.source_changed_at is '화면에 보일 원문 변경을 마지막으로 반영한 시각 (목록 업데이트 표시)';
comment on column article.withdrawn_at is '원문 철회 시각 (NVD Rejected): 목록·알림에서 뺌';
comment on column article.summary_input_hash is '요약 대상 입력 해시 (공백 정리 후 SHA-256 16진수)';
comment on column article.summary_refresh_requested_at is '원문 설명이 바뀌어 다시 요약 대기 (지금 브리핑 유지)';
comment on column article.epss_score is 'FIRST EPSS 점수 원문 값 (0~1)';
comment on column article.epss_percentile is 'FIRST EPSS 백분위 원문 값 (0~1)';
comment on column article.epss_scored_on is 'FIRST EPSS 기준일';

-- 다시 요약 대기열 (대기 표시가 있는 행만)
create index idx_article_summary_refresh_requested_at on article (summary_refresh_requested_at)
    where summary_refresh_requested_at is not null;
-- 관리자 철회 건수·목록 제외
create index idx_article_withdrawn_at on article (withdrawn_at) where withdrawn_at is not null;

-- 변경 이력: 기사 1건의 값 1개가 언제 어떻게 바뀌었나
create table article_change
(
    id                 bigserial primary key,
    article_id         bigint       not null references article (id) on delete cascade,
    -- ArticleChangeKind (CVSS_SCORE, CVSS_VERSION, CVSS_VECTOR, SEVERITY, WEAKNESS, AFFECTED_PRODUCT, DESCRIPTION, WITHDRAWN, BRIEF_REWRITTEN)
    change_kind        varchar(32)  not null,
    -- 원문 값 그대로 (없던 값이면 null, 설명 변경은 값 없이)
    previous_value     varchar(500),
    current_value      varchar(500),
    source_code        varchar(32)  not null,
    source_modified_at timestamptz,
    -- 사실 값이 없던 예전 기사의 첫 채우기 (화면·목록 표시에서 뺌)
    is_backfill        boolean      not null default false,
    detected_at        timestamptz  not null
);

create index idx_article_change_article_detected on article_change (article_id, detected_at desc);
create index idx_article_change_detected on article_change (detected_at desc);

-- 추적 실행 기록 (NVD 게시일 채우기·수정분, EPSS)
create table source_change_check
(
    id                      bigserial primary key,
    -- SourceChangeCheckKind (NVD_BACKFILL, NVD_MODIFIED, EPSS)
    check_kind              varchar(32) not null,
    -- CollectStatus (SUCCESS, FAILED), 진행 중이면 null
    status                  varchar(16),
    window_start            timestamptz,
    window_end              timestamptz,
    read_count              integer     not null default 0,
    changed_article_count   integer     not null default 0,
    created_article_count   integer     not null default 0,
    withdrawn_count         integer     not null default 0,
    refresh_requested_count integer     not null default 0,
    refresh_skipped_count   integer     not null default 0,
    error_code              varchar(64),
    started_at              timestamptz not null,
    finished_at             timestamptz
);

create index idx_source_change_check_kind_started on source_change_check (check_kind, started_at desc);
