-- 변경 추적 실행 기록의 이어 읽기 위치 (#286): 실패·중단한 기간 읽기를 다음 실행이 그 페이지부터
alter table source_change_check add column resume_window_start timestamptz;
alter table source_change_check add column resume_start_index integer;
