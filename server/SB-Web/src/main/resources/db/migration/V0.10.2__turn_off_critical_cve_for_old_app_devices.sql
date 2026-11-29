-- 이전 앱(0.10 미만) 기기의 그 밖의 고위험(CRITICAL_CVE) 1회 끔 (#124)
-- 대상: 세 종류(KISA_URGENT, KEV, CRITICAL_CVE)를 모두 켜고 관심 기술이 없는 기기 (이전 앱이 앱을 켤 때마다 이전 기본값을 다시 보냄)
-- 서버 등록 규칙(PushDeviceService.isOldAppDefaultCategoryRequest)과 같은 조건, 관심 기술이 있는 기기(새 앱)는 그대로
delete from push_device_alert_category c
 where c.alert_category = 'CRITICAL_CVE'
   and (select count(*) from push_device_alert_category o
         where o.push_device_id = c.push_device_id
           and o.alert_category in ('KISA_URGENT', 'KEV', 'CRITICAL_CVE')) = 3
   and not exists (select 1 from push_device_interest i where i.push_device_id = c.push_device_id);
