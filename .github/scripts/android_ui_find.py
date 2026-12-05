"""uiautomator dump 에서 화면 안의 노드를 찾아 가운데 좌표 출력 (#231)

사용: android_ui_find.py <dump.xml> <화면 너비> <화면 높이> (--equals | --contains) <글자> [<글자> ...]
text 또는 content-desc 가 맞는 노드 중 가장 아래 것의 "x y". 없거나 dump 를 못 읽으면 종료 코드 1
"""

import re
import sys
import xml.etree.ElementTree as ElementTree

# 앱이 한글 낱말 안에 넣는 보이지 않는 문자 (WORD JOINER, ZERO WIDTH SPACE: mobile sb-text.tsx)
INVISIBLE_CHARACTERS = ("⁠", "​")
BOUNDS_PATTERN = re.compile(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")


def to_visible_text(raw_text):
    for invisible_character in INVISIBLE_CHARACTERS:
        raw_text = raw_text.replace(invisible_character, "")
    return raw_text.strip()


def find_on_screen_centers(root, screen_width, screen_height, is_exact, wanted_texts):
    """맞는 노드 중 넓이가 있고 가운데가 화면 안인 것의 좌표 목록"""
    centers = []
    for node in root.iter("node"):
        node_texts = [to_visible_text(node.get(name, "")) for name in ("text", "content-desc")]
        is_matched = any(
            (wanted == node_text) if is_exact else (wanted.lower() in node_text.lower())
            for wanted in wanted_texts
            for node_text in node_texts
        )
        bounds = BOUNDS_PATTERN.fullmatch(node.get("bounds", ""))
        if not is_matched or bounds is None:
            continue
        left, top, right, bottom = (int(value) for value in bounds.groups())
        center_x, center_y = (left + right) // 2, (top + bottom) // 2
        if right > left and bottom > top and 0 <= center_x < screen_width and 0 <= center_y < screen_height:
            centers.append((center_x, center_y))
    return centers


def main(arguments):
    dump_path, screen_width, screen_height, match_mode, *wanted_texts = arguments
    try:
        root = ElementTree.parse(dump_path).getroot()
    except (OSError, ElementTree.ParseError):
        return 1
    centers = find_on_screen_centers(root, int(screen_width), int(screen_height), match_mode == "--equals", wanted_texts)
    if not centers:
        return 1
    center_x, center_y = max(centers, key=lambda center: center[1])
    print(center_x, center_y)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
