package site.viosmash.iot_backend.mqtt;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class MqttConfig {

    @Value("${mqtt.url}")
    private String mqttHost;

    @Bean
    public MqttClient mqttClient() {
        String broker = String.format("tcp://%s:1883", mqttHost);
        String clientId = "spring-client-" + System.currentTimeMillis(); // Unique client ID
        MemoryPersistence persistence = new MemoryPersistence();

        try {
            MqttClient client = new MqttClient(broker, clientId, persistence);
            log.info("MQTT client created for broker: {}", broker);

            // Thử connect, nhưng không throw exception nếu fail
            try {
                MqttConnectOptions connOpts = new MqttConnectOptions();
                connOpts.setCleanSession(true);
                connOpts.setConnectionTimeout(10);
                connOpts.setAutomaticReconnect(true); // Tự động reconnect nếu mất kết nối

                log.info("Attempting to connect to MQTT broker: {}", broker);
                client.connect(connOpts);
                log.info("Successfully connected to MQTT broker: {}", broker);
            } catch (MqttException me) {
                log.error("MQTT Connection Failed! Broker: {}", broker);
                log.error("Reason: {}, Message: {}", me.getReasonCode(), me.getMessage());
                if (me.getCause() != null) {
                    log.error("Cause: {}", me.getCause().toString());
                }
                log.warn("Application will continue without MQTT connection. MQTT features will be disabled.");
                // Vẫn return client, nhưng chưa connected
            }

            return client;

        } catch (MqttException me) {
            log.error("Failed to create MQTT client: {}", me.getMessage(), me);
            log.warn("Application will continue without MQTT. Returning null MQTT client.");
            // Không throw exception, app vẫn chạy được
            return null;
        }
    }
}


