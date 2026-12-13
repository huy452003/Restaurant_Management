package com.app.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.logging.models.LogContext;
import com.logging.services.LoggingService;

import lombok.RequiredArgsConstructor;

/**
 * Gửi email qua Brevo HTTP API (cổng 443).
 * Render free chặn outbound SMTP (25/465/587) nên không dùng được JavaMailSender trực tiếp.
 */
@Service
@RequiredArgsConstructor
public class EmailService {
    private static final String BREVO_ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final ObjectMapper objectMapper;
    private final LoggingService log;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Value("${app.mail.api-key:}")
    private String apiKey;

    @Value("${app.mail.from:}")
    private String fromEmail;

    @Value("${app.mail.from-name:Bistro Restaurant}")
    private String fromName;

    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private LogContext getLogContext(String methodName) {
        return LogContext.builder()
            .module("app")
            .className(this.getClass().getSimpleName())
            .methodName(methodName)
            .build();
    }

    @Async
    public void sendVerificationEmail(String toEmail, String verificationToken) {
        LogContext logContext = getLogContext("sendVerificationEmail");
        String verifyLink = frontendUrl + "/verify?token=" + verificationToken;

        String text =
            "Chào bạn,\n\n"
            + "Cảm ơn bạn đã đăng ký tài khoản tại Bistro Restaurant.\n\n"
            + "Vui lòng click vào link sau để xác thực tài khoản:\n"
            + verifyLink + "\n\n"
            + "Link có hiệu lực trong 24 giờ.\n"
            + "Nếu bạn không đăng ký, vui lòng bỏ qua email này.\n\n"
            + "Trân trọng,\nBistro Restaurant";

        send(toEmail, "Xác thực tài khoản - Bistro Restaurant", text, logContext);
    }

    private void send(String toEmail, String subject, String text, LogContext logContext) {
        if (apiKey == null || apiKey.isBlank() || fromEmail == null || fromEmail.isBlank()) {
            log.logError(
                "Cannot send email to " + toEmail
                + ": missing app.mail.api-key or app.mail.from configuration",
                null, logContext
            );
            return;
        }

        try {
            Map<String, Object> sender = new LinkedHashMap<>();
            sender.put("email", fromEmail);
            sender.put("name", fromName);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sender", sender);
            payload.put("to", List.of(Map.of("email", toEmail)));
            payload.put("subject", subject);
            payload.put("textContent", text);

            HttpRequest request = HttpRequest.newBuilder(URI.create(BREVO_ENDPOINT))
                .timeout(Duration.ofSeconds(20))
                .header("api-key", apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                    objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8
                ))
                .build();

            HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.logInfo("Verification email sent to " + toEmail, logContext);
            } else {
                log.logError(
                    "Failed to send email to " + toEmail
                    + " - Brevo responded " + response.statusCode() + ": " + response.body(),
                    null, logContext
                );
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.logError("Interrupted while sending email to " + toEmail, e, logContext);
        } catch (Exception e) {
            log.logError("Failed to send verification email to " + toEmail, e, logContext);
        }
    }
}
