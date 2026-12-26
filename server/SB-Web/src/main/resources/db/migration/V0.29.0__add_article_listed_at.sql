-- 게시일보다 늦게 출처 목록에 뜬 시각 (GHSA 검토일): 알림 신선도 판정용, 기존 행은 null(게시일 기준)
alter table article add column listed_at timestamptz;
