# -*- coding: utf-8 -*-
"""상세 페이지: 기능 5개(features/{slug}/) · 사용자별 5개(for/{slug}/) · 두 목록 페이지"""

from html import escape

import site_layout as layout
from site_parts import render_phone, render_faq_list


def render_page_hero(root, crumbs, kicker, heading, lead, shot_name, shot_alt):
    """상세 머리: 경로 표시 + 제목 + 설명 + 다운로드 + 폰"""
    return f"""<section class="page-hero">
  <div class="hero-art hero-art-soft" aria-hidden="true"></div>
  {layout.render_breadcrumb_nav(root, crumbs)}
  <div class="wrap page-hero-grid">
    <div><p class="kicker">{escape(kicker)}</p><h1>{escape(heading)}</h1><p class="hero-lead">{escape(lead)}</p>
      {layout.render_store_buttons("light")}</div>
    {render_phone(root, shot_name, shot_alt, "phone-page", is_lazy=False)}
  </div>
</section>"""


def render_related_links(root, kind_path, pages, slugs, heading):
    page_by_slug = {page["slug"]: page for page in pages}
    cards = "".join(f'<a class="related-card" href="{root}{kind_path}/{slug}/"><b>{escape(page_by_slug[slug]["nav"])}</b>'
                    f'<span>{escape(page_by_slug[slug]["card"])}</span></a>' for slug in slugs)
    return f'<section class="related"><div class="wrap"><h2>{escape(heading)}</h2><div class="related-grid">{cards}</div></div></section>'


def render_feature_page(feature, feature_pages, audience_pages, shared_page):
    path = f"features/{feature['slug']}/"
    root = "../../"
    crumbs = [("기능", "features/"), (feature["nav"], path)]
    sections = "".join(f"""<section class="detail-section reveal">
      <div class="detail-text"><h2>{escape(section['title'])}</h2><p>{escape(section['body'])}</p>
      {f'<a class="text-link" href="{root}{section["link"]}">이번 주 보안 브리핑 보기 →</a>' if section.get('link') else ''}</div>
      {render_phone(root, section['shot'], section['title'], 'phone-detail') if section.get('shot') else ''}
    </section>""" for section in feature["sections"])
    bullets = "".join(f"<li>{escape(bullet)}</li>" for bullet in feature["bullets"])
    users = [page for page in audience_pages if feature["slug"] in page["features"]]
    user_links = "".join(f'<a class="chip-link" href="{root}for/{page["slug"]}/">{escape(page["nav"])}</a>' for page in users)
    body = "\n".join([
        render_page_hero(root, crumbs, f"기능 · {feature['nav']}", feature["h1"], feature["lead"], feature["shot"], feature["shot_alt"]),
        f'<div class="wrap detail-body">{sections}</div>',
        f"""<section class="detail-summary band-dark"><div class="wrap"><h2>{escape(feature['nav'])}로 할 수 있는 것</h2><ul class="check-list">{bullets}</ul>
          {f'<p class="chip-row">이런 분이 많이 써요 {user_links}</p>' if users else ''}</div></section>""",
        f"""<section class="faq" id="faq"><div class="wrap faq-grid"><div class="section-head"><p class="kicker">자주 묻는 질문</p><h2>{escape(feature['nav'])} FAQ</h2></div>
          <div class="faq-list">{render_faq_list(feature['faq'])}</div></div></section>""",
        render_related_links(root, "features", feature_pages, feature["related"], "함께 보면 좋은 기능"),
    ])
    page = dict(shared_page, path=path, title=feature["title"], description=feature["description"],
                og_image=f"assets/og/feature-{feature['slug']}.png", body_class="page-detail",
                json_ld=[layout.build_breadcrumb_json_ld(crumbs), layout.build_faq_json_ld(feature["faq"]),
                         layout.build_software_application_json_ld()])
    return path, layout.render_page(page, body)


def render_audience_page(audience, feature_pages, audience_pages, shared_page):
    path = f"for/{audience['slug']}/"
    root = "../../"
    crumbs = [("누구에게", "for/"), (audience["nav"], path)]
    uses = "".join(f'<li class="use-card reveal"><b>{index + 1:02d}</b><h3>{escape(use["title"])}</h3><p>{escape(use["body"])}</p></li>'
                   for index, use in enumerate(audience["uses"]))
    other_slugs = [page["slug"] for page in audience_pages if page["slug"] != audience["slug"]]
    body = "\n".join([
        render_page_hero(root, crumbs, f"누구에게 · {audience['nav']}", audience["h1"], audience["lead"], audience["shot"], audience["shot_alt"]),
        f"""<section class="uses"><div class="wrap"><div class="section-head"><p class="kicker">이렇게 써요</p><h2>{escape(audience['nav'])}의 하루에 시큐브리프를 넣으면</h2></div>
          <ol class="use-grid">{uses}</ol></div></section>""",
        render_related_links(root, "features", feature_pages, audience["features"], "많이 쓰는 기능"),
        render_related_links(root, "for", audience_pages, other_slugs, "다른 자리에서는 이렇게 써요"),
    ])
    page = dict(shared_page, path=path, title=audience["title"], description=audience["description"],
                og_image=f"assets/og/for-{audience['slug']}.png", body_class="page-detail",
                json_ld=[layout.build_breadcrumb_json_ld(crumbs), layout.build_software_application_json_ld()])
    return path, layout.render_page(page, body)


def render_index_page(kind_path, index_copy, pages, card_renderer, shared_page):
    """features/ · for/ 목록 페이지"""
    path = f"{kind_path}/"
    root = "../"
    crumbs = [(index_copy["h1"], path)]
    body = f"""<section class="page-hero page-hero-compact"><div class="hero-art hero-art-soft" aria-hidden="true"></div>
  {layout.render_breadcrumb_nav(root, crumbs)}
  <div class="wrap"><h1>{escape(index_copy['h1'])}</h1><p class="hero-lead">{escape(index_copy['lead'])}</p></div></section>
<section class="index-list"><div class="wrap {'feature-grid' if kind_path == 'features' else 'audience-grid'}">{card_renderer(root, pages)}</div></section>"""
    page = dict(shared_page, path=path, title=index_copy["title"], description=index_copy["description"],
                og_image="assets/og/home.png", body_class="page-detail",
                json_ld=[layout.build_breadcrumb_json_ld(crumbs)])
    return path, layout.render_page(page, body)
