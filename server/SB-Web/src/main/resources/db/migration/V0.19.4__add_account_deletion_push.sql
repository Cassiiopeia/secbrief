-- 장기 미사용 계정 정리 예정 푸시를 이 기기에 보낸 시각 (#299)
-- 계정 마지막 접속보다 이르면 지난 안내: 계정을 다시 쓰면 따로 지우지 않아도 초기화 (배포 전환 중 이전 서버가 접속을 갱신해도 같음)
alter table push_device add column account_deletion_pushed_at timestamptz;
