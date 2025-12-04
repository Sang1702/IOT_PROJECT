package site.viosmash.iot_backend.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.iot_backend.model.Light;
import site.viosmash.iot_backend.mqtt.MqttPublisher;
import site.viosmash.iot_backend.repository.LightRepository;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/lights")
@CrossOrigin(origins = "*")
public class LightController {

    private final LightRepository lightRepository;
    private final MqttPublisher mqttPublisher;

    public LightController(LightRepository lightRepository, MqttPublisher mqttPublisher) {
        this.lightRepository = lightRepository;
        this.mqttPublisher = mqttPublisher;
    }

    /**
     * Lấy danh sách tất cả đèn
     */
    @GetMapping("/list")
    public ResponseEntity<List<Light>> getAllLights() {
        List<Light> lights = lightRepository.findAll();
        return ResponseEntity.ok(lights);
    }

    /**
     * Lấy thông tin một đèn theo ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getLightById(@PathVariable int id) {
        Light light = lightRepository.findById(id).orElse(null);
        if (light == null) {
            return ResponseEntity.status(404).body(
                    java.util.Map.of("error", "Light not found", "id", id));
        }
        return ResponseEntity.ok(light);
    }


    /**
     * Cập nhật trạng thái đèn (bật/tắt và độ sáng)
     */
    @GetMapping
    public ResponseEntity<?> lightSwitch(@RequestParam("isOn") Boolean isOn,
            @RequestParam("brightness") int brightness,
            @RequestParam("id") int lightId) {
        try {
            Light light = this.lightRepository.findById(lightId)
                    .orElse(null);

            if (light == null) {
                log.warn("Light with id {} not found", lightId);
                return ResponseEntity.status(404).body(
                        java.util.Map.of("error", "Light not found", "id", lightId));
            }

            light.setBrightness(brightness);
            light.setOn(isOn);

            this.lightRepository.save(light);

            // Gửi lệnh MQTT đến thiết bị IoT
            try {
                String cmdTopic = "phu/iot/led/cmd";

                // Giao thức đơn giản:
                // - Nếu tắt đèn -> gửi "OFF"
                // - Nếu bật đèn -> gửi "B{brightness}" (ví dụ: B80 nghĩa là 80%)
                String cmdMessage;
                if (!light.getOn()) {
                    cmdMessage = "OFF";
                } else {
                    cmdMessage = "B" + light.getBrightness(); // ví dụ: B50
                }

                boolean published = mqttPublisher.publish(cmdTopic, cmdMessage);
                if (published) {
                    log.info("Published MQTT command to topic '{}': {}", cmdTopic, cmdMessage);
                } else {
                    log.warn("Failed to publish MQTT command. MQTT client may not be connected.");
                }
            } catch (Exception e) {
                log.error("Failed to publish MQTT message for light {}", lightId, e);
            }

            return ResponseEntity.ok(light);
        } catch (Exception e) {
            log.error("Error updating light {}", lightId, e);
            return ResponseEntity.status(500).body(
                    java.util.Map.of("error", "Internal server error", "message", e.getMessage()));
        }
    }

}


