-- 관심 있어요 (#240): 누른 기사로 저장, 사안(article_story_member)은 조회 때 찾음 (묶음이 합쳐지거나 나뉘어도 그대로)
create table account_followed_article (
    account_id       bigint      not null references account (id) on delete cascade,
    article_id       bigint      not null references article (id) on delete cascade,
    followed_at      timestamptz not null,
    last_checked_at  timestamptz not null,   -- 이 시각 뒤 사안에 들어온 기사 = 새 소식
    last_alerted_at  timestamptz,            -- 마지막 후속 알림: 사안당 하루(서울) 1번, 이 시각 뒤 새 기사만 다시 알림
    primary key (account_id, article_id)
);
create index ix_account_followed_article_article on account_followed_article (article_id);

-- 관심 사안 후속 알림 (기본 켬)
alter table account add column is_followed_story_alert_enabled boolean not null default true;

-- 알림 종류 이름이 길어짐 (FOLLOWED_STORY_UPDATE)
alter table notification alter column kind type varchar(32);
alter table push_device_held_push alter column notification_kind type varchar(32);
