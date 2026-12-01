# -*- coding: utf-8 -*-
"""소개 사이트 생성: site-src(문구·데이터·자산) > site/ (GitHub Pages·시놀로지 공통 결과물)
사용: python3 site-src/build_site.py (fontTools·brotli·Pillow 필요)   (데이터 갱신은 먼저 fetch_site_data.py)
손으로 관리하는 site/privacy.html · terms.html · support.html · delete-data.html · style.css 는 건드리지 않음
"""

import glob
import json
import os
import re
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import site_content as content  # noqa: E402
import site_layout as layout  # noqa: E402
from build_og_images import build_all_og_images  # noqa: E402
from site_briefing import render_briefing_hub, render_briefing_page  # noqa: E402
from site_detail import render_audience_page, render_feature_page, render_index_page  # noqa: E402
from site_home import render_audience_cards, render_feature_cards, render_home  # noqa: E402

# 손으로 관리하는 페이지 (스토어 등록정보가 가리키는 주소, sitemap 에는 포함)
HAND_MANAGED_PAGES = ["privacy.html", "terms.html", "support.html", "delete-data.html"]
# 글꼴: 앱 서브셋(SecBriefSans, OFL 이름 변경본) > 사이트에 쓰인 글자만 woff2
FONT_SOURCE_DIRECTORY = os.path.join(content.SOURCE_DIRECTORY, "..", "mobile", "assets", "fonts")
WEB_FONT_FILES = ["SecBriefSans-Regular.ttf", "SecBriefSans-SemiBold.ttf", "SecBriefSans-ExtraBold.otf"]
# 글꼴 서브셋에 늘 넣는 글자 (숫자·영문·문장 부호)
ALWAYS_INCLUDED_CHARACTERS = "".join(chr(code) for code in range(0x20, 0x7F)) + "·›→…–—“”‘’"


def write_text(relative_path, text):
    path = os.path.join(content.OUTPUT_DIRECTORY, relative_path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as file:
        file.write(text)


def copy_static_assets():
    """site-src/assets > site/assets (아이콘 파일은 브랜드 원본에서 만듦)"""
    output_assets = os.path.join(content.OUTPUT_DIRECTORY, "assets")
    for folder in ["shots", "art", "icons", "covers"]:
        shutil.copytree(os.path.join(content.ASSET_SOURCE_DIRECTORY, folder), os.path.join(output_assets, folder), dirs_exist_ok=True)
    for file_name in ["site.css", "site.js"]:
        shutil.copy(os.path.join(content.ASSET_SOURCE_DIRECTORY, file_name), os.path.join(output_assets, file_name))
    build_icons(os.path.join(output_assets, "icon"))


def build_icons(icon_directory):
    """brand/app-icon-source.png > 파비콘 32·180, 512"""
    from PIL import Image
    os.makedirs(icon_directory, exist_ok=True)
    source_icon = Image.open(os.path.join(content.SOURCE_DIRECTORY, "..", "brand", "app-icon-source.png")).convert("RGB")
    for size, name in [(32, "favicon-32.png"), (180, "favicon-180.png"), (512, "icon-512.png")]:
        source_icon.resize((size, size), Image.LANCZOS).save(os.path.join(icon_directory, name), optimize=True)
    source_icon.resize((48, 48), Image.LANCZOS).save(os.path.join(content.OUTPUT_DIRECTORY, "favicon.ico"))


def build_fonts(page_texts):
    """생성한 모든 페이지 글자 > woff2 서브셋 3종 + OFL 라이선스"""
    from fontTools import subset
    font_directory = os.path.join(content.OUTPUT_DIRECTORY, "assets", "fonts")
    os.makedirs(font_directory, exist_ok=True)
    visible_text = re.sub(r"<[^>]+>", " ", " ".join(page_texts))
    characters = "".join(sorted(set(visible_text + ALWAYS_INCLUDED_CHARACTERS)))
    for font_file in WEB_FONT_FILES:
        options = subset.Options()
        options.flavor = "woff2"
        options.layout_features = ["kern", "liga", "calt"]
        font = subset.load_font(os.path.join(FONT_SOURCE_DIRECTORY, font_file), options)
        subsetter = subset.Subsetter(options)
        subsetter.populate(text=characters)
        subsetter.subset(font)
        output_name = os.path.splitext(font_file)[0] + ".woff2"
        subset.save_font(font, os.path.join(font_directory, output_name), options)
    shutil.copy(os.path.join(FONT_SOURCE_DIRECTORY, "Pretendard-OFL.txt"), os.path.join(font_directory, "Pretendard-OFL.txt"))


def load_briefings():
    """data/briefing/*.json 최신순"""
    paths = sorted(glob.glob(os.path.join(content.DATA_DIRECTORY, "briefing", "*.json")), reverse=True)
    briefings = []
    for path in paths:
        with open(path, encoding="utf-8") as file:
            briefings.append(json.load(file))
    return briefings


def render_not_found_page(shared_page):
    """404: 어느 깊이에서나 열리므로 절대 주소 링크"""
    page = dict(shared_page, path="404.html", title="페이지를 찾을 수 없어요 - 시큐브리프(SecBrief)",
                description="주소가 바뀌었거나 없는 페이지예요.", body_class="page-detail")
    html = layout.render_page(page, f"""<section class="page-hero page-hero-compact not-found"><div class="hero-art hero-art-soft" aria-hidden="true"></div>
  <div class="wrap"><p class="kicker">404</p><h1>페이지를 찾을 수 없어요</h1><p class="hero-lead">주소가 바뀌었거나 없는 페이지예요.</p>
  <a class="button-outline" href="{content.SITE_URL}">시큐브리프 홈으로 →</a></div></section>""")
    # 상대 경로 > 절대 경로 (404 는 /a/b/c 같은 깊은 주소에서도 보임)
    html = html.replace('href="assets/', f'href="{content.SITE_URL}assets/').replace('src="assets/', f'src="{content.SITE_URL}assets/')
    html = re.sub(r'href="(features/|for/|briefing/|#faq|#download|privacy\.html|terms\.html|support\.html|delete-data\.html)',
                  lambda match: f'href="{content.SITE_URL}{match.group(1)}', html)
    return html.replace('href="./"', f'href="{content.SITE_URL}"').replace('<meta name="robots" content="index, follow, max-image-preview:large">',
                                                                         '<meta name="robots" content="noindex">')


def build_sitemap(page_paths, latest_modified_date):
    urls = "".join(f"<url><loc>{content.absolute_url(path)}</loc><lastmod>{latest_modified_date}</lastmod></url>\n" for path in page_paths)
    return f'<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n{urls}</urlset>\n'


def main():
    home_copy, feature_copy, audience_copy = content.load_copy("home"), content.load_copy("features"), content.load_copy("audiences")
    sources = content.load_data("sources", [])
    catalog = content.load_data("catalog", {"namesByKind": {}})
    topic_name_by_code = {tag["code"]: tag["name"] for tag in catalog["namesByKind"].get("TOPIC", [])}
    briefings = load_briefings()
    shared_page = {"features": feature_copy["pages"], "audiences": audience_copy["pages"]}

    # 페이지 생성 (경로, html)
    rendered_pages = [("", render_home(home_copy, feature_copy, audience_copy, sources, briefings[0] if briefings else None, shared_page))]
    rendered_pages.append(render_index_page("features", feature_copy["index"], feature_copy["pages"], render_feature_cards, shared_page))
    rendered_pages.append(render_index_page("for", audience_copy["index"], audience_copy["pages"], render_audience_cards, shared_page))
    rendered_pages += [render_feature_page(page, feature_copy["pages"], audience_copy["pages"], shared_page) for page in feature_copy["pages"]]
    rendered_pages += [render_audience_page(page, feature_copy["pages"], audience_copy["pages"], shared_page) for page in audience_copy["pages"]]
    if briefings:
        rendered_pages.append(render_briefing_hub(briefings, shared_page))
        rendered_pages += [render_briefing_page(briefing, topic_name_by_code, shared_page) for briefing in briefings]

    for path, html in rendered_pages:
        write_text(path + "index.html" if path == "" or path.endswith("/") else path, html)
    not_found_html = render_not_found_page(shared_page)
    write_text("404.html", not_found_html)

    copy_static_assets()
    build_fonts([html for _, html in rendered_pages] + [not_found_html])
    build_all_og_images(content.OUTPUT_DIRECTORY, home_copy, feature_copy["pages"], audience_copy["pages"])

    # 검색엔진용 파일
    latest_modified_date = briefings[0]["briefingDate"] if briefings else "2026-12-01"
    write_text("sitemap.xml", build_sitemap([path for path, _ in rendered_pages] + HAND_MANAGED_PAGES, latest_modified_date))
    write_text("robots.txt", f"User-agent: *\nAllow: /\nDisallow: /assets/fonts/\n\nSitemap: {content.SITE_URL}sitemap.xml\n")
    app_ads_path = os.path.join(content.OUTPUT_DIRECTORY, "app-ads.txt")
    if content.APP_ADS_TEXT:
        write_text("app-ads.txt", content.APP_ADS_TEXT)
    elif os.path.exists(app_ads_path):
        os.remove(app_ads_path)
    # 검색엔진 소유 확인 파일 (있으면 루트로)
    for verification_file in glob.glob(os.path.join(content.SOURCE_DIRECTORY, "site_verification", "*")):
        shutil.copy(verification_file, content.OUTPUT_DIRECTORY)
    print(f"[site build] {len(rendered_pages)} pages + 404 > {os.path.relpath(content.OUTPUT_DIRECTORY)}")


if __name__ == "__main__":
    main()
