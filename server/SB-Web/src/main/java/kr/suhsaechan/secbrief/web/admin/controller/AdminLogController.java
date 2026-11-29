package kr.suhsaechan.secbrief.web.admin.controller;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import kr.suhsaechan.secbrief.application.admin.log.AdminLogQueryService;
import kr.suhsaechan.secbrief.application.admin.log.LogDownloadResult;
import kr.suhsaechan.secbrief.application.admin.log.LogSearchCondition;
import kr.suhsaechan.secbrief.application.admin.log.LogSearchResult;
import kr.suhsaechan.secbrief.application.admin.log.LogSeverity;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.web.admin.support.AdminLogFilter;
import kr.suhsaechan.secbrief.web.admin.support.AdminLogFilter.QuickRange;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 관리자 로그 화면: 거른 로그 최신순(이전 기록 더 보기), 경고·오류 묶음 탭, 거른 범위 내려받기(.log·.gz, 관리자 기록)
 * 읽기는 모두 파일 스트리밍 + 상한 (AdminLogQueryService). 민감값은 가린 값만 보임
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AdminLogController {

    private static final String LOGS_PATH = "/admin/logs";
    private static final String LOGS_DOWNLOAD_PATH = "/admin/logs/download";
    private static final String LOGS_VIEW = "admin/logs";
    // tab 값 2개: entries 로그 보기(기본), errors 오류 묶음
    private static final String TAB_ENTRIES = "entries";
    private static final String TAB_ERRORS = "errors";
    // 내려받기 format 값: gz 압축, 그 외 .log
    private static final String FORMAT_GZIP = "gz";
    private static final String GZIP_CONTENT_TYPE = "application/gzip";
    private static final String TEXT_CONTENT_TYPE = "text/plain;charset=UTF-8";
    // 내려받기 파일 이름: secbrief-logs-{인스턴스|all}-{yyyyMMdd-HHmm}.log(.gz)
    private static final DateTimeFormatter FILE_NAME_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").withZone(ZoneId.of("Asia/Seoul"));

    private final AdminLogQueryService adminLogQueryService;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    @GetMapping(LOGS_PATH)
    public String showLogs(@RequestParam(name = "tab", required = false) String tab,
                           @RequestParam(name = "range", required = false) String range,
                           @RequestParam(name = "from", required = false) String from,
                           @RequestParam(name = "to", required = false) String to,
                           @RequestParam(name = "before", required = false) String before,
                           @RequestParam(name = "level", required = false) String level,
                           @RequestParam(name = "logger", required = false) String loggerKeyword,
                           @RequestParam(name = "requestId", required = false) String requestId,
                           @RequestParam(name = "keyword", required = false) String keyword,
                           @RequestParam(name = "instance", required = false) String instance, Model model) {
        boolean isErrorsTab = TAB_ERRORS.equals(tab);
        // 오류 묶음은 기본 24시간·WARN 이상, 로그 보기는 1시간·INFO 이상
        AdminLogFilter filter = AdminLogFilter.of(range, from, to, isErrorsTab ? null : before, level, loggerKeyword,
                requestId, keyword, adminLogQueryService.toKnownInstanceOrNull(instance),
                isErrorsTab ? QuickRange.ONE_DAY : QuickRange.ONE_HOUR, isErrorsTab ? LogSeverity.WARN : LogSeverity.INFO);
        LogSearchCondition condition = filter.toCondition(clock.instant());

        addFilterOptions(model, filter, isErrorsTab);
        if (isErrorsTab) {
            model.addAttribute("errorSummary", adminLogQueryService.summarizeErrors(condition));
        } else {
            LogSearchResult searchResult = adminLogQueryService.search(condition);
            model.addAttribute("searchResult", searchResult);
            model.addAttribute("olderEntriesHref", searchResult.hasOlderEntries()
                    ? filter.toUriBuilder(LOGS_PATH).queryParam("before", searchResult.oldestTimestamp().toEpochMilli())
                            .build().toUriString()
                    : null);
        }
        model.addAttribute("searchedFrom", condition.from());
        model.addAttribute("searchedTo", condition.to());
        return LOGS_VIEW;
    }

    /** 거른 범위 내려받기: 관리자 기록 먼저 > 응답에 바로 씀 (메모리에 모으지 않음) */
    @GetMapping(LOGS_DOWNLOAD_PATH)
    public void downloadLogs(@RequestParam(name = "format", required = false) String format,
                             @RequestParam(name = "range", required = false) String range,
                             @RequestParam(name = "from", required = false) String from,
                             @RequestParam(name = "to", required = false) String to,
                             @RequestParam(name = "level", required = false) String level,
                             @RequestParam(name = "logger", required = false) String loggerKeyword,
                             @RequestParam(name = "requestId", required = false) String requestId,
                             @RequestParam(name = "keyword", required = false) String keyword,
                             @RequestParam(name = "instance", required = false) String instance,
                             Principal principal, HttpServletResponse response) throws IOException {
        boolean isGzip = FORMAT_GZIP.equals(format);
        AdminLogFilter filter = AdminLogFilter.of(range, from, to, null, level, loggerKeyword, requestId, keyword,
                adminLogQueryService.toKnownInstanceOrNull(instance), QuickRange.ONE_HOUR, LogSeverity.INFO);
        Instant now = clock.instant();
        LogSearchCondition condition = filter.toCondition(now);
        // 내려받기 시도를 먼저 남김 (쓰는 중 끊겨도 기록, 건수는 아래 로그)
        adminAuditService.record(principal.getName(), AdminAuditAction.LOG_DOWNLOAD,
                filter.instance() == null ? "all" : filter.instance(), filter.toAuditDetail(condition, isGzip));

        response.setContentType(isGzip ? GZIP_CONTENT_TYPE : TEXT_CONTENT_TYPE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(toDownloadFileName(filter, now, isGzip)).build().toString());
        LogDownloadResult downloadResult = adminLogQueryService.writeDownload(condition, response.getOutputStream(), isGzip);
        log.info("[admin log] downloaded : admin={}, entries={}, truncated={}, gzip={}", principal.getName(),
                downloadResult.writtenEntryCount(), downloadResult.isTruncated(), isGzip);
    }

    private void addFilterOptions(Model model, AdminLogFilter filter, boolean isErrorsTab) {
        model.addAttribute("filter", filter);
        model.addAttribute("isErrorsTab", isErrorsTab);
        model.addAttribute("quickRanges", QuickRange.values());
        model.addAttribute("severities", LogSeverity.values());
        model.addAttribute("instanceNames", adminLogQueryService.findInstanceNames());
        model.addAttribute("currentInstance", adminLogQueryService.currentInstance());
        model.addAttribute("entriesTabHref", filter.toUriBuilder(LOGS_PATH).queryParam("tab", TAB_ENTRIES).build().toUriString());
        model.addAttribute("errorsTabHref", filter.toUriBuilder(LOGS_PATH).queryParam("tab", TAB_ERRORS).build().toUriString());
        model.addAttribute("downloadLogHref", filter.toUriBuilder(LOGS_DOWNLOAD_PATH).build().toUriString());
        model.addAttribute("downloadGzipHref", filter.toUriBuilder(LOGS_DOWNLOAD_PATH)
                .queryParam("format", FORMAT_GZIP).build().toUriString());
        model.addAttribute("pageSize", AdminLogQueryService.PAGE_SIZE);
        model.addAttribute("maximumDownloadEntryCount", AdminLogQueryService.MAXIMUM_DOWNLOAD_ENTRY_COUNT);
        model.addAttribute("logsPath", LOGS_PATH);
        model.addAttribute("tabValue", isErrorsTab ? TAB_ERRORS : TAB_ENTRIES);
    }

    private static String toDownloadFileName(AdminLogFilter filter, Instant now, boolean isGzip) {
        return "secbrief-logs-" + (filter.instance() == null ? "all" : filter.instance()) + "-"
                + FILE_NAME_TIME_FORMATTER.format(now) + (isGzip ? ".log.gz" : ".log");
    }
}
