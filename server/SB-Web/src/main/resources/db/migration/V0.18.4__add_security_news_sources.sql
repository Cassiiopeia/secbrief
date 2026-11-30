-- 보안 전문 매체 뉴스 출처 14곳 (#192): 국내 1곳 + 해외 13곳, 운영 NAS 에서 피드 200·날짜 확인 (2026-11-30)
-- 기사 본문은 저장하지 않음: 제목·링크·직접 쓴 AI 요약만, 피드 요약문은 요약 입력으로만 (요약 뒤 지움)
-- 일반 매체(The Register·Ars Technica·WIRED)는 보안 섹션 피드, 수집 주기: 하루 1건 안팎인 곳 60분, 그 외 30분
-- 뺀 곳: SC Media (피드 403 봇 차단, feedburner 주소는 HTML), BankInfoSecurity (피드 항목에 날짜 없음)
insert into source (code, display_name, kind, region, feed_format, feed_url, interval_minutes, is_enabled) values
    ('BOANNEWS', '보안뉴스', 'NEWS', 'DOMESTIC', 'RSS',
     'https://cdn.boannews.com/rss/gn_rss_allArticle.xml', 30, true),
    ('SECURITY_WEEK', 'SecurityWeek', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.securityweek.com/feed/', 30, true),
    ('DARK_READING', 'Dark Reading', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.darkreading.com/rss.xml', 30, true),
    ('THE_RECORD', 'The Record', 'NEWS', 'OVERSEAS', 'RSS',
     'https://therecord.media/feed', 30, true),
    ('HELP_NET_SECURITY', 'Help Net Security', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.helpnetsecurity.com/feed/', 30, true),
    ('KREBS_ON_SECURITY', 'Krebs on Security', 'NEWS', 'OVERSEAS', 'RSS',
     'https://krebsonsecurity.com/feed/', 60, true),
    ('CYBERSCOOP', 'CyberScoop', 'NEWS', 'OVERSEAS', 'RSS',
     'https://cyberscoop.com/feed/', 30, true),
    ('SANS_ISC', 'SANS ISC', 'NEWS', 'OVERSEAS', 'RSS',
     'https://isc.sans.edu/rssfeed.xml', 60, true),
    ('THE_REGISTER_SECURITY', 'The Register 보안', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.theregister.com/security/headlines.atom', 30, true),
    ('ARS_TECHNICA_SECURITY', 'Ars Technica 보안', 'NEWS', 'OVERSEAS', 'RSS',
     'https://arstechnica.com/security/feed/', 60, true),
    ('WIRED_SECURITY', 'WIRED 보안', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.wired.com/feed/category/security/latest/rss', 60, true),
    ('CSO_ONLINE', 'CSO Online', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.csoonline.com/feed/', 30, true),
    ('INFOSECURITY_MAGAZINE', 'Infosecurity Magazine', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.infosecurity-magazine.com/rss/news/', 30, true),
    ('SCHNEIER_ON_SECURITY', 'Schneier on Security', 'NEWS', 'OVERSEAS', 'RSS',
     'https://www.schneier.com/feed/', 60, true);
