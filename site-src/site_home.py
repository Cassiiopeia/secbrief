# -*- coding: utf-8 -*-
"""랜딩(/): 히어로 > 출처 흐름 > 사용 흐름(고정 폰) > 기능 > 사용자별 > 원칙 > 주간 브리핑 > 자주 묻는 질문 > 다운로드"""

from html import escape

import site_content as content
import site_layout as layout
from site_parts import render_phone, render_briefing_item, format_korean_date, render_faq_list

# 출처 흐름 줄에서 뺄 출처 (소식이 아닌 상태 값)
NON_ARTICLE_SOURCE_CODES = {"KISA_ALERT_LEVEL"}
# 논문 출처 (앱 논문 탭, 서버 SourceCode 기준)
PAPER_SOURCE_NAMES = ["arXiv", "IACR ePrint", "USENIX Security", "NDSS", "KCI"]


def render_hero(copy, root):
    hero = copy["hero"]
    title = "".join(f"{escape(line)}<br>" for line in hero["title_lines"])
    chips = "".join(
        f'<div class="hero-chip chip-{index + 1}"><span class="tag tag-{chip["tone"]}">{escape(chip["tag"])}</span><b>{escape(chip["text"])}</b></div>'
        for index, chip in enumerate(hero["chips"]))
    return f"""<section class="hero">
  <div class="hero-art" aria-hidden="true"></div>
  <div class="wrap hero-grid">
    <div class="hero-copy">
      <h1><span class="eyebrow"><i aria-hidden="true"></i>{escape(hero['eyebrow'])}</span>
        <span class="hero-headline">{title}<em>{escape(hero['title_accent'])}</em></span></h1>
      <p class="hero-lead">{escape(hero['lead'])}</p>
      {layout.render_store_buttons("light", "download")}
      <p class="hero-note">{escape(hero['note'])}</p>
    </div>
    <div class="hero-stage">
      {render_phone(root, hero['shot'], hero['shot_alt'], "phone-hero", is_lazy=False)}
      {chips}
    </div>
  </div>
</section>"""


def render_sources_section(copy, sources, briefing):
    """출처 이름 흐름 줄 + 최근 소식 카드가 흐르는 두 줄 (주간 브리핑 데이터)"""
    section = copy["sources"]
    article_source_names = [source["displayName"] for source in sources if source["code"] not in NON_ARTICLE_SOURCE_CODES]
    names = article_source_names + PAPER_SOURCE_NAMES
    marquee = "".join(f"<span>{escape(name)}</span>" for name in names)
    stream_cards = ""
    if briefing:
        items = briefing["exploited"] + briefing["notableNews"]
        cards = "".join(render_briefing_item(item, is_compact=True) for item in items[:12])
        stream_cards = f'<div class="stream" aria-label="최근 모은 소식"><div class="stream-track">{cards}{cards}</div></div>'
    count_text = f"공개 출처 {len(article_source_names)}곳과 논문 출처 {len(PAPER_SOURCE_NAMES)}곳" if sources else "공개 출처"
    return f"""<section class="sources band-dark" id="sources">
  <div class="wrap section-head reveal"><p class="kicker">{escape(section['kicker'])}</p><h2>{escape(section['title'])}</h2>
    <p>{escape(count_text)}을 모아요. {escape(section['body'])}</p></div>
  <div class="marquee" aria-label="모으는 출처"><div class="marquee-track">{marquee}{marquee}</div></div>
  {stream_cards}
</section>"""


def render_story_section(copy, root):
    """왼쪽 단계가 화면 가운데 오면 오른쪽 고정 폰 화면 교체 (모바일은 단계마다 화면)"""
    story = copy["story"]
    steps = "".join(f"""<article class="story-step{' is-active' if index == 0 else ''}" data-step="{step['shot']}">
        <p class="step-number">{index + 1:02d}</p>
        <h3>{'<br>'.join(escape(line) for line in step['title'])}</h3>
        <p>{escape(step['body'])}</p>
        <a class="text-link" href="{root}{step['link']}">자세히 보기 →</a>
        {render_phone(root, step['shot'], step['alt'], "phone-step")}
      </article>""" for index, step in enumerate(story["steps"]))
    shots = "".join(
        f'<img class="{"is-active" if index == 0 else ""}" data-shot="{step["shot"]}" src="{root}assets/shots/{step["shot"]}.webp" width="600" height="1304" alt="" loading="lazy">'
        for index, step in enumerate(story["steps"]))
    return f"""<section class="story" id="how">
  <div class="wrap">
    <div class="section-head reveal"><p class="kicker">{escape(story['kicker'])}</p><h2>{escape(story['title'])}</h2></div>
    <div class="story-grid">
      <div class="story-steps">{steps}</div>
      <div class="story-phone" aria-hidden="true"><div class="story-glow"></div><div class="phone phone-story"><div class="phone-screen">{shots}</div></div></div>
    </div>
  </div>
</section>"""


def render_feature_cards(root, feature_pages):
    return "".join(f"""<a class="feature-card reveal" href="{root}features/{page['slug']}/">
      <img src="{root}assets/icons/{page['icon']}.webp" width="120" height="120" alt="" loading="lazy">
      <h3>{escape(page['nav'])}</h3><p>{escape(page['card'])}</p><span class="text-link">자세히 보기 →</span></a>""" for page in feature_pages)


def render_audience_cards(root, audience_pages):
    return "".join(f"""<a class="audience-card reveal" href="{root}for/{page['slug']}/">
      <img src="{root}assets/covers/{page['cover']}.webp" width="640" height="320" alt="" loading="lazy">
      <div><h3>{escape(page['nav'])}</h3><p>{escape(page['card'])}</p></div></a>""" for page in audience_pages)


def render_principles_section(copy):
    principles = copy["principles"]
    items = "".join(f'<li class="reveal"><b>{index + 1:02d}</b><h3>{escape(item["title"])}</h3><p>{escape(item["body"])}</p></li>'
                    for index, item in enumerate(principles["items"]))
    return f"""<section class="principles band-dark">
  <div class="wrap"><div class="section-head reveal"><p class="kicker">{escape(principles['kicker'])}</p><h2>{escape(principles['title'])}</h2></div>
  <ol class="principle-list">{items}</ol></div>
</section>"""


def render_briefing_teaser(copy, root, briefing):
    if not briefing:
        return ""
    section = copy["briefing"]
    items = "".join(render_briefing_item(item) for item in briefing["exploited"][:4])
    period = f"{format_korean_date(briefing['periodStart'])} ~ {format_korean_date(briefing['periodEnd'])}"
    return f"""<section class="briefing-teaser">
  <div class="wrap">
    <div class="section-head reveal"><p class="kicker">{escape(section['kicker'])} · {escape(period)}</p><h2>{escape(section['title'])}</h2>
      <p>CISA KEV에 새로 오른 취약점 {briefing['exploitedCount']}건 중 일부예요. 제목을 누르면 원문으로 가요.</p></div>
    <div class="briefing-list reveal">{items}</div>
    <a class="button-outline" href="{root}briefing/">{escape(section['more'])} →</a>
  </div>
</section>"""


def render_home(copy, feature_copy, audience_copy, sources, briefing, shared_page):
    root = ""
    faq = copy["faq"]
    final = copy["final"]
    body = "\n".join([
        render_hero(copy, root),
        render_sources_section(copy, sources, briefing),
        render_story_section(copy, root),
        f"""<section class="features" id="features"><div class="wrap">
  <div class="section-head reveal"><p class="kicker">{escape(copy['features']['kicker'])}</p><h2>{escape(copy['features']['title'])}</h2></div>
  <div class="feature-grid">{render_feature_cards(root, feature_copy['pages'])}</div></div></section>""",
        f"""<section class="audiences" id="for"><div class="wrap">
  <div class="section-head reveal"><p class="kicker">{escape(copy['audiences']['kicker'])}</p><h2>{escape(copy['audiences']['title'])}</h2></div>
  <div class="audience-grid">{render_audience_cards(root, audience_copy['pages'])}</div></div></section>""",
        render_principles_section(copy),
        render_briefing_teaser(copy, root, briefing),
        f"""<section class="faq" id="faq"><div class="wrap faq-grid">
  <div class="section-head reveal"><p class="kicker">{escape(faq['kicker'])}</p><h2>{escape(faq['title'])}</h2></div>
  <div class="faq-list reveal">{render_faq_list(faq['items'])}</div></div></section>""",
        f"""<section class="final band-dark"><div class="final-art" aria-hidden="true"></div>
  <div class="wrap final-inner"><img src="{root}assets/icon/icon-512.png" width="88" height="88" alt="" loading="lazy" class="final-icon">
  <h2>{'<br>'.join(escape(line) for line in final['title_lines'])}<br><em>{escape(final['title_accent'])}</em></h2>
  {layout.render_store_buttons("light")}</div></section>""",
    ])
    meta = copy["meta"]
    page = dict(shared_page, path="", title=meta["title"], description=meta["description"], keywords=meta["keywords"],
                og_image="assets/og/home.png", body_class="page-home",
                json_ld=[layout.build_website_json_ld(), layout.build_software_application_json_ld(),
                         layout.build_faq_json_ld(faq["items"])])
    return layout.render_page(page, body)
