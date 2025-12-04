package site.viosmash.iot_backend.mqtt;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import site.viosmash.iot_backend.model.Light;
import site.viosmash.iot_backend.repository.LightRepository;

@Slf4j
@Service
public class MqttSubscriber implements MqttCallback {

    private final MqttClient mqttClient;
    private final LightRepository lightRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final int DEVICE_LIGHT_ID = 1;

    @Autowired(required = false)
    public MqttSubscriber(MqttClient mqttClient, LightRepository lightRepository) {
        this.mqttClient = mqttClient;
        this.lightRepository = lightRepository;
    }

    @PostConstruct
    public void init() throws Exception {
        if (mqttClient == null) {
            log.warn("MQTT client is null. Cannot subscribe to topics.");
            return;
        }

        if (mqttClient.isConnected()) {
            mqttClient.setCallback(this);
            mqttClient.subscribe("phu/iot/led");
            log.info("Subscribed to MQTT topic: phu/iot/led");
        } else {
            log.warn("MQTT client is not connected. Cannot subscribe to topics.");
        }
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.error("MQTT connection lost! Reason: {}", cause.getMessage(), cause);
        // TODO: Implement reconnection logic if needed
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        String payload = new String(message.getPayload());
        log.info("Received MQTT message from topic '{}': {}", topic, payload);

        try {
            JsonNode root = objectMapper.readTree(payload);
            int briRaw = root.path("bri").asInt(0); // 0–255
            boolean manualOn = root.path("manual_on").asBoolean(briRaw > 0);

            int brightnessPercent = Math.max(0,
                    Math.min(100, (int) Math.round(briRaw * 100.0 / 255.0)));

            lightRepository.findById(DEVICE_LIGHT_ID).ifPresent(light -> {
                Boolean oldOn = light.getOn();
                int oldBri = light.getBrightness();

                light.setOn(manualOn);
                light.setBrightness(brightnessPercent);
                lightRepository.save(light);

                log.info("Updated light {} from MQTT telemetry: isOn {} -> {}, bri {} -> {}",
                        DEVICE_LIGHT_ID, oldOn, manualOn, oldBri, brightnessPercent);
            });
        } catch (Exception e) {
            log.warn("Failed to parse MQTT telemetry payload: {}. Error: {}", payload, e.getMessage());
        }
    }

    @Override
    public void deliveryComplete(org.eclipse.paho.client.mqttv3.IMqttDeliveryToken token) {
        // Called when message delivery is complete
    }
}


