package com.isles.auth.controller;

import com.isles.auth.service.AccountDataService;
import com.isles.common.ratelimit.RateLimit;
import com.isles.common.ratelimit.RateLimitPolicy;
import com.isles.common.security.CurrentUserProvider;
import com.isles.media.security.MediaViewerResolver;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class AccountDataController {
    private final CurrentUserProvider current;
    private final AccountDataService accounts;

    @Value("${app.auth.cookie-secure:false}")
    private boolean secure;

    public record Confirmation(@NotBlank @Size(max = 64) String password) {
    }

    @PostMapping("/export")
    @RateLimit(RateLimitPolicy.ACCOUNT_CONFIRM)
    public void export(@Valid @RequestBody Confirmation request, HttpServletResponse response) throws IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType("application/x-ndjson;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=isles.ndjson");
        try {
            accounts.export(current.requireUserId(), request.password(),
                    new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8));
        } catch (RuntimeException ex) {
            if (!response.isCommitted()) {
                response.setContentType(null);
                response.setHeader(HttpHeaders.CONTENT_DISPOSITION, null);
            }
            throw ex;
        }
    }

    @PostMapping("/close")
    @RateLimit(RateLimitPolicy.ACCOUNT_CONFIRM)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@Valid @RequestBody Confirmation request, HttpServletResponse response) {
        accounts.close(current.requireUserId(), request.password());
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("refresh_token", "")
                .httpOnly(true).secure(secure).sameSite("Lax").path("/api/v1/auth").maxAge(0).build().toString());
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(MediaViewerResolver.MEDIA_COOKIE, "")
                .httpOnly(true).secure(secure).sameSite("Lax").path("/uploads").maxAge(0).build().toString());
    }
}
