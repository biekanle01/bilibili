package com.example.backend.service.impl;

import com.example.backend.common.AvatarReviewStatus;
import com.example.backend.config.AvatarProperties;
import com.example.backend.service.AvatarReviewService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

/**
 * 可配置头像审核实现。
 *
 * <ul>
 *   <li>{@code manual}（默认）：返回 PENDING，等待管理员人工审核。</li>
 *   <li>{@code approve-all}：显式开启后自动通过，仅用于受控测试环境，禁止在生产默认启用。</li>
 *   <li>{@code http}：调用配置的外部审核服务，失败时一律降级为 PENDING，绝不默认通过。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigurableAvatarReviewService implements AvatarReviewService {

    private final AvatarProperties properties;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public ReviewOutcome review(String imageFormat, long fileSize, byte[] content) {
        String mode = properties.getReviewMode() == null
                ? "manual"
                : properties.getReviewMode().trim().toLowerCase(Locale.ROOT);
        return switch (mode) {
            case "approve-all" -> ReviewOutcome.approved("auto-approve 模式");
            case "http" -> reviewRemote(imageFormat, fileSize, content);
            default -> ReviewOutcome.pending("等待人工审核");
        };
    }

    private ReviewOutcome reviewRemote(String imageFormat, long fileSize, byte[] content) {
        String endpoint = properties.getReviewEndpoint();
        if (endpoint == null || endpoint.isBlank()) {
            log.warn("头像审核模式为 http，但未配置 app.avatar.review-endpoint，降级为待审核");
            return ReviewOutcome.pending("审核服务未配置");
        }
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "format", imageFormat,
                    "fileSize", fileSize,
                    "imageBase64", Base64.getEncoder().encodeToString(content)));
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(properties.getReviewTimeoutMs()))
                    .build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofMillis(properties.getReviewTimeoutMs()))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("头像审核服务返回非 2xx：status={}", response.statusCode());
                return ReviewOutcome.pending("审核服务暂时不可用");
            }
            JsonNode node = objectMapper.readTree(response.body());
            String status = node.path("status").asText("");
            String note = node.path("note").asText("");
            return switch (status.toUpperCase(Locale.ROOT)) {
                case "APPROVED" -> ReviewOutcome.approved(note);
                case "REJECTED" -> ReviewOutcome.rejected(note);
                default -> ReviewOutcome.pending(note.isBlank() ? "审核中" : note);
            };
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("头像审核请求被中断，降级为待审核");
            return ReviewOutcome.pending("审核服务暂时不可用");
        } catch (Exception exception) {
            // 审核服务不可用不等于审核通过
            log.warn("头像审核服务调用失败，降级为待审核：{}", exception.toString());
            return ReviewOutcome.pending("审核服务暂时不可用");
        }
    }
}
