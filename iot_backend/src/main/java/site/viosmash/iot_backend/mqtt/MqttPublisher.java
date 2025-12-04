package site.viosmash.iot_backend.mqtt;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class MqttPublisher {

    private final MqttClient mqttClient;

    @Autowired(required = false)
    public MqttPublisher(MqttClient mqttClient) {
        this.mqttClient = mqttClient;
    }

    /**
     * Publish MQTT message
     *
     * @return true if published successfully, false otherwise
     */
    public boolean publish(String topic, String payload) {
        try {
            if (mqttClient == null) {
                log.warn("MQTT client is null. Cannot publish message to topic '{}'", topic);
                return false;
            }

            if (!mqttClient.isConnected()) {
                log.warn("MQTT client is not connected. Cannot publish message to topic '{}'", topic);
                // Thử reconnect một lần
                try {
                    MqttConnectOptions connOpts = new MqttConnectOptions();
                    connOpts.setCleanSession(true);
                    connOpts.setConnectionTimeout(5);
                    mqttClient.connect(connOpts);
                    log.info("MQTT client reconnected successfully");
                } catch (MqttException e) {
                    log.warn("Failed to reconnect MQTT client: {}", e.getMessage());
                    return false;
                }
            }

            MqttMessage message = new MqttMessage(payload.getBytes());
            message.setQos(1);
            message.setRetained(false);
            mqttClient.publish(topic, message);
            log.info("Published MQTT message to topic '{}': {}", topic, payload);
            return true;
        } catch (MqttException e) {
            log.error("Failed to publish MQTT message to topic '{}': {}", topic, e.getMessage(), e);
            return false;
        } catch (Exception e) {
            log.error("Unexpected error while publishing MQTT message: {}", e.getMessage(), e);
            return false;
        }
    }
}


