-- 마지막으로 심각 등급으로 알린 시각: 심각도가 오르내릴 때 바로 알림이 반복되지 않게 (기존 행은 null)
alter table health_incident add column critical_notified_at timestamptz;
