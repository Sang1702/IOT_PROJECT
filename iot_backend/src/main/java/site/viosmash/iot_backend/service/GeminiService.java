package site.viosmash.iot_backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class GeminiService {

    @Value("${gemini.api.key}")
    private String apiKey;

    private static final String GEMINI_URL = "https://generativelanguage.googleapis.com/v1/models/gemini-2.5-flash:generateContent";

    private final RestTemplate restTemplate = new RestTemplate();

    public String getGeminiResponse(String prompt) {
        try {
            String url = GEMINI_URL + "?key=" + apiKey;

            Map<String, Object> body = Map.of(
                    "contents", List.of(
                            Map.of("parts", List.of(
                                    Map.of("text", prompt)))));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);

            if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
                log.warn("Gemini API trả về status: {}", resp.getStatusCode());
                return "Gemini API lỗi status: " + resp.getStatusCode();
            }

            Object candidatesObj = resp.getBody().get("candidates");
            if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) {
                return "Gemini không trả về câu trả lời.";
            }

            Object contentObj = ((Map<?, ?>) candidates.get(0)).get("content");
            if (!(contentObj instanceof Map<?, ?> content)) {
                return "Định dạng phản hồi từ Gemini không như mong đợi.";
            }

            Object partsObj = content.get("parts");
            if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) {
                return "Gemini không trả về phần nội dung nào.";
            }

            Object text = ((Map<?, ?>) parts.get(0)).get("text");
            return text != null ? text.toString() : "";
        } catch (Exception e) {
            log.error("Lỗi khi gọi Gemini API", e);
            return "Có lỗi khi gọi Gemini API: " + e.getMessage();
        }
    }
}


