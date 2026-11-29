package kr.suhsaechan.secbrief.web.share;

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

/**
 * 그림 글 줄바꿈: 낱말(띄어쓰기) 단위 > 한 낱말이 폭보다 길면 글자 단위, 최대 줄 수를 넘으면 마지막 줄 끝을 … 로
 */
final class ShareImageTextLayout {

    private static final String ELLIPSIS = "…";
    private static final String WORD_DELIMITER_PATTERN = "\\s+";

    private ShareImageTextLayout() {
    }

    /** 글 > 줄 목록 (maxLines 이하) */
    static List<String> toLines(String text, FontMetrics fontMetrics, int maxWidthPixels, int maxLines) {
        List<String> lines = toAllLines(text.strip(), fontMetrics, maxWidthPixels);
        if (lines.size() <= maxLines) {
            return lines;
        }
        List<String> visibleLines = new ArrayList<>(lines.subList(0, maxLines));
        visibleLines.set(maxLines - 1, toEllipsizedLine(visibleLines.get(maxLines - 1), fontMetrics, maxWidthPixels));
        return visibleLines;
    }

    /** 줄 수 셈 (글자 크기 고르기용) */
    static int countLines(String text, FontMetrics fontMetrics, int maxWidthPixels) {
        return toAllLines(text.strip(), fontMetrics, maxWidthPixels).size();
    }

    private static List<String> toAllLines(String text, FontMetrics fontMetrics, int maxWidthPixels) {
        List<String> lines = new ArrayList<>();
        StringBuilder currentLine = new StringBuilder();
        for (String word : text.split(WORD_DELIMITER_PATTERN)) {
            String candidate = currentLine.isEmpty() ? word : currentLine + " " + word;
            // 이어 붙여도 들어감
            if (fontMetrics.stringWidth(candidate) <= maxWidthPixels) {
                currentLine.setLength(0);
                currentLine.append(candidate);
                continue;
            }
            // 새 줄로 (낱말 하나가 폭보다 길면 글자 단위로 자름)
            if (!currentLine.isEmpty()) {
                lines.add(currentLine.toString());
                currentLine.setLength(0);
            }
            currentLine.append(appendBrokenWord(word, fontMetrics, maxWidthPixels, lines));
        }
        if (!currentLine.isEmpty()) {
            lines.add(currentLine.toString());
        }
        return lines;
    }

    // 긴 낱말을 폭에 맞춰 잘라 앞부분은 lines 에 넣고, 남은 끝부분을 돌려줌
    private static String appendBrokenWord(String word, FontMetrics fontMetrics, int maxWidthPixels, List<String> lines) {
        StringBuilder piece = new StringBuilder();
        for (int offset = 0; offset < word.length(); ) {
            int codePoint = word.codePointAt(offset);
            String character = new String(Character.toChars(codePoint));
            if (!piece.isEmpty() && fontMetrics.stringWidth(piece + character) > maxWidthPixels) {
                lines.add(piece.toString());
                piece.setLength(0);
            }
            piece.append(character);
            offset += Character.charCount(codePoint);
        }
        return piece.toString();
    }

    private static String toEllipsizedLine(String line, FontMetrics fontMetrics, int maxWidthPixels) {
        String trimmedLine = line;
        while (!trimmedLine.isEmpty() && fontMetrics.stringWidth(trimmedLine + ELLIPSIS) > maxWidthPixels) {
            trimmedLine = trimmedLine.substring(0, trimmedLine.offsetByCodePoints(trimmedLine.length(), -1));
        }
        return trimmedLine.stripTrailing() + ELLIPSIS;
    }
}
