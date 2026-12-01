"""
스토어 문구 글자 수 점검: 02-aso.md 의 `한 줄 후보`·코드 블록 > 글자 수 (공백 포함)
제한: 이름·부제 30, 프로모션 170, 키워드 100, Play 간단한 설명 80, 설명 4000
"""

import re
from pathlib import Path

ASO_DOCUMENT_PATH = Path(__file__).resolve().parent / "02-aso.md"
INLINE_CANDIDATE_PATTERN = re.compile(r"^- (?:\*\*)?[^`]*?(?:\*\*)?:?\s*`([^`]+)`")
FENCED_BLOCK_PATTERN = re.compile(r"```\n(.*?)\n```", re.DOTALL)


def main() -> None:
    document = ASO_DOCUMENT_PATH.read_text(encoding="utf-8")
    # 목록 줄의 `후보` (이름·부제·간단한 설명)
    for line in document.splitlines():
        match = INLINE_CANDIDATE_PATTERN.match(line)
        if match:
            print(f"{len(match.group(1)):>5}  {match.group(1)}")
    # 코드 블록 (프로모션·키워드·설명)
    for block in FENCED_BLOCK_PATTERN.findall(document):
        print(f"{len(block):>5}  [block] {block[:40].replace(chr(10), ' ')}...")


if __name__ == "__main__":
    main()
