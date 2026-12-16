package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/** 只向部署者配置的 HTTPS 服务发送文本；不跟随重定向，不记录密钥或正文。 */
@Component
public class AssistantModelClient {
    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger(AssistantModelClient.class);
    private final ObjectMapper json;
    private final String key, model;
    private final URI endpoint;
    private final HttpClient client =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(8))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();

    public AssistantModelClient(
            ObjectMapper json,
            @Value("${app.assistant.api-key:}") String key,
            @Value("${app.assistant.base-url:https://api.deepseek.com}") String base,
            @Value("${app.assistant.model:deepseek-v4-pro}") String model) {
        this.json = json;
        this.key = key;
        this.model = model;
        endpoint = URI.create(base.replaceAll("/+$", "") + "/chat/completions");
        if (!"https".equals(endpoint.getScheme())
                || endpoint.getHost() == null
                || endpoint.getUserInfo() != null
                || endpoint.getQuery() != null
                || endpoint.getFragment() != null)
            throw new IllegalArgumentException("AI 服务必须使用没有凭据、查询参数和片段的 HTTPS 地址");
    }

    public boolean configured() {
        return !key.isBlank();
    }

    public String model() {
        return model;
    }

    public String generate(String system, String context) {
        if (!configured())
            throw new BusinessException(
                    503, "AI_NOT_CONFIGURED", "小一还没有连接模型服务，请联系部署者完成配置。其他策展功能可正常使用。");
        var body =
                Map.of(
                        "model",
                        model,
                        "stream",
                        false,
                        "max_tokens",
                        2200,
                        "thinking",
                        Map.of("type", "disabled"),
                        "response_format",
                        Map.of("type", "json_object"),
                        "messages",
                        List.of(
                                Map.of("role", "system", "content", system),
                                Map.of("role", "user", "content", context)));
        var choice = exchange(body, 65);
        if (!"stop".equals(choice.path("finish_reason").asText())) {
            LOG.warn("assistant response rejected reason=unfinished");
            throw invalid();
        }
        String text = choice.path("message").path("content").asText();
        if (text.isBlank() || text.length() > 18000) throw invalid();
        return text;
    }

    // 与草稿共享受信任的 HTTPS 端点。每轮仅发送已注册的函数描述。
    public com.fasterxml.jackson.databind.JsonNode turn(
            List<Map<String, Object>> messages, List<Map<String, Object>> tools, int seconds) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("stream", false);
        body.put("thinking", Map.of("type", "disabled"));
        body.put("temperature", 0.2);
        body.put("max_tokens", 560);
        body.put("messages", messages);
        if (!tools.isEmpty()) body.put("tools", tools);
        var choice = exchange(body, seconds);
        if (!Set.of("stop", "tool_calls").contains(choice.path("finish_reason").asText()))
            throw invalid();
        return choice.path("message");
    }

    private com.fasterxml.jackson.databind.JsonNode exchange(Object body, int seconds) {
        try {
            var request =
                    HttpRequest.newBuilder(endpoint)
                            .timeout(Duration.ofSeconds(seconds))
                            .header("Authorization", "Bearer " + key)
                            .header("Content-Type", "application/json")
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            json.writeValueAsString(body)))
                            .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                String code = response.statusCode() == 429 ? "AI_RATE_LIMIT" : "AI_UNAVAILABLE";
                throw new BusinessException(503, code, "模型服务暂时无法完成请求，请稍后重试或由部署者检查额度与配置。");
            }
            if (response.body().length() > 200000) throw invalid();
            var choice = json.readTree(response.body()).path("choices").path(0);
            return choice;
        } catch (HttpTimeoutException e) {
            throw new BusinessException(504, "AI_TIMEOUT", "小一这次准备得有些久，请稍后重试。");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(503, "AI_INTERRUPTED", "生成已中断，请稍后重试。");
        } catch (IOException e) {
            throw new BusinessException(503, "AI_UNAVAILABLE", "暂时无法连接模型服务，请稍后重试。");
        }
    }

    static BusinessException invalid() {
        return new BusinessException(502, "AI_INVALID_RESPONSE", "这份草稿不完整，暂时不能采用，请重新生成。");
    }
}
