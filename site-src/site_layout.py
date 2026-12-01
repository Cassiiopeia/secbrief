# -*- coding: utf-8 -*-
"""모든 페이지 공통 틀: <head>(메타·OG·JSON-LD) · 머리 줄 · 스토어 버튼 · 바닥글 · 페이지 감싸기"""

import json
from html import escape

import site_content as content

APPLE_LOGO = ('<svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M16.4 12.6c0-2.5 2.1-3.7 2.2-3.8-1.2-1.7-3-2-3.7-2-1.6-.2-3.1.9-3.9.9-.8 0-2-.9-3.4-.9-1.7 0-3.3 1-4.2 2.6-1.8 3.1-.5 7.7 1.3 10.2.9 1.2 1.9 2.6 3.2 2.6 1.3-.1 1.8-.8 3.3-.8s2 .8 3.4.8 2.2-1.3 3.1-2.5c1-1.4 1.4-2.8 1.4-2.9 0 0-2.7-1-2.7-4.2zM13.9 5.2c.7-.9 1.2-2 1-3.2-1 0-2.3.7-3 1.6-.7.8-1.2 2-1.1 3.1 1.2.1 2.3-.6 3.1-1.5z"/></svg>')
PLAY_LOGO = ('<svg width="18" height="20" viewBox="0 0 24 26" fill="currentColor" aria-hidden="true"><path d="M1 1.5v23l12-11.5zM14.5 14.4l3 2.9-13 7.4zM14.5 11.6l-10-10.3 13 7.4zM19 10l3.4 2c.8.5.8 1.5 0 2L19 16l-3.3-3z"/></svg>')

# 머리 줄 메뉴: (이름, 경로)
NAVIGATION_ITEMS = [("기능", "features/"), ("누구에게", "for/"), ("이번 주 브리핑", "briefing/"), ("자주 묻는 질문", "#faq")]
# 글꼴 미리 받기 (첫 화면 제목·본문)
PRELOADED_FONT_FILES = ["SecBriefSans-ExtraBold.woff2", "SecBriefSans-Regular.woff2"]


def to_json_ld(value):
    """JSON-LD <script> (</ 이스케이프로 스크립트 조기 종료 방지)"""
    text = json.dumps(value, ensure_ascii=False).replace("</", "<\\/")
    return f'<script type="application/ld+json">{text}</script>'


def build_software_application_json_ld():
    """SoftwareApplication: 이름 2개(시큐브리프·SecBrief) + 공개된 스토어 주소"""
    download_urls = [content.APP_STORE_URL] + ([content.PLAY_STORE_URL] if content.IS_PLAY_STORE_PUBLIC else [])
    operating_systems = "iOS, Android" if content.IS_PLAY_STORE_PUBLIC else "iOS"
    return {
        "@context": "https://schema.org", "@type": "MobileApplication",
        "name": content.SITE_NAME, "alternateName": content.SITE_ALTERNATE_NAMES,
        "operatingSystem": operating_systems, "applicationCategory": "NewsApplication",
        "description": "KISA, CISA KEV, NVD, GitHub 보안 권고, 국내외 보안 매체 소식을 모아 한국어 한 줄 결론과 원문 링크로 보여 주는 보안 뉴스·취약점 알림 앱",
        "inLanguage": "ko", "url": content.SITE_URL, "image": content.absolute_url("assets/icon/icon-512.png"),
        "downloadUrl": download_urls, "installUrl": download_urls,
        "offers": [{"@type": "Offer", "price": "0", "priceCurrency": "KRW", "url": url} for url in download_urls],
        "author": {"@type": "Person", "name": content.DEVELOPER_NAME},
        "publisher": {"@type": "Organization", "name": content.BUSINESS_NAME},
    }


def build_website_json_ld():
    return {"@context": "https://schema.org", "@type": "WebSite", "name": content.SITE_NAME,
            "alternateName": content.SITE_ALTERNATE_NAMES, "url": content.SITE_URL, "inLanguage": "ko"}


def build_breadcrumb_json_ld(crumbs):
    """crumbs: [(이름, 경로)] > BreadcrumbList (홈 포함)"""
    items = [("홈", "")] + crumbs
    return {"@context": "https://schema.org", "@type": "BreadcrumbList", "itemListElement": [
        {"@type": "ListItem", "position": index + 1, "name": name, "item": content.absolute_url(path)}
        for index, (name, path) in enumerate(items)]}


def build_faq_json_ld(question_answer_pairs):
    return {"@context": "https://schema.org", "@type": "FAQPage", "mainEntity": [
        {"@type": "Question", "name": question, "acceptedAnswer": {"@type": "Answer", "text": answer}}
        for question, answer in question_answer_pairs]}


def render_head(page):
    """page: path, title, description, og_image(경로), json_ld(목록), keywords(선택)"""
    root = content.relative_root(page["path"])
    canonical_url = content.absolute_url(page["path"])
    og_image_url = content.absolute_url(page.get("og_image", "assets/og/home.png"))
    title, description = escape(page["title"]), escape(page["description"])
    verification_tags = "".join(
        f'<meta name="{name}" content="{escape(value)}">' for name, value in
        (("google-site-verification", content.GOOGLE_SITE_VERIFICATION), ("naver-site-verification", content.NAVER_SITE_VERIFICATION))
        if value)
    keywords_tag = f'<meta name="keywords" content="{escape(page["keywords"])}">' if page.get("keywords") else ""
    preload_tags = "".join(
        f'<link rel="preload" href="{root}assets/fonts/{font_file}" as="font" type="font/woff2" crossorigin>'
        for font_file in PRELOADED_FONT_FILES)
    json_ld_tags = "".join(to_json_ld(value) for value in page.get("json_ld", []))
    version = content.ASSET_VERSION
    return f"""<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>{title}</title>
<meta name="description" content="{description}">
{keywords_tag}<link rel="canonical" href="{canonical_url}">
<link rel="alternate" hreflang="ko" href="{canonical_url}">
<link rel="alternate" hreflang="x-default" href="{canonical_url}">
<meta name="robots" content="index, follow, max-image-preview:large">
<meta name="theme-color" content="#131313">
<meta name="color-scheme" content="light dark">
<meta name="apple-itunes-app" content="app-id={content.APP_STORE_APP_ID}">
{verification_tags}<meta property="og:type" content="website">
<meta property="og:site_name" content="{content.SITE_NAME} SecBrief">
<meta property="og:locale" content="ko_KR">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{description}">
<meta property="og:url" content="{canonical_url}">
<meta property="og:image" content="{og_image_url}">
<meta property="og:image:width" content="1200"><meta property="og:image:height" content="630">
<meta property="og:image:alt" content="{title}">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{title}">
<meta name="twitter:description" content="{description}">
<meta name="twitter:image" content="{og_image_url}">
<link rel="icon" href="{root}assets/icon/favicon-32.png" sizes="32x32" type="image/png">
<link rel="apple-touch-icon" href="{root}assets/icon/favicon-180.png">
{preload_tags}
<link rel="stylesheet" href="{root}assets/site.css?v={version}">
<script defer src="{root}assets/site.js?v={version}"></script>
{json_ld_tags}
</head>"""


def render_header(root, variant="dark"):
    """머리 줄 (variant: dark 어두운 히어로 위, light 밝은 페이지)"""
    links = "".join(
        f'<a href="{root}{path}">{escape(name)}</a>'
        for name, path in NAVIGATION_ITEMS)
    return f"""<header class="site-header header-{variant}" data-header>
  <a class="brand" href="{root or './'}" aria-label="시큐브리프 홈"><img src="{root}assets/icon/favicon-180.png" width="30" height="30" alt="">시큐브리프</a>
  <nav class="header-nav" aria-label="주요 메뉴">{links}</nav>
  <a class="header-cta" href="{root}#download">앱 받기</a>
</header>"""


def render_store_buttons(variant="light", element_id=""):
    """App Store · Google Play 버튼 (variant: light 어두운 바탕용, dark 밝은 바탕용). Play 비공개면 '곧 출시' 표시"""
    id_attribute = f' id="{element_id}"' if element_id else ""
    app_store_button = (f'<a class="store-button store-primary" href="{content.APP_STORE_URL}" rel="noopener">{APPLE_LOGO}'
                        f'<span><small>App Store에서</small>내려받기</span></a>')
    if content.IS_PLAY_STORE_PUBLIC:
        play_button = (f'<a class="store-button store-secondary" href="{content.PLAY_STORE_URL}" rel="noopener">{PLAY_LOGO}'
                       f'<span><small>Google Play에서</small>내려받기</span></a>')
    else:
        play_button = (f'<span class="store-button store-secondary is-pending" aria-disabled="true">{PLAY_LOGO}'
                       f'<span><small>Google Play</small>출시 준비 중</span></span>')
    return f'<div class="store-buttons store-{variant}"{id_attribute}>{app_store_button}{play_button}</div>'


def render_footer(root, features, audiences):
    feature_links = "".join(f'<a href="{root}features/{page["slug"]}/">{escape(page["nav"])}</a>' for page in features)
    audience_links = "".join(f'<a href="{root}for/{page["slug"]}/">{escape(page["nav"])}</a>' for page in audiences)
    return f"""<footer class="site-footer">
  <div class="wrap footer-grid">
    <div class="footer-brand">
      <a class="brand" href="{root or './'}"><img src="{root}assets/icon/favicon-180.png" width="30" height="30" alt="" loading="lazy">시큐브리프</a>
      <p>SecBrief · 보안 뉴스·취약점 알림을 한국어 한 줄로</p>
    </div>
    <nav aria-label="기능"><h2>기능</h2>{feature_links}<a href="{root}briefing/">이번 주 보안 브리핑</a></nav>
    <nav aria-label="누구에게"><h2>누구에게</h2>{audience_links}</nav>
    <nav aria-label="안내"><h2>안내</h2><a href="{root}privacy.html">개인정보처리방침</a><a href="{root}terms.html">이용약관</a><a href="{root}support.html">문의·지원</a><a href="{root}delete-data.html">데이터 삭제</a></nav>
  </div>
  <div class="wrap footer-business">
    <p>상호 {escape(content.BUSINESS_NAME)} · 대표 {escape(content.BUSINESS_REPRESENTATIVE)} · 사업자등록번호 {content.BUSINESS_REGISTRATION_NUMBER} · 통신판매업 신고 {escape(content.MAIL_ORDER_REGISTRATION_NUMBER)} · 문의 <a href="mailto:{content.CONTACT_EMAIL}">{content.CONTACT_EMAIL}</a></p>
    <p>시큐브리프는 공개된 보안 자료만 모아요. 기사 본문은 싣지 않고 원문 링크로 안내해요. © 2026 {escape(content.BUSINESS_NAME)}</p>
  </div>
</footer>"""


def render_breadcrumb_nav(root, crumbs):
    """눈에 보이는 경로 표시 (홈 > ...)"""
    parts = [f'<a href="{root or "./"}">홈</a>'] + [
        f'<a href="{root}{path}">{escape(name)}</a>' if index < len(crumbs) - 1 else f'<span aria-current="page">{escape(name)}</span>'
        for index, (name, path) in enumerate(crumbs)]
    separator = ' <span aria-hidden="true">›</span> '
    return f'<nav class="breadcrumb wrap" aria-label="현재 위치">{separator.join(parts)}</nav>'


def render_page(page, body_html, header_variant="dark"):
    root = content.relative_root(page["path"])
    return f"""<!DOCTYPE html>
<html lang="ko">
{render_head(page)}
<body class="{page.get('body_class', '')}">
<a class="skip-link" href="#main">본문으로 건너뛰기</a>
{render_header(root, header_variant)}
<main id="main">
{body_html}
</main>
{render_footer(root, page["features"], page["audiences"])}
</body>
</html>
"""
