package kr.suhsaechan.secbrief.web.share;

import jakarta.servlet.http.HttpServletResponse;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.context.request.WebRequest;

@Slf4j
@Controller
@RequiredArgsConstructor
class WeeklySecurityReportController {
    private static final CacheControl IMAGE_CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final WeeklySecurityReportQuery query;
    private final ShareLinkProperties links;
    private final WeeklySecurityReportImage image;
    private final ShareOgImageProvider fallbackImage;
    private final SharePageBrandColors sharePageBrandColors;

    @GetMapping(SharePaths.WEEKLY_REPORT_API)
    @ResponseBody
    public ApiResponse<Report> currentReport() {
        return ApiResponse.of(toReport(query.currentWeekStart()));
    }

    @GetMapping(SharePaths.WEEKLY_REPORT)
    public String page(@PathVariable String weekStart, Model model, HttpServletResponse response) {
        // 색은 브랜드 변수만 씀 (찾지 못한 주차 화면도 같은 색)
        model.addAttribute("brandCssVariables", sharePageBrandColors.getCssVariables());
        Optional<LocalDate> date = parseWeekStart(weekStart);
        if (date.isPresent()) {
            model.addAttribute("report", toReport(date.get()));
        } else {
            response.setStatus(HttpStatus.NOT_FOUND.value());
        }
        return "share/weekly-security-report";
    }

    @GetMapping(SharePaths.WEEKLY_REPORT_IMAGE)
    @ResponseBody
    public ResponseEntity<byte[]> image(@PathVariable String weekStart, WebRequest request) {
        Optional<LocalDate> date = parseWeekStart(weekStart);
        if (date.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Report report = toReport(date.get());
        String entityTag = image.entityTag(report);
        if (request.checkNotModified(entityTag)) {
            return null;
        }
        try {
            return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(IMAGE_CACHE)
                    .eTag(entityTag).body(image.render(report));
        } catch (RuntimeException exception) {
            log.warn("[weekly security report] image generation failed : {}", exception.toString());
            return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore())
                    .body(fallbackImage.getDefaultImage());
        }
    }

    private Optional<LocalDate> parseWeekStart(String value) {
        if (value.length() != 10) {
            return Optional.empty();
        }
        try {
            LocalDate date = LocalDate.parse(value);
            return date.getDayOfWeek() == DayOfWeek.MONDAY && !date.isAfter(query.currentWeekStart())
                    ? Optional.of(date) : Optional.empty();
        } catch (DateTimeParseException exception) {
            return Optional.empty();
        }
    }

    private Report toReport(LocalDate weekStart) {
        String shareUrl = links.toPublicUrl(SharePaths.WEEKLY_REPORT_PREFIX + weekStart);
        return new Report(weekStart, weekStart.plusDays(6), shareUrl,
                shareUrl + SharePaths.ARTICLE_OG_IMAGE_SUFFIX, query.findEntries(weekStart));
    }

    record Report(LocalDate weekStart, LocalDate weekEnd, String shareUrl, String imageUrl,
                  List<WeeklySecurityReportQuery.Entry> entries) {
    }
}
