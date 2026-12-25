-- 기기 전용 알림 기록을 앱이 여는 번호 (15자리 난수, 공통 기록은 null)
alter table notification add column public_number bigint;

-- 기존 기기 전용 행 채우기: gen_random_uuid() 2개의 난수 16진수 60비트 (PostgreSQL 강한 난수)
update notification
   set public_number = 100000000000000
       + ('x' || substr(replace(gen_random_uuid()::text, '-', ''), 1, 12)
              || substr(replace(gen_random_uuid()::text, '-', ''), 1, 3))::bit(60)::bigint % 900000000000000
 where push_device_id is not null;

create unique index ux_notification_public_number on notification (public_number);
