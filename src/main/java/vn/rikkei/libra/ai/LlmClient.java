package vn.rikkei.libra.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.rikkei.libra.common.BusinessException;

/**
 * Gọi API Chat Completions kiểu OpenAI. Chỉ trả về chuỗi choices[0].message.content.
 * Mọi lỗi mạng, quá thời gian, mã HTTP lỗi đổi thành 503 AI_UNAVAILABLE (không lộ khoá, không lộ stack trace).
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private static final long MAX_RETRY_AFTER_MS = 3_000;

    private final ObjectMapper om = new ObjectMapper();
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final HttpClient http;

    public LlmClient(@Value("${llm.base-url}") String baseUrl,
                     @Value("${llm.api-key}") String apiKey,
                     @Value("${llm.model}") String model,
                     @Value("${llm.timeout-seconds}") int timeoutSeconds) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.timeoutSeconds = timeoutSeconds;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
    }

    public String model() {
        return model;
    }

    /** Gửi một tin system và một tin user, trả nội dung trả lời của mô hình (có thể rỗng). */
    public String chat(String systemPrompt, String userPrompt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("temperature", 0.2);
        body.put("response_format", Map.of("type", "json_object"));
        body.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));

        HttpResponse<String> res = send(body);
        if (res.statusCode() == 429) {
            // Nâng cao 4.3.5 b: chờ theo Retry-After (tối đa 3 giây) rồi thử lại đúng một lần.
            sleepQuietly(retryAfterMs(res));
            res = send(body);
        }
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            log.warn("LLM trả mã HTTP {}", res.statusCode());
            throw unavailable();
        }
        try {
            JsonNode root = om.readTree(res.body());
            return root.path("choices").path(0).path("message").path("content").asText("");
        } catch (IOException e) {
            // Body 200 nhưng không phải JSON: coi như nội dung hỏng, để tầng trên hỏi lại / trả 502.
            return "";
        }
    }

    private HttpResponse<String> send(Map<String, Object> body) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(om.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            return http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException e) {
            // HttpTimeoutException, ConnectException... đều là IOException. Không log khoá, không log body.
            log.warn("Không gọi được LLM: {}", e.getClass().getSimpleName());
            throw unavailable();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        }
    }

    private long retryAfterMs(HttpResponse<String> res) {
        return res.headers().firstValue("Retry-After").map(v -> {
            try {
                return Math.min(MAX_RETRY_AFTER_MS, Math.max(0, (long) (Double.parseDouble(v.trim()) * 1000)));
            } catch (NumberFormatException e) {
                return 1_000L;
            }
        }).orElse(1_000L);
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static BusinessException unavailable() {
        return new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                "Dịch vụ AI tạm thời không phản hồi");
    }
}
