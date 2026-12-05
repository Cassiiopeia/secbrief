-- 감지 기록의 운영자 알림 대상 여부: false 면 관리자 화면 표시만 (#293)
alter table health_incident add column is_operator_alert_target boolean not null default true;

-- 예측·통계 판정으로 이미 열린 기록은 알리지 않음
update health_incident set is_operator_alert_target = false
where monitor_code in ('SOURCE_STALLED', 'SOURCE_SURGE', 'SOURCE_FORMAT_CHANGED');
