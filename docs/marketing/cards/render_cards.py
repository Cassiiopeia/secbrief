"""
홍보 카드 PNG 생성: 카드 정의(JSON) > 브랜드 토큰·폰트 입힌 HTML > Chrome 헤드리스 캡처
배경 그림은 backgrounds/ (이미지 하네스로 만든 글자 없는 AI 그림), 글자는 전부 여기서 HTML 로 얹음

사용:
  python3 docs/marketing/cards/render_cards.py                      # cards.json 전체
  python3 docs/marketing/cards/render_cards.py --only sq-launch     # 카드 1장
  python3 docs/marketing/cards/render_cards.py --cards data/weekly-kev-2026-12-01.json
"""

import argparse
import html
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

CARDS_DIRECTORY = Path(__file__).resolve().parent
REPOSITORY_ROOT = CARDS_DIRECTORY.parents[2]
# 색·폰트·아이콘 단일 원본 (brand/)
BRAND_COLORS_PATH = REPOSITORY_ROOT / "brand" / "brand-colors.json"
BRAND_FONTS_DIRECTORY = REPOSITORY_ROOT / "brand" / "fonts" / "source"
APP_ICON_PATH = REPOSITORY_ROOT / "brand" / "app-icon-source.png"
BACKGROUNDS_DIRECTORY = CARDS_DIRECTORY / "backgrounds"
OUTPUT_DIRECTORY = CARDS_DIRECTORY / "png"
DEFAULT_CARDS_PATH = CARDS_DIRECTORY / "cards.json"

CHROME_CANDIDATE_PATHS = [
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "/Applications/Chromium.app/Contents/MacOS/Chromium",
    "google-chrome",
    "chromium",
]


def load_brand_colors(theme: str) -> dict:
    """brand-colors.json > 테마(light/dark) 한 벌의 CSS 변수 값"""
    raw_colors = json.loads(BRAND_COLORS_PATH.read_text(encoding="utf-8"))
    return {
        name: value[theme]
        for name, value in raw_colors.items()
        if isinstance(value, dict) and theme in value
    }


def find_chrome_executable() -> str:
    for candidate in CHROME_CANDIDATE_PATHS:
        if Path(candidate).exists() or shutil.which(candidate):
            return candidate
    sys.exit("[render cards] chrome not found : install Google Chrome")


def build_font_faces() -> str:
    # Pretendard(본문·제목), D2Coding(CVE 번호 같은 고정폭 값)
    font_files = {
        ("Pretendard", 500): "Pretendard-Medium.ttf",
        ("Pretendard", 600): "Pretendard-SemiBold.ttf",
        ("Pretendard", 700): "Pretendard-Bold.ttf",
        ("Pretendard", 800): "Pretendard-ExtraBold.otf",
        ("D2Coding", 400): "D2Coding-Regular.ttf",
        ("D2Coding", 700): "D2Coding-Bold.ttf",
    }
    return "\n".join(
        f"@font-face{{font-family:'{family}';font-weight:{weight};"
        f"src:url('{(BRAND_FONTS_DIRECTORY / file_name).as_uri()}');}}"
        for (family, weight), file_name in font_files.items()
    )


def escape_with_line_breaks(text: str) -> str:
    """카드 문구의 \\n > <br> (나머지는 HTML 이스케이프)"""
    return "<br>".join(html.escape(line) for line in text.split("\n"))


def build_footer_html(card: dict) -> str:
    footer_text = card.get("footer", "App Store · Google Play")
    return (
        '<div class="footer">'
        f'<img class="app-icon" src="{APP_ICON_PATH.as_uri()}">'
        '<span class="app-name">시큐브리프</span>'
        + (f'<span class="footer-text">{html.escape(footer_text)}</span>' if footer_text else "")
        + "</div>"
    )


def build_headline_body(card: dict) -> str:
    """기본 카드: 머리 딱지 > 큰 제목 > 보조 문구 > 바닥 줄"""
    eyebrow_html = f'<div class="eyebrow">{html.escape(card["eyebrow"])}</div>' if card.get("eyebrow") else ""
    body_html = f'<div class="body">{escape_with_line_breaks(card["body"])}</div>' if card.get("body") else ""
    return (
        f'<div class="content">{eyebrow_html}'
        f'<div class="headline">{escape_with_line_breaks(card["headline"])}</div>{body_html}</div>'
        f"{build_footer_html(card)}"
    )


def build_notification_body(card: dict) -> str:
    """알림 티저 카드: 제목 > 푸시 알림 모양 말풍선 1~3개 > 바닥 줄"""
    bubbles_html = "".join(
        '<div class="bubble">'
        f'<img class="bubble-icon" src="{APP_ICON_PATH.as_uri()}">'
        '<div class="bubble-text">'
        f'<div class="bubble-head"><b>{html.escape(item["title"])}</b><span>{html.escape(item.get("time", "지금"))}</span></div>'
        f'<div class="bubble-body">{html.escape(item["text"])}</div>'
        "</div></div>"
        for item in card["notifications"]
    )
    eyebrow_html = f'<div class="eyebrow">{html.escape(card["eyebrow"])}</div>' if card.get("eyebrow") else ""
    return (
        f'<div class="content">{eyebrow_html}'
        f'<div class="headline small">{escape_with_line_breaks(card["headline"])}</div>'
        f'<div class="bubbles">{bubbles_html}</div></div>'
        f"{build_footer_html(card)}"
    )


def build_list_body(card: dict) -> str:
    """목록 카드 (주간 KEV 등): 머리 딱지 > 큰 숫자 제목 > 행 목록(코드·제목·한 줄) > 출처 바닥 줄"""
    rows_html = "".join(
        '<div class="row">'
        f'<div class="row-code">{html.escape(row.get("code", ""))}</div>'
        f'<div class="row-title">{html.escape(row["title"])}</div>'
        + (f'<div class="row-line">{html.escape(row["line"])}</div>' if row.get("line") else "")
        + "</div>"
        for row in card["rows"]
    )
    more_html = f'<div class="more">{html.escape(card["more"])}</div>' if card.get("more") else ""
    return (
        f'<div class="content"><div class="eyebrow">{html.escape(card["eyebrow"])}</div>'
        f'<div class="headline small">{escape_with_line_breaks(card["headline"])}</div>'
        f'<div class="rows">{rows_html}</div>{more_html}</div>'
        f"{build_footer_html(card)}"
    )


LAYOUT_BUILDERS = {
    "headline": build_headline_body,
    "notification": build_notification_body,
    "list": build_list_body,
}


def build_card_html(card: dict) -> str:
    colors = load_brand_colors(card.get("theme", "dark"))
    width, height = card["width"], card["height"]
    # 글자 크기는 짧은 변 기준 비율 (1080 정사각 = 1.0)
    # 가로로 긴 카드(링크 미리보기·영상)는 "scale" 로 키움
    scale = card.get("scale", min(width, height) / 1080)
    background_path = BACKGROUNDS_DIRECTORY / card["background"]
    text_width_percent = card.get("textWidthPercent", 62)
    body_html = LAYOUT_BUILDERS[card.get("layout", "headline")](card)
    # 글 위치: top(기본, 그림이 아래쪽) / bottom(그림이 위쪽인 히어로·영상 카드)
    is_content_at_bottom = card.get("contentAnchor") == "bottom"
    content_vertical_rule = f"bottom:{150*scale}px" if is_content_at_bottom else f"top:{80*scale}px"
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>
{build_font_faces()}
:root{{--accent:{colors['accent']};--on-accent:{colors['onAccent']};--feature:{colors['feature']};
--background:{colors['background']};--surface:{colors['surface']};--raised:{colors['surfaceRaised']};--label:{colors['label']};}}
*{{margin:0;padding:0;box-sizing:border-box}}
html,body{{width:{width}px;height:{height}px;overflow:hidden}}
body{{font-family:'Pretendard';color:var(--label);background:var(--background) url('{background_path.as_uri()}') center/cover no-repeat;
position:relative;letter-spacing:-0.02em;word-break:keep-all}}
.content{{position:absolute;left:{72*scale}px;width:{text_width_percent}%;{content_vertical_rule}}}
.eyebrow{{display:inline-block;background:var(--accent);color:var(--on-accent);font-weight:700;font-size:{30*scale}px;
padding:{10*scale}px {22*scale}px;border-radius:{999}px;margin-bottom:{36*scale}px}}
.headline{{font-weight:800;font-size:{card.get('headlineSize', 84)*scale}px;line-height:1.18}}
.headline.small{{font-size:{card.get('headlineSize', 64)*scale}px}}
.body{{margin-top:{32*scale}px;font-weight:500;font-size:{card.get('bodySize', 36)*scale}px;line-height:1.45;opacity:.78}}
.footer{{position:absolute;left:{72*scale}px;bottom:{64*scale}px;display:flex;align-items:center;gap:{16*scale}px}}
.app-icon{{width:{64*scale}px;height:{64*scale}px;border-radius:{16*scale}px}}
.app-name{{font-weight:800;font-size:{36*scale}px}}
.footer-text{{font-weight:600;font-size:{28*scale}px;opacity:.6;margin-left:{8*scale}px}}
.bubbles{{margin-top:{44*scale}px;display:flex;flex-direction:column;gap:{20*scale}px}}
.bubble{{display:flex;gap:{20*scale}px;align-items:flex-start;background:color-mix(in srgb,var(--surface) 88%,transparent);
border:1px solid color-mix(in srgb,var(--label) 10%,transparent);border-radius:{32*scale}px;padding:{26*scale}px {28*scale}px;
backdrop-filter:blur(12px)}}
.bubble-icon{{width:{64*scale}px;height:{64*scale}px;border-radius:{16*scale}px;flex:none}}
.bubble-text{{flex:1}}
.bubble-head{{display:flex;justify-content:space-between;font-size:{30*scale}px;margin-bottom:{6*scale}px}}
.bubble-head span{{opacity:.5;font-weight:500}}
.bubble-body{{font-size:{30*scale}px;line-height:1.4;font-weight:500;opacity:.85}}
.rows{{margin-top:{36*scale}px;display:flex;flex-direction:column;gap:{14*scale}px}}
.row{{background:var(--surface);border-radius:{24*scale}px;padding:{20*scale}px {26*scale}px;
box-shadow:0 {4*scale}px {16*scale}px rgba(0,0,0,.06)}}
.row-code{{font-family:'D2Coding';font-weight:700;font-size:{24*scale}px;color:var(--feature)}}
.row-title{{font-weight:700;font-size:{30*scale}px;margin-top:{4*scale}px}}
.row-line{{font-weight:500;font-size:{24*scale}px;opacity:.7;margin-top:{4*scale}px;line-height:1.4}}
.more{{margin-top:{16*scale}px;font-weight:600;font-size:{26*scale}px;opacity:.6}}
</style></head><body>{body_html}</body></html>"""


def render_card_to_png(card: dict, chrome_path: str, html_directory: Path) -> Path:
    html_path = html_directory / f"{card['id']}.html"
    html_path.write_text(build_card_html(card), encoding="utf-8")
    output_path = OUTPUT_DIRECTORY / f"{card['id']}.png"
    subprocess.run(
        [
            chrome_path,
            "--headless=new",
            "--disable-gpu",
            "--hide-scrollbars",
            "--force-device-scale-factor=1",
            "--allow-file-access-from-files",
            f"--window-size={card['width']},{card['height']}",
            f"--screenshot={output_path}",
            "--virtual-time-budget=3000",
            html_path.as_uri(),
        ],
        check=True,
        capture_output=True,
    )
    return output_path


def main() -> None:
    parser = argparse.ArgumentParser(description="render marketing cards to PNG")
    parser.add_argument("--cards", type=Path, default=DEFAULT_CARDS_PATH)
    parser.add_argument("--only", help="카드 id 1개만")
    arguments = parser.parse_args()

    cards = json.loads(arguments.cards.read_text(encoding="utf-8"))["cards"]
    if arguments.only:
        cards = [card for card in cards if card["id"] == arguments.only]
    OUTPUT_DIRECTORY.mkdir(parents=True, exist_ok=True)
    chrome_path = find_chrome_executable()

    # 카드별 HTML 작성 > 캡처 (HTML 은 임시 폴더, PNG 만 png/ 에 남김)
    with tempfile.TemporaryDirectory() as html_directory:
        for card in cards:
            output_path = render_card_to_png(card, chrome_path, Path(html_directory))
            print(f"[render cards] {card['id']} > {output_path.relative_to(REPOSITORY_ROOT)}")
            # 사본 위치 (예: 사이트 og:image): 손으로 복사하지 않고 여기서만 생성
            for extra_path in card.get("alsoWriteTo", []):
                shutil.copyfile(output_path, REPOSITORY_ROOT / extra_path)
                print(f"[render cards] {card['id']} > {extra_path}")


if __name__ == "__main__":
    main()
