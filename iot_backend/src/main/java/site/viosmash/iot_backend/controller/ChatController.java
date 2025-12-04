package site.viosmash.iot_backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.iot_backend.model.Light;
import site.viosmash.iot_backend.repository.LightRepository;
import site.viosmash.iot_backend.service.GeminiService;

import java.time.*;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@RestController
@RequestMapping("/api/v1/chat")
@CrossOrigin(origins = "*")
public class ChatController {

    private final GeminiService geminiService;
    private final LightRepository lightRepository;
    private final LightController lightController;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public ChatController(GeminiService geminiService,
            LightRepository lightRepository,
            LightController lightController) {
        this.geminiService = geminiService;
        this.lightRepository = lightRepository;
        this.lightController = lightController;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        List<Light> lights = lightRepository.findAll();

        StringBuilder prompt = new StringBuilder();
        prompt.append("""
                Bạn là trợ lý điều khiển hệ thống đèn thông minh cho người dùng.
                Đây là danh sách các đèn hiện có (id, name, type, isOn, brightness):
                """);

        for (Light l : lights) {
            prompt.append(String.format(
                    "- id=%d, name=%s, type=%s, isOn=%s, brightness=%d%n",
                    l.getId(), l.getName(), l.getType(), l.getOn(), l.getBrightness()));
        }

        prompt.append(
                """

                        Người dùng vừa nhập câu lệnh điều khiển đèn (bằng tiếng Việt):
                        \"\"\"%s\"\"\"\n
                        Nhiệm vụ của bạn:
                        - Phân tích câu lệnh.
                        - Xác định hành động điều khiển đèn tương ứng.
                        - CHỈ trả về MỘT JSON DUY NHẤT, KHÔNG kèm theo bất kỳ chữ nào bên ngoài JSON.

                        JSON phải đúng cấu trúc (có thể bỏ qua các trường không cần thiết bằng cách để null):
                        {
                          "action": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE",
                          "lightId": <id của đèn hoặc null nếu không xác định>,
                          "brightness": <độ sáng 0-100 hoặc null nếu không dùng>,
                          "scheduleAction": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE" | null,
                          "scheduleDelaySeconds": <số giây chờ trước khi thực hiện scheduleAction, ví dụ 60 cho 1 phút, hoặc null nếu bạn dùng scheduleTime>,
                          "scheduleTime": "<thời điểm cụ thể để thực hiện scheduleAction, ví dụ '23:00' (giờ phút hôm nay) hoặc '2025-12-03T23:00:00+07:00'>",
                          "reply": "<câu trả lời ngắn gọn, thân thiện bằng tiếng Việt cho người dùng>"
                        }

                        Một số ví dụ:
                        - "Bật đèn phòng ngủ lên 80%" -> action=TURN_ON, lightId = id của đèn phòng ngủ, brightness=80, scheduleAction=null, scheduleDelaySeconds=null, scheduleTime=null.
                        - "Giảm độ sáng đèn phòng khách xuống 30%" -> action=SET_BRIGHTNESS, lightId tương ứng, brightness=30, scheduleAction=null.
                        - "Bật đèn, sau 1 phút nữa thì tắt" -> action=TURN_ON, scheduleAction=TURN_OFF, scheduleDelaySeconds=60, lightId là id của đèn cần điều khiển.
                        - "Bật đèn lúc 11 giờ đêm rồi tắt" -> action=TURN_ON, scheduleAction=TURN_OFF, scheduleTime="23:00" (hoặc một thời điểm cụ thể khác), lightId tương ứng.
                        - Nếu người dùng yêu cầu hẹn giờ theo mốc thời gian (ví dụ '11 giờ đêm'), hãy cố gắng tính ra một scheduleTime rõ ràng dưới dạng 'HH:mm' hoặc ISO, để backend có thể tự tính số giây chờ.

                        Hãy trả về JSON hợp lệ duy nhất.
                        """);

        prompt.append("\nCâu lệnh người dùng: \"")
                .append(request.getMessage())
                .append("\"");

        String raw = geminiService.getGeminiResponse(prompt.toString());
        log.info("Gemini raw response: {}", raw);

        String cleaned = sanitizeGeminiOutput(raw);
        log.info("Gemini cleaned response: {}", cleaned);

        String finalReply = cleaned;

        try {
            Command cmd = objectMapper.readValue(cleaned, Command.class);
            log.info("Parsed command from Gemini: {}", cmd);

            if (cmd.getAction() != null) {
                executeCommand(cmd);
            }

            if (cmd.getReply() != null && !cmd.getReply().isBlank()) {
                finalReply = cmd.getReply();
            }
        } catch (Exception e) {
            log.warn("Không parse được JSON từ Gemini, trả về text. Lỗi: {}", e.getMessage());
        }

        ChatResponse resp = new ChatResponse();
        resp.setAnswer(finalReply);
        return ResponseEntity.ok(resp);
    }

    private String sanitizeGeminiOutput(String raw) {
        if (raw == null)
            return "";
        String s = raw.trim();

        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n');
            if (firstNewline != -1 && firstNewline + 1 < s.length()) {
                s = s.substring(firstNewline + 1);
            }
            int lastFence = s.lastIndexOf("```");
            if (lastFence != -1) {
                s = s.substring(0, lastFence);
            }
        }
        return s.trim();
    }

    private void executeCommand(Command cmd) {
        try {
            String action = cmd.getAction();
            Integer lightId = cmd.getLightId();
            Integer brightness = cmd.getBrightness();
            String scheduleAction = cmd.getScheduleAction();
            Integer scheduleDelaySeconds = cmd.getScheduleDelaySeconds();
            String scheduleTime = cmd.getScheduleTime();

            if (lightId == null) {
                List<Light> allLights = lightRepository.findAll();
                if (allLights.size() == 1) {
                    lightId = allLights.get(0).getId();
                    log.info("Tự động chọn đèn duy nhất với id={}", lightId);
                } else {
                    log.warn("Command không có lightId và có {} đèn, không thể tự động chọn. Bỏ qua điều khiển đèn.",
                            allLights.size());
                    return;
                }
            }

            if (action != null && !"NONE".equalsIgnoreCase(action)) {
                if ("TURN_ON".equalsIgnoreCase(action)) {
                    int bri = brightness != null ? brightness : 80;
                    lightController.lightSwitch(true, bri, lightId);
                } else if ("TURN_OFF".equalsIgnoreCase(action)) {
                    int bri = brightness != null ? brightness : 0;
                    lightController.lightSwitch(false, bri, lightId);
                } else if ("SET_BRIGHTNESS".equalsIgnoreCase(action)) {
                    if (brightness == null) {
                        log.warn("SET_BRIGHTNESS nhưng không có brightness, bỏ qua.");
                    } else {
                        lightController.lightSwitch(true, brightness, lightId);
                    }
                } else {
                    log.info("Action không hỗ trợ: {}", action);
                }
            }

            if (scheduleAction != null && !"NONE".equalsIgnoreCase(scheduleAction)
                    && scheduleDelaySeconds == null && scheduleTime != null && !scheduleTime.isBlank()) {
                try {
                    ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
                    ZonedDateTime now = ZonedDateTime.now(zone);
                    ZonedDateTime targetTime;

                    if (scheduleTime.contains("T")) {
                        targetTime = ZonedDateTime.parse(scheduleTime);
                    } else {
                        LocalTime lt = LocalTime.parse(scheduleTime);
                        LocalDate today = now.toLocalDate();
                        targetTime = ZonedDateTime.of(today, lt, zone);
                        if (targetTime.isBefore(now)) {
                            targetTime = targetTime.plusDays(1);
                        }
                    }

                    long delaySeconds = Duration.between(now, targetTime).getSeconds();
                    if (delaySeconds > 0 && delaySeconds < Integer.MAX_VALUE) {
                        scheduleDelaySeconds = (int) delaySeconds;
                        log.info("Đã tính scheduleDelaySeconds={} từ scheduleTime='{}'", scheduleDelaySeconds,
                                scheduleTime);
                    } else {
                        log.warn("Giá trị delaySeconds không hợp lệ từ scheduleTime='{}': {}", scheduleTime,
                                delaySeconds);
                    }
                } catch (Exception ex) {
                    log.warn("Không parse được scheduleTime='{}': {}", scheduleTime, ex.getMessage());
                }
            }

            if (scheduleAction != null && !"NONE".equalsIgnoreCase(scheduleAction)
                    && scheduleDelaySeconds != null && scheduleDelaySeconds > 0) {
                final Integer scheduledLightId = lightId;
                final Integer scheduledBrightness = brightness;
                final String finalScheduleAction = scheduleAction;
                final Integer finalScheduleDelaySeconds = scheduleDelaySeconds;
                scheduler.schedule(() -> {
                    try {
                        log.info("Thực thi scheduleAction={} sau {} giây cho lightId={}",
                                finalScheduleAction, finalScheduleDelaySeconds, scheduledLightId);
                        if ("TURN_OFF".equalsIgnoreCase(finalScheduleAction)) {
                            lightController.lightSwitch(false, 0, scheduledLightId);
                        } else if ("TURN_ON".equalsIgnoreCase(finalScheduleAction)) {
                            int bri = (scheduledBrightness != null) ? scheduledBrightness : 80;
                            lightController.lightSwitch(true, bri, scheduledLightId);
                        } else if ("SET_BRIGHTNESS".equalsIgnoreCase(finalScheduleAction)
                                && scheduledBrightness != null) {
                            lightController.lightSwitch(true, scheduledBrightness, scheduledLightId);
                        } else {
                            log.info("ScheduleAction không hỗ trợ hoặc thiếu brightness: {}", finalScheduleAction);
                        }
                    } catch (Exception ex) {
                        log.error("Lỗi khi thực thi scheduleAction cho lightId={}", scheduledLightId, ex);
                    }
                }, finalScheduleDelaySeconds, TimeUnit.SECONDS);
                log.info("Đã lên lịch scheduleAction={} sau {} giây cho lightId={}",
                        finalScheduleAction, finalScheduleDelaySeconds, lightId);
            }
        } catch (Exception e) {
            log.error("Lỗi khi thực thi lệnh điều khiển đèn từ chatbot", e);
        }
    }

    @Data
    public static class ChatRequest {
        private String message;
    }

    @Data
    public static class ChatResponse {
        private String answer;
    }

    @Data
    public static class Command {
        private String action;
        private Integer lightId;
        private Integer brightness;
        private String scheduleAction;
        private Integer scheduleDelaySeconds;
        private String scheduleTime;
        private String reply;
    }
}


