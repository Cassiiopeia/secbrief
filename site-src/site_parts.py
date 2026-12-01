# -*- coding: utf-8 -*-
"""여러 페이지가 함께 쓰는 조각: 폰 화면, 브리핑 소식 한 줄, 자주 묻는 질문, 날짜 표기"""

import datetime
from html import escape

# 앱 화면 캡처 크기 (assets/shots/*.webp, 1320x2868 원본의 절반 남짓)
SHOT_WIDTH_PIXELS = 600
SHOT_HEIGHT_PIXELS = 1304
PLUS_ICON = ('<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" '
             'stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>')
WEEKDAY_NAMES = ["월", "화", "수", "목", "금", "토", "일"]


def render_phone(root, shot_name, alt_text, extra_class="", is_lazy=True):
    """폰 테두리 + 앱 화면 캡처"""
    loading = 'loading="lazy" decoding="async"' if is_lazy else 'fetchpriority="high"'
    return (f'<div class="phone {extra_class}"><div class="phone-screen"><img src="{root}assets/shots/{shot_name}.webp" '
            f'width="{SHOT_WIDTH_PIXELS}" height="{SHOT_HEIGHT_PIXELS}" alt="{escape(alt_text)}" {loading}></div></div>')


def format_korean_date(iso_date):
    """2026-11-25 > 11월 25일(수)"""
    date = datetime.date.fromisoformat(iso_date[:10])
    return f"{date.month}월 {date.day}일({WEEKDAY_NAMES[date.weekday()]})"


def to_kst_date(iso_datetime):
    """API 게시 시각(UTC) > 한국 날짜 YYYY-MM-DD"""
    moment = datetime.datetime.fromisoformat(iso_datetime.replace("Z", "+00:00"))
    return (moment + datetime.timedelta(hours=9)).date().isoformat()


def render_briefing_item(item, is_compact=False):
    """소식 한 줄: 딱지(악용 중·CVSS) + 한국어 제목 + 앱이 쓴 한 줄 요약 + 출처·날짜 (제목이 원문 링크)"""
    title = item.get("translatedTitle") or item["title"]
    tags = []
    if item.get("isKev"):
        tags.append('<span class="tag tag-mint">악용 중</span>')
    if item.get("cvssScore"):
        tags.append(f'<span class="tag tag-line">CVSS {item["cvssScore"]:.1f}</span>')
    meta = f'{escape(item["publisherName"])} · {format_korean_date(to_kst_date(item["publishedAt"]))}'
    if item.get("cveId") and item["cveId"] not in title:
        meta += f' · {escape(item["cveId"])}'
    summary = "" if is_compact or not item.get("oneLine") else f'<p class="item-summary">{escape(item["oneLine"])}</p>'
    return (f'<article class="briefing-item{" is-compact" if is_compact else ""}">'
            f'<p class="item-meta">{"".join(tags)}<span>{meta}</span></p>'
            f'<h3><a href="{escape(item["originalUrl"])}" rel="noopener nofollow" target="_blank">{escape(title)}</a></h3>'
            f'{summary}</article>')


def render_faq_list(question_answer_pairs):
    return "".join(f'<details class="faq-item"><summary>{escape(question)}{PLUS_ICON}</summary><p>{escape(answer)}</p></details>'
                   for question, answer in question_answer_pairs)
