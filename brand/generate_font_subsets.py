"""
앱 글꼴 서브셋 생성: brand/fonts/source 원본(OFL 1.1) > mobile/assets/fonts 서브셋 7개 + 라이선스 사본 (#133)
글자 범위: KS X 1001(완성형 한글 2,350자·기호) + 라틴(기본·확장 A) + 문장 부호·화살표·한글 자모·전각
범위 밖 글자(드문 한글 등)는 기기 기본 글꼴로 대체되어 보임
OFL 예약 글꼴 이름(Pretendard, D2Coding)은 수정본에 못 씀 > 이름표를 SecBriefSans·SecBriefMono 로 바꿈
PostScript 이름 = 파일 이름 (iOS 는 PostScript, Android·웹은 파일 이름으로 찾음: sbFontFamily 와 같아야 함)

실행: python3 brand/generate_font_subsets.py  (fontTools 필요: pip install fonttools)
"""
import os
import shutil

from fontTools import subset
from fontTools.ttLib import TTFont

BRAND_DIRECTORY = os.path.dirname(os.path.abspath(__file__))
SOURCE_DIRECTORY = os.path.join(BRAND_DIRECTORY, "fonts", "source")
OUTPUT_DIRECTORY = os.path.join(BRAND_DIRECTORY, "..", "mobile", "assets", "fonts")

# 원본 파일 > 서브셋 파일 (확장자 유지: ExtraBold 는 원본이 CFF .otf)
SUBSET_FILE_BY_SOURCE_FILE = {
    "Pretendard-Regular.ttf": "SecBriefSans-Regular.ttf",
    "Pretendard-Medium.ttf": "SecBriefSans-Medium.ttf",
    "Pretendard-SemiBold.ttf": "SecBriefSans-SemiBold.ttf",
    "Pretendard-Bold.ttf": "SecBriefSans-Bold.ttf",
    "Pretendard-ExtraBold.otf": "SecBriefSans-ExtraBold.otf",
    "D2Coding-Regular.ttf": "SecBriefMono-Regular.ttf",
    "D2Coding-Bold.ttf": "SecBriefMono-Bold.ttf",
}
# 예약 글꼴 이름 > 바꿀 이름 (이름표 모든 줄에 적용)
RENAMED_FAMILY_BY_RESERVED_NAME = {"Pretendard": "SecBriefSans", "D2Coding": "SecBriefMono"}
# 함께 내보낼 라이선스 (OFL 은 글꼴과 함께 배포해야 함)
LICENSE_FILES = ["Pretendard-OFL.txt", "D2Coding-OFL.txt"]
# 이름표 PostScript 이름 번호
POSTSCRIPT_NAME_ID = 6

# 글자 범위 (시작, 끝 포함): 라틴 기본·보충·확장 A, 문장 부호, 화살표, CJK 기호, 한글 자모, 전각
EXTRA_CODE_POINT_RANGES = [
    (0x0020, 0x007E),
    (0x00A0, 0x017F),
    (0x2000, 0x206F),
    (0x2190, 0x21FF),
    (0x3000, 0x303F),
    (0x3131, 0x318E),
    (0xFF01, 0xFF5E),
]


def to_ks_x_1001_characters() -> set[str]:
    """KS X 1001 전체 글자 (EUC-KR 두 바이트 영역을 풀어 얻음: 한글 2,350자 + 기호·한자)"""
    characters = set()
    for lead_byte in range(0xA1, 0xFF):
        for trail_byte in range(0xA1, 0xFF):
            try:
                characters.add(bytes([lead_byte, trail_byte]).decode("euc-kr"))
            except UnicodeDecodeError:
                continue
    return characters


def to_subset_code_points() -> list[int]:
    """서브셋에 남길 코드 포인트 (KS X 1001 + 추가 범위)"""
    code_points = {ord(character) for character in to_ks_x_1001_characters()}
    for start, end in EXTRA_CODE_POINT_RANGES:
        code_points.update(range(start, end + 1))
    return sorted(code_points)


def rename_reserved_family(font: TTFont, postscript_name: str) -> None:
    """이름표의 예약 글꼴 이름 > 바꿀 이름, PostScript 이름은 파일 이름으로 고정"""
    name_table = font["name"]
    for record in name_table.names:
        text = record.toUnicode()
        for reserved_name, renamed_family in RENAMED_FAMILY_BY_RESERVED_NAME.items():
            text = text.replace(reserved_name, renamed_family)
        record.string = text
    for record in name_table.names:
        if record.nameID == POSTSCRIPT_NAME_ID:
            record.string = postscript_name
    # CFF 글꼴은 CFF 표 안에도 이름이 있음
    if "CFF " in font:
        cff = font["CFF "].cff
        cff.fontNames = [postscript_name]


def write_subset(source_file: str, subset_file: str, code_points: list[int]) -> int:
    """원본 1개 > 서브셋 1개 저장, 저장한 크기(바이트) 반환"""
    font = TTFont(os.path.join(SOURCE_DIRECTORY, source_file))
    options = subset.Options()
    options.layout_features = ["*"]  # 자간·합자 유지
    options.name_IDs = ["*"]
    options.name_languages = ["*"]
    options.notdef_outline = True
    options.hinting = False  # 고해상도 화면 기준, 크기 절약
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=code_points)
    subsetter.subset(font)
    rename_reserved_family(font, os.path.splitext(subset_file)[0])
    output_path = os.path.join(OUTPUT_DIRECTORY, subset_file)
    font.save(output_path)
    return os.path.getsize(output_path)


def main() -> None:
    os.makedirs(OUTPUT_DIRECTORY, exist_ok=True)
    code_points = to_subset_code_points()
    source_total_bytes = 0
    subset_total_bytes = 0
    # 서브셋 생성
    for source_file, subset_file in SUBSET_FILE_BY_SOURCE_FILE.items():
        source_bytes = os.path.getsize(os.path.join(SOURCE_DIRECTORY, source_file))
        subset_bytes = write_subset(source_file, subset_file, code_points)
        source_total_bytes += source_bytes
        subset_total_bytes += subset_bytes
        print(f"[font subset] {source_file} {source_bytes // 1024}KB -> {subset_file} {subset_bytes // 1024}KB")
    # 라이선스 사본
    for license_file in LICENSE_FILES:
        shutil.copyfile(os.path.join(SOURCE_DIRECTORY, license_file), os.path.join(OUTPUT_DIRECTORY, license_file))
    print(f"[font subset] total {source_total_bytes // 1024}KB -> {subset_total_bytes // 1024}KB, code points {len(code_points)}")


if __name__ == "__main__":
    main()
