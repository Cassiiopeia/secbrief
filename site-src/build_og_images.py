# -*- coding: utf-8 -*-
"""페이지별 공유 이미지(OG 1200x630): 브랜드 리본 바탕 + 머리말 + 제목 + 앱 이름
바탕 그림은 pro-image 산출물(assets/art/ribbon-wide-dark.webp), 글자는 브랜드 글꼴(brand/fonts/source)
"""

import os

from PIL import Image, ImageDraw, ImageFont

import site_content as content

OG_WIDTH_PIXELS, OG_HEIGHT_PIXELS = 1200, 630
TEXT_LEFT_PIXELS = 72
# 제목 한 줄 최대 폭 (오른쪽 리본 그림을 가리지 않게)
HEADLINE_MAXIMUM_WIDTH_PIXELS = 700
HEADLINE_FONT_SIZE = 76
MINT, VIOLET_LIGHT, WHITE, MUTED = "#3CFFD0", "#B69BFF", "#FFFFFF", "#A8A8A2"
BRAND_FONT_DIRECTORY = os.path.join(content.SOURCE_DIRECTORY, "..", "brand", "fonts", "source")


def load_font(file_name, size):
    return ImageFont.truetype(os.path.join(BRAND_FONT_DIRECTORY, file_name), size)


def wrap_headline(draw, text, font):
    """낱말 단위 줄바꿈 (최대 폭 안, 최대 3줄)"""
    lines, current_line = [], ""
    for word in text.replace("\n", " \n ").split(" "):
        if word == "\n":
            lines.append(current_line.strip())
            current_line = ""
            continue
        candidate = f"{current_line} {word}".strip()
        if draw.textlength(candidate, font=font) <= HEADLINE_MAXIMUM_WIDTH_PIXELS:
            current_line = candidate
        else:
            lines.append(current_line)
            current_line = word
    lines.append(current_line)
    return [line for line in lines if line][:3]


def draw_og_image(output_path, eyebrow, headline):
    background = Image.open(os.path.join(content.ASSET_SOURCE_DIRECTORY, "art", "ribbon-wide-dark.webp")).convert("RGB")
    canvas = background.resize((OG_WIDTH_PIXELS, OG_HEIGHT_PIXELS))
    draw = ImageDraw.Draw(canvas)
    eyebrow_font = load_font("Pretendard-SemiBold.ttf", 28)
    headline_font = load_font("Pretendard-ExtraBold.otf", HEADLINE_FONT_SIZE)
    brand_font = load_font("Pretendard-Bold.ttf", 34)

    # 머리말 알약 (민트)
    eyebrow_width = draw.textlength(eyebrow, font=eyebrow_font)
    draw.rounded_rectangle((TEXT_LEFT_PIXELS, 96, TEXT_LEFT_PIXELS + eyebrow_width + 40, 148), radius=26, fill=MINT)
    draw.text((TEXT_LEFT_PIXELS + 20, 106), eyebrow, font=eyebrow_font, fill="#131313")
    # 제목 (마지막 줄 민트)
    lines = wrap_headline(draw, headline, headline_font)
    top = 190
    for index, line in enumerate(lines):
        draw.text((TEXT_LEFT_PIXELS, top), line, font=headline_font, fill=MINT if index == len(lines) - 1 and len(lines) > 1 else WHITE)
        top += HEADLINE_FONT_SIZE + 18
    # 앱 아이콘 + 이름 (아래)
    icon = Image.open(os.path.join(content.SOURCE_DIRECTORY, "..", "brand", "app-icon-source.png")).convert("RGBA").resize((64, 64))
    mask = Image.new("L", icon.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, 63, 63), radius=15, fill=255)
    canvas.paste(icon, (TEXT_LEFT_PIXELS, OG_HEIGHT_PIXELS - 124), mask)
    draw.text((TEXT_LEFT_PIXELS + 84, OG_HEIGHT_PIXELS - 118), "시큐브리프", font=brand_font, fill=WHITE)
    brand_width = draw.textlength("시큐브리프", font=brand_font)
    draw.text((TEXT_LEFT_PIXELS + 84 + brand_width + 14, OG_HEIGHT_PIXELS - 112), "SecBrief", font=load_font("Pretendard-Medium.ttf", 28), fill=VIOLET_LIGHT)
    os.makedirs(os.path.dirname(output_path), exist_ok=True)
    canvas.save(output_path, optimize=True)


def build_all_og_images(output_directory, home_copy, feature_pages, audience_pages):
    """home · feature-{slug} · for-{slug} · briefing"""
    og_directory = os.path.join(output_directory, "assets", "og")
    hero = home_copy["hero"]
    draw_og_image(os.path.join(og_directory, "home.png"), "보안 뉴스·취약점 알림 앱", " ".join(hero["title_lines"]) + "\n" + hero["title_accent"])
    for page in feature_pages:
        draw_og_image(os.path.join(og_directory, f"feature-{page['slug']}.png"), page["nav"], page["h1"])
    for page in audience_pages:
        draw_og_image(os.path.join(og_directory, f"for-{page['slug']}.png"), page["nav"], page["h1"].split(": ", 1)[-1])
    draw_og_image(os.path.join(og_directory, "briefing.png"), "이번 주 보안 브리핑", "악용 중 취약점과\n긴급 소식, 매주 정리")
