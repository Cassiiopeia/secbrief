"""
주간 KEV 카드 정의 생성: 공개 API(최근 7일 CISA KEV) > data/weekly-kev-{날짜}.json + 글에 붙일 공유 링크 목록
카드에는 앱이 이미 보여 주는 값(CVE, 제품, 한국어 제목, 한 줄 결론)만 씀. 숫자·버전을 새로 만들지 않음

사용:
  python3 docs/marketing/cards/build_weekly_kev_card.py
  python3 docs/marketing/cards/render_cards.py --cards docs/marketing/cards/data/weekly-kev-2026-12-01.json
"""

import json
import re
import sys
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

CARDS_DIRECTORY = Path(__file__).resolve().parent
DATA_DIRECTORY = CARDS_DIRECTORY / "data"
# 서버 share-link.public-base-url 과 같은 주소 (server/SB-Web application.yml)
API_BASE_URL = "https://api.secbrief.suhsaechan.kr"
KEV_SOURCE_CODE = "CISA_KEV"
LOOKBACK_DAYS = 7
MAXIMUM_CARD_ROWS = 5
REQUEST_TIMEOUT_SECONDS = 20
# 번역 제목 앞 "CVE-2026-1234: " 접두어 (행 위 코드 칸과 겹침)
CVE_PREFIX_PATTERN = re.compile(r"^CVE-\d{4}-\d+:\s*")


def fetch_recent_kev_articles(now: datetime) -> list:
    """최근 7일 수집된 KEV 기사 목록 (최신순)"""
    query = urllib.parse.urlencode({
        "sourceCode": KEV_SOURCE_CODE,
        "size": 50,
        "collectedSince": (now - timedelta(days=LOOKBACK_DAYS)).strftime("%Y-%m-%dT%H:%M:%SZ"),
    })
    request = urllib.request.Request(f"{API_BASE_URL}/api/v1/articles?{query}", headers={"User-Agent": "secbrief-marketing-card"})
    with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
        return json.load(response)["data"]["items"]


def to_card_row(article: dict) -> dict:
    """기사 > 카드 행 (코드: CVE, 제목: 한국어 제목, 줄: 한 줄 결론)"""
    korean_title = CVE_PREFIX_PATTERN.sub("", article.get("translatedTitle") or article["title"])
    return {"code": article.get("cveId") or "", "title": korean_title, "line": article.get("oneLine") or ""}


def build_weekly_card(articles: list, now: datetime) -> dict:
    start_date = (now - timedelta(days=LOOKBACK_DAYS)).strftime("%m.%d")
    end_date = now.strftime("%m.%d")
    hidden_count = max(0, len(articles) - MAXIMUM_CARD_ROWS)
    return {
        "id": f"weekly-kev-{now:%Y-%m-%d}",
        "layout": "list",
        "theme": "light",
        "width": 1080,
        "height": 1350,
        "background": "square-light.png",
        "textWidthPercent": 86,
        "eyebrow": f"이번 주 악용 중인 취약점 {start_date}~{end_date}",
        "headline": f"CISA KEV에\n{len(articles)}건이 새로 올라왔어요",
        "headlineSize": 68,
        "rows": [to_card_row(article) for article in articles[:MAXIMUM_CARD_ROWS]],
        "more": f"외 {hidden_count}건은 앱에서 볼 수 있어요" if hidden_count else "",
        "footer": "출처 CISA KEV · 원문 링크는 앱에",
    }


def main() -> None:
    now = datetime.now(timezone.utc)
    articles = fetch_recent_kev_articles(now)
    if not articles:
        sys.exit("[weekly kev] no KEV article in last 7 days : skip card")

    card = build_weekly_card(articles, now)
    DATA_DIRECTORY.mkdir(parents=True, exist_ok=True)
    card_path = DATA_DIRECTORY / f"{card['id']}.json"
    card_path.write_text(json.dumps({"cards": [card]}, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"[weekly kev] {len(articles)} articles > {card_path}")

    # 게시글 본문용: 행마다 앱 공유 링크 (/a/{id}, 미리보기·앱 열기 페이지)
    for article in articles[:MAXIMUM_CARD_ROWS]:
        print(f"- {article.get('cveId')} {to_card_row(article)['title']} {API_BASE_URL}/a/{article['id']}")


if __name__ == "__main__":
    main()
