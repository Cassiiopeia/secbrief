-- 보류·재발송 대기의 발송 실패 횟수
alter table push_device_held_push add column failed_count integer not null default 0;
