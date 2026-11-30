package kr.suhsaechan.secbrief.web.admin.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 운영자 알림 서비스 워커 파일 (#167): /admin/js 아래 두되 관리자 화면 전체(/admin/)를 맡도록 Service-Worker-Allowed 를 붙임
 * 로그인 없이 열림 (/admin/js/** 정적 파일): 브라우저가 세션이 끝난 뒤에도 워커를 갱신할 수 있게
 */
@Controller
public class AdminOperatorAlertWorkerController {

    public static final String WORKER_PATH = "/admin/js/operator-alert-worker.js";
    private static final String WORKER_RESOURCE = "static/admin/js/operator-alert-worker.js";
    private static final String WORKER_SCOPE = "/admin/";
    private static final String SERVICE_WORKER_ALLOWED_HEADER = "Service-Worker-Allowed";

    @GetMapping(WORKER_PATH)
    public ResponseEntity<String> serveWorker() throws IOException {
        String workerScript = new ClassPathResource(WORKER_RESOURCE).getContentAsString(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/javascript;charset=UTF-8"))
                .header(SERVICE_WORKER_ALLOWED_HEADER, WORKER_SCOPE)
                .cacheControl(CacheControl.noCache())
                .body(workerScript);
    }
}
