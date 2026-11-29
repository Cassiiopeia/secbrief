-- 관리자 화면 보강 (#129): 요약 실패 사유 · 알림 누름 수
-- 이전 버전 서버는 두 열을 읽지 않음 (배포 전환 중 같이 떠 있어도 영향 없음, 기본값으로 행 추가 가능)

-- 마지막 요약 실패 사유 (영어 고정 문구, 예: no source text, refused, truncated, 검증 탈락 사유 > repair: ...)
-- 성공하거나 새 입력으로 다시 대기하면 비움, 이 열 이전에 실패한 행은 null
alter table article add column summary_failure_reason varchar(200);

-- 앱이 이 알림을 눌러 연 횟수 (기기·사용자 구분 없이 더하기만)
alter table notification add column open_count bigint not null default 0;
