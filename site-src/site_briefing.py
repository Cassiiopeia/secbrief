# -*- coding: utf-8 -*-
"""이번 주 보안 브리핑: 회차 페이지(briefing/{발행일}/) + 모음 페이지(briefing/)
데이터: site-src/data/briefing/*.json (fetch_site_data.py). 제목·출처·날짜·원문 링크·앱이 쓴 한 줄 요약만 (본문 없음)
"""

from html import escape

import site_content as content
import site_layout as layout
from site_parts import render_briefing_item, format_korean_date

# 주제 코드 > 이름 (카탈로그에 없을 때만 쓰는 예비값, 서버 카탈로그 TOPIC 과 같음)
FALLBACK_TOPIC_NAME_BY_CODE = {"VULNERABILITY": "취약점", "RANSOMWARE": "랜섬웨어", "PRIVACY": "개인정보", "REMOTE_ACCESS": "원격 접속",
                               "DATABASE": "데이터베이스", "SUPPLY_CHAIN": "공급망", "POLICY": "정책·규제", "EVENT": "행사", "GENERAL": "일반"}


def briefing_path(briefing):
    return f"briefing/{briefing['briefingDate']}/"


def briefing_period_text(briefing):
    return f"{format_korean_date(briefing['periodStart'])} ~ {format_korean_date(briefing['periodEnd'])}"


def render_trend_rows(briefing, topic_name_by_code):
    """주제별 이번 주 건수 막대 + 지난주 대비"""
    topics = briefing["weeklyTrend"]["topics"]
    if not topics:
        return ""
    largest_count = max(topic["weeklyCount"] for topic in topics) or 1
    rows = []
    for topic in topics:
        change = topic.get("changePercent")
        change_text = "새로 나옴" if change is None else (f"+{change}%" if change > 0 else f"{change}%")
        width_percent = max(4, round(topic["weeklyCount"] * 100 / largest_count))
        name = topic_name_by_code.get(topic["topic"], FALLBACK_TOPIC_NAME_BY_CODE.get(topic["topic"], topic["topic"]))
        rows.append(f'<li><span class="trend-name">{escape(name)}</span><span class="trend-bar"><i style="width:{width_percent}%"></i></span>'
                    f'<b>{topic["weeklyCount"]}건</b><small class="{"is-up" if (change or 0) > 0 else ""}">{change_text}</small></li>')
    return f'<ol class="trend-rows">{"".join(rows)}</ol>'


def render_keyword_chips(briefing):
    return "".join(f'<li><b>{keyword["rank"]}</b>{escape(keyword["keyword"])}<small>{keyword["articleCount"]}건</small></li>'
                   for keyword in briefing["trendingKeywords"])


def render_briefing_page(briefing, topic_name_by_code, shared_page):
    path = briefing_path(briefing)
    root = "../../"
    period = briefing_period_text(briefing)
    heading = f"이번 주 보안 브리핑 · {period}"
    crumbs = [("이번 주 보안 브리핑", "briefing/"), (period, path)]
    exploited = "".join(render_briefing_item(item) for item in briefing["exploited"])
    urgent = "".join(render_briefing_item(item) for item in briefing["urgent"])
    notable_news = "".join(render_briefing_item(item) for item in briefing["notableNews"])
    week_start = format_korean_date(briefing["weeklyTrend"]["weekStartDate"])
    body = f"""<section class="page-hero page-hero-compact"><div class="hero-art hero-art-soft" aria-hidden="true"></div>
  {layout.render_breadcrumb_nav(root, crumbs)}
  <div class="wrap"><p class="kicker">시큐브리프 주간 브리핑</p><h1>{escape(heading)}</h1>
    <p class="hero-lead">지난 7일 동안 CISA KEV에 새로 오른 취약점 {briefing['exploitedCount']}건, 긴급 취약점 {briefing['urgentCount']}건을 모았어요. 제목을 누르면 원문으로 가요.</p>
    <p class="data-note">{escape(briefing['generatedAt'][:10])} 기준 · 한 줄 요약은 시큐브리프 앱이 원문을 바탕으로 쓴 글이에요. 조치 전에는 원문을 확인해 주세요.</p></div></section>
<div class="wrap briefing-body">
  <section><h2>악용이 확인된 취약점 <small>CISA KEV</small></h2><div class="briefing-list">{exploited or '<p>이번 기간에 새로 오른 항목이 없어요.</p>'}</div></section>
  <section><h2>긴급 취약점 <small>CVSS 높은 순</small></h2><div class="briefing-list">{urgent or '<p>이번 기간에 긴급 항목이 없어요.</p>'}</div></section>
  <section><h2>주목할 보안 소식</h2><div class="briefing-list">{notable_news}</div></section>
  <section class="briefing-trend"><h2>주제별 흐름 <small>{escape(week_start)}부터 이번 주, 지난주 대비</small></h2>{render_trend_rows(briefing, topic_name_by_code)}
    <h2>많이 나온 낱말</h2><ol class="keyword-list">{render_keyword_chips(briefing)}</ol></section>
  <aside class="briefing-cta"><h2>매일 받아 보려면</h2><p>앱에서는 새 취약점과 긴급 소식을 알림으로 받고, 쓰는 기술만 골라 볼 수 있어요.</p>{layout.render_store_buttons("light")}</aside>
</div>"""
    article_json_ld = {"@context": "https://schema.org", "@type": "Article", "headline": heading, "inLanguage": "ko",
                       "datePublished": briefing["briefingDate"], "dateModified": briefing["generatedAt"],
                       "author": {"@type": "Organization", "name": content.SITE_NAME},
                       "publisher": {"@type": "Organization", "name": content.SITE_NAME},
                       "mainEntityOfPage": content.absolute_url(path),
                       "image": content.absolute_url("assets/og/briefing.png")}
    page = dict(shared_page, path=path, title=f"{heading} | 악용 중 취약점·긴급 CVE - 시큐브리프(SecBrief)",
                description=f"{period} 보안 브리핑: CISA KEV 새 등재 {briefing['exploitedCount']}건, 긴급 취약점, 주목할 보안 소식, 주제별 흐름을 원문 링크와 함께 정리했어요.",
                og_image="assets/og/briefing.png", body_class="page-detail page-briefing",
                json_ld=[layout.build_breadcrumb_json_ld(crumbs), article_json_ld])
    return path, layout.render_page(page, body)


def render_briefing_hub(briefings, shared_page):
    """모음: 최신 회차 하이라이트 3건 + 지난 회차 목록 (회차 본문은 회차 페이지에만 > 중복 문서 방지)"""
    path = "briefing/"
    root = "../"
    crumbs = [("이번 주 보안 브리핑", path)]
    latest = briefings[0]
    highlights = "".join(render_briefing_item(item) for item in latest["exploited"][:3])
    archive = "".join(f'<li><a href="{root}{briefing_path(briefing)}">{escape(briefing_period_text(briefing))}</a>'
                      f'<small>KEV {briefing["exploitedCount"]}건 · 긴급 {briefing["urgentCount"]}건</small></li>' for briefing in briefings)
    body = f"""<section class="page-hero page-hero-compact"><div class="hero-art hero-art-soft" aria-hidden="true"></div>
  {layout.render_breadcrumb_nav(root, crumbs)}
  <div class="wrap"><p class="kicker">매주 정리</p><h1>이번 주 보안 브리핑</h1>
    <p class="hero-lead">지난 7일 동안 악용이 확인된 취약점, 긴급 취약점, 주목할 보안 소식, 주제별 흐름을 원문 링크와 함께 정리해요.</p></div></section>
<div class="wrap briefing-body">
  <section><h2>최신 회차 · {escape(briefing_period_text(latest))}</h2><div class="briefing-list">{highlights}</div>
    <a class="button-outline" href="{root}{briefing_path(latest)}">최신 회차 전체 보기 →</a></section>
  <section><h2>지난 회차</h2><ol class="archive-list">{archive}</ol></section>
</div>"""
    page = dict(shared_page, path=path, title="이번 주 보안 브리핑 | 악용 중 취약점·긴급 CVE 주간 정리 - 시큐브리프(SecBrief)",
                description="시큐브리프(SecBrief) 주간 보안 브리핑: 매주 CISA KEV 새 등재 취약점, 긴급 CVE, 주목할 보안 소식, 주제별 흐름을 원문 링크와 함께 정리해요.",
                og_image="assets/og/briefing.png", body_class="page-detail page-briefing",
                json_ld=[layout.build_breadcrumb_json_ld(crumbs)])
    return path, layout.render_page(page, body)
