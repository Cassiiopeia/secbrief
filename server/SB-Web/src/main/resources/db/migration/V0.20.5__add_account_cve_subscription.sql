-- 구독한 CVE 변경 알림 (#327): 계정 삭제 때 함께 삭제
create table account_cve_subscription (
    account_id               bigint      not null references account (id) on delete cascade,
    cve_id                   varchar(16) not null,   -- CVE-YYYY-NNNN 대문자
    subscribed_at            timestamptz not null,
    last_alerted_change_id   bigint      not null,   -- 이 변경 번호(article_change.id) 뒤 변경만 알림 (구독 때는 그 시점 최대 번호)
    primary key (account_id, cve_id)
);
create index ix_account_cve_subscription_cve on account_cve_subscription (cve_id);
