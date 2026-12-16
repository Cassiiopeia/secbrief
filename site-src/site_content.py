# -*- coding: utf-8 -*-
"""소개 사이트 공통 원본: 주소, 스토어, 사업자 정보, 검색엔진 확인, app-ads.txt, 페이지 경로
문구 원본: site-src/copy/*.json · 주간 브리핑 데이터: site-src/data/ (fetch_site_data.py 가 채움)
"""

import json
import os

SOURCE_DIRECTORY = os.path.dirname(os.path.abspath(__file__))
COPY_DIRECTORY = os.path.join(SOURCE_DIRECTORY, "copy")
DATA_DIRECTORY = os.path.join(SOURCE_DIRECTORY, "data")
ASSET_SOURCE_DIRECTORY = os.path.join(SOURCE_DIRECTORY, "assets")
# 생성 결과: 레포 site/ (GitHub Pages 와 시놀로지가 같은 파일을 서빙)
OUTPUT_DIRECTORY = os.path.join(SOURCE_DIRECTORY, "..", "site")

# 대표 주소 (canonical·sitemap·OG 는 늘 이 주소, github.io 사본도 이 주소를 가리킴)
SITE_URL = "https://secbrief.suhsaechan.kr/"
SITE_NAME = "시큐브리프"
SITE_ALTERNATE_NAMES = ["SecBrief", "시큐 브리프", "secbrief"]
# 앱 공개 API (주간 브리핑·출처 목록 데이터)
PUBLIC_API_BASE_URL = "https://api.secbrief.suhsaechan.kr/api/v1"

# 스토어
APP_STORE_APP_ID = "6837211510"
APP_STORE_URL = f"https://apps.apple.com/kr/app/id{APP_STORE_APP_ID}"
PLAY_PACKAGE_NAME = "kr.suhsaechan.secbrief"
PLAY_STORE_URL = f"https://play.google.com/store/apps/details?id={PLAY_PACKAGE_NAME}&hl=ko"
# Play 공개 출시 여부: True 면 Play 버튼·JSON-LD 노출, False 면 '출시 준비 중' 표시 (2026-12-16 한국 공개 0.21.0 확인, #59)
IS_PLAY_STORE_PUBLIC = True

CONTACT_EMAIL = "chan4760@gmail.com"
GITHUB_ISSUES_URL = "https://github.com/Cassiiopeia/secbrief/issues"
DEVELOPER_NAME = "서새찬"
# 사업자 정보 (바닥글, 이어폰위치알림·이룸·passQL 사이트와 같은 값) — 전자상거래법 표시 사항
BUSINESS_NAME = "콜리랩(KOLLYLAB)"
BUSINESS_REPRESENTATIVE = "서새찬"
BUSINESS_REGISTRATION_NUMBER = "331-37-01670"
MAIL_ORDER_REGISTRATION_NUMBER = "제2026-서울강남-06142호"
BUSINESS_CONTACT_EMAIL = "chan4760@naver.com"

# AdMob 앱 인증용 app-ads.txt 내용: 빈 값이면 파일을 만들지 않음 (게시자 = chancamera123 AdMob, #231)
# 형식: "google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0\n"
APP_ADS_TEXT = "google.com, pub-2025665624324395, DIRECT, f08c47fec0942fa0\n"

# 검색엔진 소유 확인 메타 값: 빈 값이면 태그를 넣지 않음 (파일 방식은 site-src/site_verification/ 에 두면 루트로 복사)
GOOGLE_SITE_VERIFICATION = ""
NAVER_SITE_VERIFICATION = ""

# 디자인·연출 파일 버전 (site.css·site.js 를 바꾸면 올림 > 브라우저 캐시 갱신)
ASSET_VERSION = "1"


def relative_root(page_path):
    """페이지 경로 > 사이트 루트까지 상대 경로 ('' > '', 'features/x/' > '../../')"""
    return "../" * page_path.count("/")


def absolute_url(page_path):
    return SITE_URL + page_path


def load_copy(name):
    with open(os.path.join(COPY_DIRECTORY, f"{name}.json"), encoding="utf-8") as file:
        return json.load(file)


def load_data(name, default=None):
    """data/{name}.json (없으면 default)"""
    path = os.path.join(DATA_DIRECTORY, f"{name}.json")
    if not os.path.exists(path):
        return default
    with open(path, encoding="utf-8") as file:
        return json.load(file)
