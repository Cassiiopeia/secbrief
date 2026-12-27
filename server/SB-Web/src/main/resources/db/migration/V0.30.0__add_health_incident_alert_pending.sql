-- 아직 알림 묶음에 담기지 않은 감지 표시: 날짜 범위 대신 이 표시로 고름. 기존 행은 false (옛 기록을 다시 보내지 않음)
alter table health_incident add column is_alert_pending boolean not null default false;

-- 배포 시점에 보류 중인 것만 이어받음: 알린 적 없고, 진행 중이거나 하루 안에 감지된 것
update health_incident
   set is_alert_pending = true
 where last_notified_at is null
   and (resolved_at is null or first_seen_at > now() - interval '1 day');
