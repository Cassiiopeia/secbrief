-- CISA 원본이었던 행의 게시일만 등재일로 복원해요. NVD로 병합된 행은 CISA 재수집으로 채워요.
alter table article add column kev_added_date date;

update article
set kev_added_date = (published_at at time zone 'UTC')::date
from source
where article.source_id = source.id
  and source.code = 'CISA_KEV'
  and article.is_kev
  and not article.is_published_at_estimated;

create index idx_article_kev_added_date on article (kev_added_date) where is_kev;
