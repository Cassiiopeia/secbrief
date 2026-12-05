# -*- coding: utf-8 -*-
"""앱 공개 API > 사이트 데이터 스냅숏: 출처 목록, 관심 기술 카탈로그, 주간 보안 브리핑 1편
사용: python3 -I site-src/fetch_site_data.py [--briefing-date YYYY-MM-DD]
결과: site-src/data/sources.json · catalog.json · briefing/{발행일}.json (발행일 = 기간 마지막 날)
브리핑에는 제목·출처·게시일·원문 링크·앱이 쓴 한 줄 요약만 담음 (기사 본문 없음)
"""

import argparse
import datetime
import json
import os
import sys
import urllib.parse
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import site_content as content  # noqa: E402

# 브리핑 기간 (발행일 포함 7일)
BRIEFING_PERIOD_DAYS = 7
# 묶음별 최대 건수 (악용 중, 긴급, 주목할 소식)
MAXIMUM_ITEMS_PER_GROUP = 8
# API 한 번에 받는 건수
API_PAGE_SIZE = 50
# 목록을 넘겨 볼 최대 횟수 (기간을 벗어나면 일찍 멈춤)
MAXIMUM_PAGE_COUNT = 6
REQUEST_TIMEOUT_SECONDS = 20
# 브리핑에 남기는 기사 필드
KEPT_ARTICLE_FIELDS = ["id", "kind", "topic", "title", "translatedTitle", "originalUrl", "publisherName", "publishedAt",
                       "cveId", "cvssScore", "isKev", "isUrgent", "oneLine", "subjectName", "isWithdrawn"]


def fetch_json(path, query=None):
    """GET {API}/{path}?query > data"""
    url = f"{content.PUBLIC_API_BASE_URL}/{path}"
    if query:
        url += "?" + urllib.parse.urlencode(query, doseq=True)
    request = urllib.request.Request(url, headers={"User-Agent": "secbrief-site-builder"})
    with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
        return json.load(response)["data"]


def to_utc_datetime(iso_text):
    return datetime.datetime.fromisoformat(iso_text.replace("Z", "+00:00"))


def fetch_articles_in_period(query, period_start, period_end):
    """조건에 맞는 기사 중 기간 안 게시분 (최신순 목록을 기간 밖이 나올 때까지 넘김)"""
    collected_articles, cursor = [], None
    for _ in range(MAXIMUM_PAGE_COUNT):
        page_query = dict(query, size=API_PAGE_SIZE)
        if cursor:
            page_query["cursor"] = cursor
        page = fetch_json("articles", page_query)
        for article in page["items"]:
            published_at = to_utc_datetime(article["publishedAt"])
            if period_start <= published_at < period_end and not article.get("isWithdrawn"):
                collected_articles.append({key: article.get(key) for key in KEPT_ARTICLE_FIELDS})
        cursor = page.get("nextCursor")
        is_past_period = page["items"] and to_utc_datetime(page["items"][-1]["publishedAt"]) < period_start
        if not cursor or is_past_period:
            break
    return collected_articles


def build_briefing(briefing_date):
    """발행일 기준 지난 7일 묶음: 악용 중(KEV) · 긴급 · 주목할 소식 · 주제 흐름 · 많이 나온 낱말"""
    kst = datetime.timezone(datetime.timedelta(hours=9))
    period_end = datetime.datetime.combine(briefing_date + datetime.timedelta(days=1), datetime.time(), kst)
    period_start = period_end - datetime.timedelta(days=BRIEFING_PERIOD_DAYS)

    exploited_articles = fetch_articles_in_period({"isKev": "true"}, period_start, period_end)
    urgent_articles = [article for article in fetch_articles_in_period({"isUrgent": "true"}, period_start, period_end)
                       if not article["isKev"]]
    notable_news = fetch_articles_in_period({"isNotable": "true", "kind": "NEWS"}, period_start, period_end)

    # 높은 CVSS 먼저 (점수 없는 항목은 뒤)
    urgent_articles.sort(key=lambda article: -(article.get("cvssScore") or 0))
    return {
        "briefingDate": briefing_date.isoformat(),
        "periodStart": period_start.date().isoformat(),
        "periodEnd": briefing_date.isoformat(),
        "generatedAt": datetime.datetime.now(kst).isoformat(timespec="minutes"),
        "exploitedCount": len(exploited_articles),
        "urgentCount": len(urgent_articles),
        "exploited": exploited_articles[:MAXIMUM_ITEMS_PER_GROUP],
        "urgent": urgent_articles[:MAXIMUM_ITEMS_PER_GROUP],
        "notableNews": notable_news[:MAXIMUM_ITEMS_PER_GROUP],
        "weeklyTrend": fetch_json("trends/weekly"),
        "trendingKeywords": fetch_json("keywords/trending", {"days": BRIEFING_PERIOD_DAYS, "size": 10})["keywords"],
    }


def build_catalog():
    """관심 기술 카탈로그 > 이름 목록·개수 (주제 이름표 포함)"""
    tags = fetch_json("catalog/tags")["tags"]
    names_by_kind = {}
    for tag in tags:
        names_by_kind.setdefault(tag["kind"], []).append({"code": tag["code"], "name": tag["name"]})
    return {"namesByKind": names_by_kind, "countByKind": {kind: len(names) for kind, names in names_by_kind.items()}}


def write_json(relative_path, value):
    path = os.path.join(content.DATA_DIRECTORY, relative_path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as file:
        json.dump(value, file, ensure_ascii=False, indent=1)
        file.write("\n")
    print(f"[site data] wrote {os.path.relpath(path)}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--briefing-date", help="브리핑 발행일 YYYY-MM-DD (기본: 오늘, KST)")
    parser.add_argument("--skip-briefing", action="store_true", help="출처·카탈로그만 갱신")
    arguments = parser.parse_args()

    write_json("sources.json", fetch_json("sources"))
    write_json("catalog.json", build_catalog())
    if not arguments.skip_briefing:
        kst_today = datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=9))).date()
        briefing_date = datetime.date.fromisoformat(arguments.briefing_date) if arguments.briefing_date else kst_today
        write_json(f"briefing/{briefing_date.isoformat()}.json", build_briefing(briefing_date))


if __name__ == "__main__":
    main()
