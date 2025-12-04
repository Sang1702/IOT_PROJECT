# PHÂN TÍCH CHI TIẾT TOÀN BỘ DỰ ÁN IOT LIGHT CONTROL

## 📋 MỤC LỤC
1. [Tổng quan kiến trúc](#1-tổng-quan-kiến-trúc)
2. [Backend - Phân tích từng package](#2-backend---phân-tích-từng-package)
3. [Frontend - Phân tích từng component](#3-frontend---phân-tích-từng-component)
4. [Luồng chạy chi tiết các chức năng](#4-luồng-chạy-chi-tiết-các-chức-năng)
5. [Phân tích từng hàm cụ thể](#5-phân-tích-từng-hàm-cụ-thể)

---

## 1. TỔNG QUAN KIẾN TRÚC

### 1.1 Cấu trúc hệ thống
```
┌─────────────┐      HTTP/REST      ┌──────────────┐      MQTT      ┌─────────────┐
│   Frontend  │ ◄─────────────────► │   Backend    │ ◄───────────► │    ESP32    │
│   (React)   │                      │ (Spring Boot)│               │  (Arduino)  │
└─────────────┘                      └──────────────┘               └─────────────┘
                                             │                              │
                                             │ JDBC                         │
                                             ▼                              │
                                      ┌──────────────┐                     │
                                      │    MySQL     │                     │
                                      └──────────────┘                     │
                                             ▲                              │
                                             │ Telemetry JSON               │
                                             └──────────────────────────────┘
```

### 1.2 Các thành phần chính
- **Frontend**: React SPA với các component Dashboard, LightControl, Chatbot
- **Backend**: Spring Boot REST API + MQTT client
- **Database**: MySQL lưu trạng thái đèn
- **MQTT Broker**: Trung gian giao tiếp giữa Backend và ESP32
- **ESP32**: Thiết bị IoT điều khiển LED thực tế

---

## 2. BACKEND - PHÂN TÍCH TỪNG PACKAGE

### 2.1 Package: `site.viosmash.iot_backend`

#### `IotBackendApplication.java`
**Mục đích**: Entry point của Spring Boot application

**Hàm `main(String[] args)`**:
- **Chức năng**: Khởi động Spring Boot application
- **Luồng chạy**:
  1. Spring Boot scan tất cả package con (`controller`, `service`, `repository`, `config`, `mqtt`)
  2. Tự động tạo và inject các bean (@Service, @Repository, @Controller, @Bean)
  3. Khởi động embedded Tomcat server (mặc định port 8080)
  4. Load `application.properties` để cấu hình database, MQTT, Gemini API
- **Kết quả**: Server chạy và sẵn sàng nhận HTTP request

---

### 2.2 Package: `site.viosmash.iot_backend.model`

#### `Light.java` - Entity class
**Mục đích**: Đại diện cho một đèn trong database

**Các field**:
- `id` (int, @Id, @GeneratedValue): Primary key tự tăng
- `name` (String): Tên đèn (ví dụ: "LED phòng ngủ")
- `type` (String): Loại đèn (ví dụ: "bedroom")
- `isOn` (Boolean): Trạng thái bật/tắt
- `brightness` (int, default=100): Độ sáng 0-100%
- `code` (String): Mã định danh đèn (ví dụ: "LED_001")

**Các hàm getter/setter**: Standard JavaBean pattern, không có logic nghiệp vụ

**Annotation**:
- `@Entity`: Đánh dấu là JPA entity
- `@Table(name = "lights")`: Map tới bảng `lights` trong MySQL

---

### 2.3 Package: `site.viosmash.iot_backend.repository`

#### `LightRepository.java` - Interface
**Mục đích**: Data access layer cho entity Light

**Kế thừa**: `JpaRepository<Light, Integer>`
- Spring Data JPA tự động cung cấp các method:
  - `findAll()`: Lấy tất cả đèn
  - `findById(Integer id)`: Tìm đèn theo id (trả về Optional)
  - `save(Light light)`: Lưu hoặc cập nhật đèn
  - `deleteById(Integer id)`: Xóa đèn
  - Và nhiều method khác

**Không có implementation**: Spring tự tạo proxy implementation tại runtime

---

### 2.4 Package: `site.viosmash.iot_backend.config`

#### `CorsConfig.java` - Cấu hình CORS
**Mục đích**: Cho phép frontend (React) gọi API từ domain khác (localhost:5173 → localhost:8080)

**Hàm `corsFilter()` - @Bean**:
- **Chức năng**: Tạo và cấu hình CorsFilter để xử lý CORS headers
- **Chi tiết**:
  1. Tạo `UrlBasedCorsConfigurationSource`
  2. Tạo `CorsConfiguration` với các thiết lập:
     - `addAllowedOriginPattern("*")`: Cho phép tất cả origins (production nên giới hạn)
     - `addAllowedMethod("*")`: Cho phép tất cả HTTP methods (GET, POST, PUT, DELETE, ...)
     - `addAllowedHeader("*")`: Cho phép tất cả headers
     - `setAllowCredentials(true)`: Cho phép gửi cookies/auth headers
  3. Đăng ký config cho tất cả paths (`"/**"`)
  4. Trả về `CorsFilter` bean

**Luồng chạy khi có request**:
- Spring Filter Chain chạy `CorsFilter` trước khi request đến Controller
- Nếu là preflight request (OPTIONS), filter tự động trả về CORS headers
- Nếu là request thực, filter thêm CORS headers vào response

---

### 2.5 Package: `site.viosmash.iot_backend.mqtt`

#### `MqttConfig.java` - Cấu hình MQTT Client
**Mục đích**: Tạo và kết nối MQTT client dùng chung cho toàn bộ application

**Field**:
- `mqttHost`: Đọc từ `application.properties` (`mqtt.url`)

**Hàm `mqttClient()` - @Bean**:
- **Chức năng**: Tạo MqttClient bean singleton
- **Chi tiết từng bước**:
  1. **Tạo broker URL**: `tcp://{mqttHost}:1883`
  2. **Tạo client ID unique**: `"spring-client-" + System.currentTimeMillis()`
  3. **Tạo MemoryPersistence**: Lưu trữ tạm thời trong RAM (không persist khi restart)
  4. **Tạo MqttClient instance**: `new MqttClient(broker, clientId, persistence)`
  5. **Thiết lập connection options**:
     - `setCleanSession(true)`: Mỗi lần connect tạo session mới, không giữ subscription cũ
     - `setConnectionTimeout(10)`: Timeout 10 giây khi connect
     - `setAutomaticReconnect(true)`: Tự động reconnect nếu mất kết nối
  6. **Thử connect**:
     - Nếu thành công → log "Successfully connected"
     - Nếu thất bại → log lỗi nhưng **KHÔNG throw exception**, vẫn return client (chưa connected)
  7. **Return client**: Luôn trả về client (có thể null nếu tạo client fail)

**Đặc điểm quan trọng**:
- **Graceful degradation**: Nếu MQTT broker không khả dụng, app vẫn chạy được (chỉ không gửi/nhận MQTT)
- **Singleton**: Bean này được tạo 1 lần khi app start, dùng chung cho `MqttPublisher` và `MqttSubscriber`

---

#### `MqttPublisher.java` - Service publish MQTT messages
**Mục đích**: Gửi lệnh điều khiển từ backend đến ESP32 qua MQTT

**Field**:
- `mqttClient`: Inject từ `MqttConfig` (có thể null nếu MQTT không khả dụng)

**Constructor**:
- `@Autowired(required = false)`: Nếu không có `MqttClient` bean, vẫn tạo được `MqttPublisher` (chỉ `mqttClient = null`)

**Hàm `publish(String topic, String payload): boolean`**:
- **Input**:
  - `topic`: MQTT topic (ví dụ: `"phu/iot/led/cmd"`)
  - `payload`: Nội dung message (ví dụ: `"OFF"` hoặc `"B75"`)
- **Output**: `true` nếu publish thành công, `false` nếu thất bại
- **Chi tiết từng bước**:
  1. **Kiểm tra `mqttClient == null`**:
     - Nếu null → log warning, return `false`
  2. **Kiểm tra connection**:
     - Nếu `!mqttClient.isConnected()`:
       - Thử reconnect 1 lần với `MqttConnectOptions` đơn giản
       - Nếu reconnect fail → log warning, return `false`
  3. **Tạo MqttMessage**:
     - Convert `payload` thành byte array
     - `setQos(1)`: Quality of Service = 1 (đảm bảo message được deliver ít nhất 1 lần)
     - `setRetained(false)`: Không giữ message trên broker cho subscriber mới
  4. **Publish**: `mqttClient.publish(topic, message)`
  5. **Log và return**: Log success, return `true`
- **Exception handling**:
  - Bắt `MqttException` và `Exception` → log error, return `false`
  - **Không throw exception** → không làm crash application

**Luồng sử dụng**:
- `LightController.lightSwitch()` gọi `mqttPublisher.publish("phu/iot/led/cmd", "OFF" hoặc "B75")`
- ESP32 subscribe topic này sẽ nhận được message

---

#### `MqttSubscriber.java` - Service subscribe MQTT messages
**Mục đích**: Nhận telemetry từ ESP32 và cập nhật database

**Field**:
- `mqttClient`: Inject từ `MqttConfig`
- `lightRepository`: Inject để cập nhật database
- `objectMapper`: Jackson ObjectMapper để parse JSON
- `DEVICE_LIGHT_ID = 1`: ID cố định của đèn vật lý tương ứng ESP32

**Constructor**:
- `@Autowired(required = false)`: Cho phép tạo bean ngay cả khi `mqttClient` null

**Hàm `init()` - @PostConstruct**:
- **Chức năng**: Được gọi tự động sau khi bean được tạo và inject dependencies
- **Chi tiết**:
  1. Kiểm tra `mqttClient == null` → log warning, return
  2. Kiểm tra `mqttClient.isConnected()`:
     - Nếu connected:
       - `mqttClient.setCallback(this)`: Đăng ký callback để nhận message
       - `mqttClient.subscribe("phu/iot/led", 1)`: Subscribe topic telemetry với QoS 1
       - Log "Subscribed to MQTT topic"
     - Nếu chưa connected → log warning

**Hàm `connectionLost(Throwable cause)` - @Override MqttCallback**:
- **Chức năng**: Được gọi khi MQTT connection bị mất
- **Hiện tại**: Chỉ log error (có thể thêm logic reconnect nếu cần)

**Hàm `messageArrived(String topic, MqttMessage message)` - @Override MqttCallback**:
- **Chức năng**: Được gọi mỗi khi có message đến từ topic đã subscribe
- **Input**:
  - `topic`: Topic nhận được (ví dụ: `"phu/iot/led"`)
  - `message`: MQTT message object chứa payload
- **Chi tiết từng bước**:
  1. **Parse payload**: `new String(message.getPayload())` → JSON string
  2. **Parse JSON**:
     - Dùng `objectMapper.readTree(payload)` để parse thành `JsonNode`
     - Lấy `bri` (0-255): `root.path("bri").asInt(0)`
     - Lấy `manual_on` (boolean): `root.path("manual_on").asBoolean(briRaw > 0)`
       - Fallback: Nếu không có `manual_on`, dùng `briRaw > 0` để suy đoán
  3. **Convert brightness**:
     - `brightnessPercent = round(briRaw * 100.0 / 255.0)`
     - Clamp trong khoảng 0-100
  4. **Cập nhật database**:
     - Tìm `Light` có `id = DEVICE_LIGHT_ID` (1)
     - Nếu tìm thấy (`ifPresent`):
       - Lưu giá trị cũ (`oldOn`, `oldBri`) để log
       - Cập nhật: `light.setOn(manualOn)`, `light.setBrightness(brightnessPercent)`
       - `lightRepository.save(light)` → ghi vào MySQL
       - Log thay đổi: `isOn {old} -> {new}, bri {old} -> {new}`
  5. **Exception handling**:
     - Nếu parse JSON lỗi → log warning, không crash

**Hàm `deliveryComplete(...)` - @Override MqttCallback**:
- **Chức năng**: Được gọi khi message publish thành công (không dùng trong subscriber)

**Luồng hoạt động**:
1. ESP32 gửi JSON telemetry lên topic `phu/iot/led` mỗi 2 giây
2. MQTT broker forward message đến `MqttSubscriber`
3. `messageArrived()` được gọi → parse JSON → cập nhật database
4. Frontend polling `/api/v1/lights/list` sẽ thấy trạng thái mới

---

### 2.6 Package: `site.viosmash.iot_backend.service`

#### `GeminiService.java` - Service gọi Google Gemini API
**Mục đích**: Gửi prompt đến Gemini AI và nhận phản hồi dạng text

**Field**:
- `apiKey`: Đọc từ `application.properties` (`gemini.api.key`)
- `GEMINI_URL`: Endpoint cố định `"https://generativelanguage.googleapis.com/v1/models/gemini-2.5-flash:generateContent"`
- `restTemplate`: Spring RestTemplate để gọi HTTP REST API

**Hàm `getGeminiResponse(String prompt): String`**:
- **Input**: `prompt` - Câu hỏi/instruction gửi cho Gemini
- **Output**: Text response từ Gemini (hoặc error message nếu lỗi)
- **Chi tiết từng bước**:
  1. **Xây dựng URL**:
     - `url = GEMINI_URL + "?key=" + apiKey`
     - Ví dụ: `"https://.../generateContent?key=AIzaSy..."`
  2. **Xây dựng request body** (JSON):
     ```json
     {
       "contents": [
         {
           "parts": [
             { "text": "<prompt>" }
           ]
         }
       ]
     }
     ```
     - Dùng `Map.of()` để tạo immutable map
  3. **Tạo HTTP headers**:
     - `Content-Type: application/json`
  4. **Gửi POST request**:
     - `restTemplate.exchange(url, HttpMethod.POST, entity, Map.class)`
     - Nhận response dạng `Map` (JSON được parse thành Map)
  5. **Kiểm tra status code**:
     - Nếu không phải 2xx hoặc body null → return error message
  6. **Parse response structure**:
     - Gemini trả về:
       ```json
       {
         "candidates": [
           {
             "content": {
               "parts": [
                 { "text": "<response text>" }
               ]
             }
           }
         ]
       }
       ```
     - Extract: `candidates[0].content.parts[0].text`
  7. **Return text**: Trả về string text (hoặc empty string nếu null)
- **Exception handling**:
  - Bắt tất cả exception → log error, return `"Có lỗi khi gọi Gemini API: {message}"`
  - **Không throw exception** → không crash application

**Luồng sử dụng**:
- `ChatController.chat()` gọi `geminiService.getGeminiResponse(prompt)` để phân tích câu lệnh người dùng

---

### 2.7 Package: `site.viosmash.iot_backend.controller`

#### `LightController.java` - REST Controller cho Light management
**Mục đích**: Cung cấp REST API endpoints để quản lý đèn

**Field**:
- `lightRepository`: Inject để truy cập database
- `mqttPublisher`: Inject để gửi lệnh MQTT

**Annotation**:
- `@RestController`: Đánh dấu là REST controller (tự động convert response thành JSON)
- `@RequestMapping("/api/v1/lights")`: Base path cho tất cả endpoints
- `@CrossOrigin(origins = "*")`: Cho phép CORS (có thể bỏ nếu đã có `CorsConfig`)

**Hàm `getAllLights()` - GET /api/v1/lights/list**:
- **Chức năng**: Lấy danh sách tất cả đèn
- **Chi tiết**:
  1. Gọi `lightRepository.findAll()` → trả về `List<Light>`
  2. Wrap trong `ResponseEntity.ok(lights)` → HTTP 200 + JSON body
- **Luồng sử dụng**: Frontend polling mỗi 3 giây để đồng bộ trạng thái

**Hàm `getLightById(int id)` - GET /api/v1/lights/{id}`:
- **Input**: `id` - ID của đèn (path variable)
- **Chi tiết**:
  1. Gọi `lightRepository.findById(id).orElse(null)`
  2. Nếu `light == null`:
     - Return `ResponseEntity.status(404).body(Map.of("error", "Light not found", "id", id))`
  3. Nếu tìm thấy:
     - Return `ResponseEntity.ok(light)` → HTTP 200 + JSON body
- **Luồng sử dụng**: Frontend lấy chi tiết 1 đèn cụ thể

**Hàm `createLight(Light light)` - POST /api/v1/lights`:
- **Input**: `Light` object trong request body (JSON)
- **Chi tiết**:
  1. Gọi `lightRepository.save(light)` → lưu vào database (INSERT hoặc UPDATE nếu đã có id)
  2. Log "Created new light with id: {id}"
  3. Return `ResponseEntity.ok(savedLight)` → HTTP 200 + JSON body
- **Luồng sử dụng**: Tạo đèn mới (ít dùng trong production, thường tạo trực tiếp trong DB)

**Hàm `lightSwitch(Boolean isOn, int brightness, int lightId)` - GET /api/v1/lights?isOn={}&brightness={}&id={}`:
- **Input**:
  - `isOn`: Trạng thái bật/tắt (request parameter)
  - `brightness`: Độ sáng 0-100 (request parameter)
  - `lightId`: ID đèn (request parameter)
- **Chức năng**: Cập nhật trạng thái đèn và gửi lệnh MQTT đến ESP32
- **Chi tiết từng bước**:
  1. **Tìm đèn trong database**:
     - `lightRepository.findById(lightId).orElse(null)`
     - Nếu không tìm thấy → return 404 error
  2. **Cập nhật trạng thái**:
     - `light.setBrightness(brightness)`
     - `light.setOn(isOn)`
     - `lightRepository.save(light)` → UPDATE database
  3. **Gửi lệnh MQTT**:
     - Xác định `cmdMessage`:
       - Nếu `!light.getOn()` → `"OFF"`
       - Nếu `light.getOn()` → `"B" + brightness` (ví dụ: `"B75"`)
     - Gọi `mqttPublisher.publish("phu/iot/led/cmd", cmdMessage)`
     - Log kết quả (success hoặc failed)
  4. **Return**: `ResponseEntity.ok(light)` → HTTP 200 + JSON body
- **Exception handling**:
  - Bắt exception khi publish MQTT → chỉ log, không throw (vẫn return success)
  - Bắt exception tổng quát → return HTTP 500 với error message
- **Luồng sử dụng**:
  - Frontend gọi khi user bật/tắt đèn hoặc thay đổi độ sáng
  - `ChatController.executeCommand()` cũng gọi hàm này để điều khiển đèn

---

#### `ChatController.java` - REST Controller cho Chatbot
**Mục đích**: Xử lý chatbot request, gọi Gemini để phân tích câu lệnh, và thực thi điều khiển đèn

**Field**:
- `geminiService`: Inject để gọi Gemini API
- `lightRepository`: Inject để lấy danh sách đèn
- `lightController`: Inject để điều khiển đèn
- `objectMapper`: Jackson ObjectMapper để parse JSON từ Gemini
- `scheduler`: ScheduledExecutorService để hẹn giờ thực thi lệnh

**Inner Classes** (DTO):
- `ChatRequest`: `{ message: String }`
- `ChatResponse`: `{ answer: String }`
- `Command`: JSON structure từ Gemini:
  ```json
  {
    "action": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE",
    "lightId": Integer | null,
    "brightness": Integer (0-100) | null,
    "scheduleAction": String | null,
    "scheduleDelaySeconds": Integer | null,
    "scheduleTime": String | null,
    "reply": String
  }
  ```

**Hàm `chat(ChatRequest request)` - POST /api/v1/chat`:
- **Input**: `ChatRequest` với `message` từ frontend
- **Output**: `ChatResponse` với `answer` để hiển thị cho user
- **Chi tiết từng bước**:
  1. **Lấy danh sách đèn hiện tại**:
     - `lightRepository.findAll()` → để đưa vào prompt cho Gemini
  2. **Xây dựng prompt cho Gemini**:
     - Phần 1: Giới thiệu vai trò ("Bạn là trợ lý điều khiển hệ thống đèn...")
     - Phần 2: Liệt kê danh sách đèn hiện có (id, name, type, isOn, brightness)
     - Phần 3: Hướng dẫn nhiệm vụ và format JSON cần trả về
     - Phần 4: Ví dụ các câu lệnh và JSON tương ứng
     - Phần 5: Thêm câu lệnh người dùng vào cuối
  3. **Gọi Gemini API**:
     - `geminiService.getGeminiResponse(prompt)` → nhận raw text response
  4. **Làm sạch output**:
     - `sanitizeGeminiOutput(raw)` → loại bỏ ```json ... ``` nếu có
  5. **Parse JSON**:
     - `objectMapper.readValue(cleaned, Command.class)` → convert thành `Command` object
     - Nếu parse thành công:
       - Gọi `executeCommand(cmd)` để thực thi lệnh
       - Lấy `cmd.getReply()` làm `finalReply`
     - Nếu parse lỗi:
       - Log warning
       - Dùng `cleaned` text làm `finalReply` (fallback)
  6. **Return response**:
     - `ChatResponse` với `answer = finalReply`
     - `ResponseEntity.ok(resp)` → HTTP 200 + JSON

**Hàm `sanitizeGeminiOutput(String raw): String`**:
- **Chức năng**: Loại bỏ markdown code block syntax từ Gemini response
- **Chi tiết**:
  1. Trim whitespace
  2. Nếu bắt đầu bằng `"```"`:
     - Tìm dòng đầu tiên (chứa ``` hoặc ```json) → bỏ đi
     - Tìm `"```"` cuối cùng → bỏ phần sau
  3. Trim lại và return
- **Ví dụ**:
  - Input: `"```json\n{...}\n```"`
  - Output: `"{...}"`

**Hàm `executeCommand(Command cmd)`**:
- **Chức năng**: Thực thi lệnh điều khiển đèn từ Gemini và lên lịch hẹn giờ nếu có
- **Chi tiết từng bước**:
  1. **Lấy các giá trị từ Command**:
     - `action`, `lightId`, `brightness`, `scheduleAction`, `scheduleDelaySeconds`, `scheduleTime`
  2. **Tự động chọn lightId nếu null**:
     - Nếu `lightId == null`:
       - Lấy tất cả đèn từ DB
       - Nếu chỉ có 1 đèn → tự động chọn id đó
       - Nếu có nhiều đèn → log warning và return (không thể tự chọn)
  3. **Thực thi hành động ngay lập tức**:
     - Nếu `action != null && action != "NONE"`:
       - `TURN_ON`: Gọi `lightController.lightSwitch(true, brightness or 80, lightId)`
       - `TURN_OFF`: Gọi `lightController.lightSwitch(false, brightness or 0, lightId)`
       - `SET_BRIGHTNESS`: Gọi `lightController.lightSwitch(true, brightness, lightId)`
  4. **Tính toán scheduleDelaySeconds từ scheduleTime** (nếu có):
     - Nếu có `scheduleAction` nhưng `scheduleDelaySeconds == null` và có `scheduleTime`:
       - Parse `scheduleTime`:
         - Nếu chứa `"T"` → parse ISO-8601 `ZonedDateTime` (ví dụ: `"2025-12-03T23:00:00+07:00"`)
         - Nếu chỉ `"HH:mm"` → parse `LocalTime`, ghép với ngày hôm nay, timezone `Asia/Ho_Chi_Minh`
         - Nếu giờ đó đã qua hôm nay → cộng 1 ngày (ngày mai)
       - Tính `delaySeconds = Duration.between(now, targetTime).getSeconds()`
       - Gán vào `scheduleDelaySeconds` nếu hợp lệ (0 < delaySeconds < Integer.MAX_VALUE)
  5. **Lên lịch thực thi scheduleAction**:
     - Nếu có `scheduleAction` hợp lệ và `scheduleDelaySeconds > 0`:
       - Copy các biến vào `final` variables (để dùng trong lambda):
         - `finalScheduleAction`, `finalScheduleDelaySeconds`, `scheduledLightId`, `scheduledBrightness`
       - `scheduler.schedule(Runnable, delaySeconds, TimeUnit.SECONDS)`:
         - Sau `delaySeconds` giây, chạy lambda:
           - `TURN_OFF`: `lightController.lightSwitch(false, 0, scheduledLightId)`
           - `TURN_ON`: `lightController.lightSwitch(true, brightness or 80, scheduledLightId)`
           - `SET_BRIGHTNESS`: `lightController.lightSwitch(true, brightness, scheduledLightId)`
       - Log "Đã lên lịch scheduleAction={} sau {} giây"
  6. **Exception handling**:
     - Bắt tất cả exception → log error, không throw

**Luồng hoạt động tổng thể**:
1. User gõ câu lệnh trên frontend → `POST /api/v1/chat`
2. `ChatController.chat()` nhận request
3. Xây prompt với danh sách đèn + câu lệnh user
4. Gọi Gemini → nhận JSON lệnh
5. Parse JSON → `Command` object
6. `executeCommand()`:
   - Thực thi ngay (bật/tắt/chỉnh độ sáng)
   - Lên lịch hẹn giờ nếu có
7. Trả `reply` về frontend để hiển thị

---

## 3. FRONTEND - PHÂN TÍCH TỪNG COMPONENT

### 3.1 `src/api/lightApi.js` - API Client
**Mục đích**: Wrapper functions để gọi REST API backend

**Constant**:
- `BASE_URL = "http://localhost:8080/api/v1/lights"`

**Hàm `updateLight(id, isOn, brightness)`**:
- **Chức năng**: Cập nhật trạng thái đèn
- **Chi tiết**:
  - Gọi `GET ${BASE_URL}?id=${id}&isOn=${isOn}&brightness=${brightness}`
  - Return `resp.data` (Light object)
- **Lưu ý**: Dùng GET với query params (không phải PUT/PATCH) vì backend `lightSwitch()` dùng `@GetMapping`

**Hàm `getList()`**:
- **Chức năng**: Lấy danh sách tất cả đèn
- **Chi tiết**:
  - Gọi `GET ${BASE_URL}/list`
  - Return `resp.data` (Array of Light)

**Hàm `getLightById(id)`**:
- **Chức năng**: Lấy chi tiết 1 đèn
- **Chi tiết**:
  - Gọi `GET ${BASE_URL}/${id}`
  - Return `resp.data` (Light object)

---

### 3.2 `src/App.jsx` - Main Application Component
**Mục đích**: Component chính quản lý state và routing giữa các view

**State**:
- `currentView`: View hiện tại ("dashboard" hoặc "light-control")
- `selectedLight`: Đèn đang được chọn để điều khiển
- `user`: Thông tin user (hardcoded)
- `lights`: Danh sách đèn từ API
- `loading`: Trạng thái đang tải
- `error`: Thông báo lỗi

**Hàm `useEffect()` - Component mount và polling**:
- **Chức năng**: Fetch danh sách đèn khi mount và polling định kỳ
- **Chi tiết**:
  1. **Define `fetchLights(showLoading)`**:
     - Nếu `showLoading` → set `loading = true`
     - Gọi `getList()` từ API
     - Normalize data: Đảm bảo `isOn` luôn có (dùng `light.isOn` hoặc `light.on` fallback)
     - Set `lights` state và clear `error`
     - Nếu lỗi:
       - Phân loại lỗi (network, 404, ...) và set error message phù hợp
       - Set `lights = []`
     - Nếu `showLoading` → set `loading = false`
  2. **Gọi lần đầu**: `fetchLights(true)` → có loading indicator
  3. **Set up polling**:
     - `setInterval(() => { fetchLights(false) }, 3000)` → gọi mỗi 3 giây không có loading
     - Normalize và update `lights` state
     - Cập nhật `selectedLight` nếu đang được chọn
     - Nếu lỗi → chỉ log debug, không hiện popup
  4. **Cleanup**: `return () => clearInterval(intervalId)` → clear interval khi unmount

**Hàm `handleLightSelect(light)`**:
- **Chức năng**: Chọn đèn và chuyển sang view điều khiển
- **Chi tiết**:
  - `setSelectedLight(light)`
  - `setCurrentView("light-control")`

**Hàm `handleLightUpdate(lightId, updates)`**:
- **Chức năng**: Cập nhật trạng thái đèn (bật/tắt hoặc độ sáng)
- **Input**:
  - `lightId`: ID đèn
  - `updates`: Object `{ isOn?, brightness? }` (có thể thiếu field)
- **Chi tiết**:
  1. **Tìm đèn hiện tại** trong `lights` state
  2. **Xác định giá trị**:
     - `isOn = updates.isOn ?? currentLight.isOn ?? true`
     - `brightness = updates.brightness ?? currentLight.brightness ?? 100`
  3. **Gọi API**: `updateLight(lightId, isOn, brightness)`
  4. **Cập nhật state**:
     - Normalize `updatedLight` (đảm bảo `isOn` có giá trị)
     - Update `lights` array: thay thế đèn có `id === lightId`
     - Nếu `selectedLight.id === lightId` → cập nhật `selectedLight`
  5. **Error handling**:
     - Phân loại lỗi (network, 404, ...)
     - Hiện `alert()` với error message

**Render**:
- Nếu `loading` → hiển thị "Đang tải..."
- Nếu không:
  - Render `Sidebar` (danh sách đèn, navigation)
  - Render `main` với:
    - Error banner nếu có `error`
    - `Dashboard` nếu `currentView === "dashboard"`
    - `LightControl` nếu `currentView === "light-control"` và có `selectedLight`
    - `Chatbot` component (luôn hiển thị)

---

### 3.3 `src/components/Chatbot.jsx` - Chatbot Component
**Mục đích**: UI chatbot để điều khiển đèn bằng giọng nói/text

**State**:
- `messages`: Array of `{ from: "user" | "bot", text: String }`
- `input`: Text trong ô nhập
- `loading`: Đang chờ response từ backend
- `isOpen`: Chatbot window đang mở hay thu nhỏ

**Hàm `sendMessage()`**:
- **Chức năng**: Gửi message đến backend và hiển thị response
- **Chi tiết**:
  1. **Validate**: Nếu `input.trim()` rỗng → return
  2. **Thêm user message vào state**: `setMessages([...prev, { from: "user", text }])`
  3. **Clear input**: `setInput("")`
  4. **Set loading**: `setLoading(true)`
  5. **Gọi API**:
     - `POST http://localhost:8080/api/v1/chat` với body `{ message: text }`
  6. **Xử lý response**:
     - Lấy `resp.data.answer` hoặc fallback message
     - Thêm bot message vào state: `setMessages([...prev, { from: "bot", text: answer }])`
  7. **Error handling**:
     - Nếu lỗi → thêm bot message với error text
  8. **Finally**: `setLoading(false)`

**Hàm `handleKeyDown(e)`**:
- **Chức năng**: Xử lý phím Enter để gửi message
- **Chi tiết**:
  - Nếu `e.key === "Enter"` và không giữ Shift:
    - `e.preventDefault()` → ngăn xuống dòng trong textarea
    - Gọi `sendMessage()`

**Render**:
- Nếu `!isOpen`:
  - Render button "Chat đèn" ở góc phải dưới
  - Click → `setIsOpen(true)`
- Nếu `isOpen`:
  - Render floating window:
    - **Header**: Tiêu đề + nút thu nhỏ (-)
    - **Body**: Danh sách messages (user = blue bubble right, bot = white bubble left)
    - **Footer**: Textarea input + button "Gửi"
  - Nếu `loading` → hiển thị "Đang suy nghĩ..."

---

## 4. LUỒNG CHẠY CHI TIẾT CÁC CHỨC NĂNG

### 4.1 Luồng khởi động ứng dụng

**Backend (Spring Boot)**:
1. `IotBackendApplication.main()` được gọi
2. Spring Boot scan packages và tạo beans:
   - `MqttConfig.mqttClient()` → tạo và connect MQTT client
   - `MqttPublisher` và `MqttSubscriber` được inject `mqttClient`
   - `MqttSubscriber.init()` (@PostConstruct) → subscribe topic `phu/iot/led`
   - `CorsConfig.corsFilter()` → đăng ký CORS filter
   - `LightController`, `ChatController` được tạo và inject dependencies
3. Embedded Tomcat start trên port 8080
4. Application sẵn sàng nhận HTTP request

**Frontend (React)**:
1. Browser load `index.html` → load React bundle
2. `App` component mount
3. `useEffect()` chạy:
   - Gọi `getList()` → `GET /api/v1/lights/list`
   - Backend trả về danh sách đèn từ database
   - Set `lights` state và render UI
4. Set up polling interval (3 giây)
5. Render `Dashboard` hoặc `LightControl` tùy `currentView`

---

### 4.2 Luồng điều khiển đèn từ Web UI (không chatbot)

**Bước 1: User tương tác trên UI**
- User bấm nút bật/tắt hoặc kéo slider độ sáng trong `LightControl` component

**Bước 2: Frontend gọi API**
- `LightControl` gọi `onLightUpdate(lightId, { isOn, brightness })`
- `App.handleLightUpdate()` được gọi
- Gọi `updateLight(lightId, isOn, brightness)` từ `lightApi.js`
- HTTP request: `GET /api/v1/lights?id={id}&isOn={isOn}&brightness={brightness}`

**Bước 3: Backend xử lý**
- `LightController.lightSwitch()` nhận request
- Tìm `Light` trong database theo `lightId`
- Cập nhật `light.setOn(isOn)`, `light.setBrightness(brightness)`
- `lightRepository.save(light)` → UPDATE database
- Gọi `mqttPublisher.publish("phu/iot/led/cmd", "OFF" hoặc "B75")`
- Return `ResponseEntity.ok(light)` → HTTP 200

**Bước 4: MQTT message đến ESP32**
- MQTT broker forward message đến ESP32 (đã subscribe topic `phu/iot/led/cmd`)
- ESP32 `onMqttMessage()` được gọi:
  - Parse command: `"OFF"` → tắt, `"B75"` → bật 75%
  - Set `mode = MODE_MANUAL`, `manualLedOn`, `manualLevel`
  - Gửi ACK lên topic `phu/iot/led/ack`

**Bước 5: ESP32 điều khiển LED**
- Trong `loop()`:
  - Vì `mode == MODE_MANUAL` → `bri = manualLedOn ? manualLevel : 0`
  - `setBrightness(bri)` → PWM LED

**Bước 6: ESP32 gửi telemetry**
- Mỗi 2 giây, ESP32 publish JSON lên `phu/iot/led`:
  ```json
  {"raw":..., "ema":..., "bri":191, "mode":"MANUAL", "manual_on":true}
  ```

**Bước 7: Backend nhận telemetry**
- `MqttSubscriber.messageArrived()` được gọi
- Parse JSON → `bri = 191`, `manual_on = true`
- Convert: `brightnessPercent = round(191 * 100 / 255) = 75`
- Cập nhật database: `light.setOn(true)`, `light.setBrightness(75)`
- `lightRepository.save(light)`

**Bước 8: Frontend polling cập nhật UI**
- Sau 3 giây, frontend polling gọi `getList()`
- Nhận danh sách đèn mới từ database
- Update `lights` state → UI tự động re-render với trạng thái mới

---

### 4.3 Luồng điều khiển đèn từ Chatbot (không hẹn giờ)

**Bước 1: User gõ câu lệnh**
- User gõ "Bật đèn phòng ngủ 80%" trong `Chatbot` component
- Bấm Enter hoặc button "Gửi"

**Bước 2: Frontend gửi request**
- `Chatbot.sendMessage()` được gọi
- Thêm user message vào `messages` state
- Gọi `POST http://localhost:8080/api/v1/chat` với body `{ message: "Bật đèn phòng ngủ 80%" }`

**Bước 3: Backend xây prompt**
- `ChatController.chat()` nhận request
- Lấy danh sách đèn từ database
- Xây prompt:
  - Giới thiệu vai trò
  - Liệt kê đèn: `- id=1, name=LED, type=bedroom, isOn=false, brightness=0`
  - Hướng dẫn format JSON
  - Ví dụ
  - Câu lệnh user: `"Bật đèn phòng ngủ 80%"`

**Bước 4: Gọi Gemini API**
- `geminiService.getGeminiResponse(prompt)` được gọi
- HTTP POST đến `https://generativelanguage.googleapis.com/.../generateContent?key=...`
- Request body: `{ "contents": [{ "parts": [{ "text": "<prompt>" }] }] }`
- Gemini trả về JSON response với structure:
  ```json
  {
    "candidates": [{
      "content": {
        "parts": [{
          "text": "{\"action\":\"TURN_ON\",\"lightId\":1,\"brightness\":80,\"reply\":\"Đã bật đèn LED phòng ngủ lên 80%.\"}"
        }]
      }
    }]
  }
  ```
- Extract `text` từ response

**Bước 5: Parse và thực thi lệnh**
- `sanitizeGeminiOutput()` loại bỏ ```json ... ``` nếu có
- `objectMapper.readValue(cleaned, Command.class)` → parse thành `Command`:
  ```java
  Command {
    action = "TURN_ON",
    lightId = 1,
    brightness = 80,
    scheduleAction = null,
    scheduleDelaySeconds = null,
    scheduleTime = null,
    reply = "Đã bật đèn LED phòng ngủ lên 80%."
  }
  ```
- `executeCommand(cmd)` được gọi:
  - `lightId = 1` (đã có)
  - `action = "TURN_ON"` → gọi `lightController.lightSwitch(true, 80, 1)`
  - Không có `scheduleAction` → không hẹn giờ

**Bước 6: Điều khiển đèn (giống luồng 4.2)**
- `LightController.lightSwitch()` cập nhật database và gửi MQTT `"B80"`
- ESP32 nhận và điều khiển LED
- ESP32 gửi telemetry → Backend cập nhật database
- Frontend polling cập nhật UI

**Bước 7: Trả response về frontend**
- `ChatController.chat()` lấy `cmd.getReply()` = `"Đã bật đèn LED phòng ngủ lên 80%."`
- Return `ChatResponse { answer: "Đã bật đèn LED phòng ngủ lên 80%." }`
- Frontend nhận response → thêm bot message vào `messages` state → hiển thị

---

### 4.4 Luồng điều khiển đèn từ Chatbot (có hẹn giờ theo thời lượng)

**Bước 1-4**: Giống luồng 4.3 (user gõ → Gemini trả JSON)

**Bước 5: Parse và thực thi lệnh (có hẹn giờ)**
- Gemini trả về:
  ```json
  {
    "action": "TURN_ON",
    "lightId": 1,
    "brightness": 100,
    "scheduleAction": "TURN_OFF",
    "scheduleDelaySeconds": 60,
    "scheduleTime": null,
    "reply": "Đã bật đèn. Đèn sẽ được tắt sau 60 giây nữa."
  }
  ```
- `executeCommand(cmd)`:
  - **Thực thi ngay**: `lightController.lightSwitch(true, 100, 1)` → bật đèn 100%
  - **Lên lịch hẹn giờ**:
    - `scheduleAction = "TURN_OFF"`, `scheduleDelaySeconds = 60`
    - `scheduler.schedule(() -> { lightController.lightSwitch(false, 0, 1); }, 60, TimeUnit.SECONDS)`
    - Log "Đã lên lịch scheduleAction=TURN_OFF sau 60 giây"

**Bước 6: Sau 60 giây**
- Scheduled task chạy
- Gọi `lightController.lightSwitch(false, 0, 1)` → tắt đèn
- MQTT `"OFF"` được gửi → ESP32 tắt LED
- Telemetry cập nhật database → Frontend polling cập nhật UI

---

### 4.5 Luồng điều khiển đèn từ Chatbot (có hẹn giờ theo mốc thời gian)

**Bước 1-4**: Giống luồng 4.3 (user gõ "Bật đèn lúc 11 giờ đêm rồi tắt" → Gemini trả JSON)

**Bước 5: Parse và tính toán thời gian**
- Gemini trả về:
  ```json
  {
    "action": "TURN_ON",
    "lightId": 1,
    "brightness": 100,
    "scheduleAction": "TURN_OFF",
    "scheduleDelaySeconds": null,
    "scheduleTime": "23:00",
    "reply": "Tôi đã bật đèn LED phòng ngủ. Tôi đã đặt lịch tắt đèn vào 11 giờ đêm."
  }
  ```
- `executeCommand(cmd)`:
  - **Thực thi ngay**: `lightController.lightSwitch(true, 100, 1)` → bật đèn
  - **Tính toán scheduleDelaySeconds từ scheduleTime**:
    - `scheduleTime = "23:00"` (không chứa "T")
    - Parse `LocalTime.parse("23:00")` → `23:00:00`
    - Lấy `ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))` → ví dụ: `2025-12-03T22:15:00+07:00`
    - Ghép: `ZonedDateTime.of(2025-12-03, 23:00:00, Asia/Ho_Chi_Minh)` → `2025-12-03T23:00:00+07:00`
    - Kiểm tra: `targetTime.isBefore(now)` → `false` (chưa đến 23:00) → không cộng ngày
    - Tính: `Duration.between(now, targetTime).getSeconds()` → `45 * 60 = 2700` giây
    - Gán: `scheduleDelaySeconds = 2700`
  - **Lên lịch hẹn giờ**:
    - `scheduler.schedule(() -> { lightController.lightSwitch(false, 0, 1); }, 2700, TimeUnit.SECONDS)`
    - Log "Đã lên lịch scheduleAction=TURN_OFF sau 2700 giây"

**Bước 6: Sau 2700 giây (45 phút)**
- Scheduled task chạy → tắt đèn (giống bước 6 luồng 4.4)

---

## 5. PHÂN TÍCH TỪNG HÀM CỤ THỂ

### 5.1 Backend - Các hàm quan trọng

#### `MqttConfig.mqttClient()` - Bean creation
**Độ phức tạp**: Trung bình
**Exception handling**: Có (catch và log, không throw)
**Dependencies**: `application.properties` (`mqtt.url`)
**Return**: `MqttClient` (có thể null hoặc chưa connected)

#### `MqttPublisher.publish()` - Publish message
**Độ phức tạp**: Thấp-Trung bình
**Exception handling**: Có (catch và return false)
**Dependencies**: `mqttClient` (có thể null)
**Return**: `boolean` (success/failure)
**Side effects**: Gửi MQTT message đến broker

#### `MqttSubscriber.messageArrived()` - Nhận telemetry
**Độ phức tạp**: Trung bình
**Exception handling**: Có (catch và log warning)
**Dependencies**: `mqttClient`, `lightRepository`, `objectMapper`
**Return**: `void`
**Side effects**: Cập nhật database

#### `GeminiService.getGeminiResponse()` - Gọi Gemini API
**Độ phức tạp**: Trung bình-Cao (phải parse nested JSON structure)
**Exception handling**: Có (catch và return error message)
**Dependencies**: `apiKey` từ properties, Internet connection
**Return**: `String` (response text hoặc error message)
**Side effects**: HTTP request đến Google API

#### `LightController.lightSwitch()` - Cập nhật đèn
**Độ phức tạp**: Trung bình
**Exception handling**: Có (catch và return error response)
**Dependencies**: `lightRepository`, `mqttPublisher`
**Return**: `ResponseEntity<?>` (success hoặc error)
**Side effects**: UPDATE database, gửi MQTT message

#### `ChatController.chat()` - Xử lý chatbot request
**Độ phức tạp**: Cao (nhiều bước: prompt building, Gemini call, JSON parsing, command execution)
**Exception handling**: Có (catch và fallback)
**Dependencies**: `geminiService`, `lightRepository`, `lightController`, `objectMapper`
**Return**: `ResponseEntity<ChatResponse>`
**Side effects**: Gọi Gemini API, có thể điều khiển đèn, có thể lên lịch task

#### `ChatController.executeCommand()` - Thực thi lệnh từ Gemini
**Độ phức tạp**: Rất cao (logic phức tạp: auto-select lightId, immediate action, time calculation, scheduling)
**Exception handling**: Có (catch và log)
**Dependencies**: `lightRepository`, `lightController`, `scheduler`
**Return**: `void`
**Side effects**: Điều khiển đèn ngay, lên lịch task trong scheduler

#### `ChatController.sanitizeGeminiOutput()` - Làm sạch output
**Độ phức tạp**: Thấp (string manipulation đơn giản)
**Exception handling**: Không (không có exception có thể xảy ra)
**Dependencies**: Không
**Return**: `String` (cleaned text)

---

### 5.2 Frontend - Các hàm quan trọng

#### `App.useEffect()` - Fetch và polling
**Độ phức tạp**: Trung bình-Cao (async operations, error handling, cleanup)
**Dependencies**: `getList()` API call
**Side effects**: Set `lights`, `loading`, `error` state, set up interval

#### `App.handleLightUpdate()` - Cập nhật đèn
**Độ phức tạp**: Trung bình (async, error handling, state updates)
**Dependencies**: `updateLight()` API call
**Side effects**: Gọi API, update `lights` và `selectedLight` state, hiện alert nếu lỗi

#### `Chatbot.sendMessage()` - Gửi message đến backend
**Độ phức tạp**: Trung bình (async, error handling, state updates)
**Dependencies**: `axios.post()` API call
**Side effects**: Update `messages` state, set `loading` state

---

## 6. ĐIỂM QUAN TRỌNG VÀ LƯU Ý

### 6.1 Backend
- **Graceful degradation**: Nếu MQTT không khả dụng, app vẫn chạy (chỉ không gửi/nhận MQTT)
- **Error handling**: Hầu hết hàm đều catch exception và log, không crash application
- **Singleton beans**: `MqttClient`, `ObjectMapper`, `ScheduledExecutorService` là singleton, dùng chung
- **Database consistency**: Trạng thái đèn được lưu trong database, MQTT chỉ là cơ chế điều khiển

### 6.2 Frontend
- **Polling mechanism**: Frontend polling mỗi 3 giây để đồng bộ với database (và gián tiếp với ESP32)
- **State normalization**: Luôn normalize `isOn` field (có thể là `isOn` hoặc `on`)
- **Error handling**: Phân loại lỗi và hiển thị message phù hợp

### 6.3 MQTT
- **QoS 1**: Đảm bảo message được deliver ít nhất 1 lần
- **Topic structure**:
  - `phu/iot/led/cmd`: Command từ backend → ESP32
  - `phu/iot/led`: Telemetry từ ESP32 → backend
  - `phu/iot/led/ack`: ACK từ ESP32 (backend không subscribe)

### 6.4 Gemini Integration
- **Prompt engineering**: Prompt rất chi tiết với ví dụ cụ thể để Gemini trả về đúng format JSON
- **Fallback**: Nếu parse JSON lỗi, trả về raw text từ Gemini (không crash)

---

## KẾT LUẬN

Dự án này là một hệ thống IoT hoàn chỉnh với:
- **Backend**: Spring Boot REST API + MQTT client + Gemini AI integration
- **Frontend**: React SPA với real-time polling
- **Device**: ESP32 với Arduino code điều khiển LED thực tế
- **Database**: MySQL lưu trạng thái đèn
- **Communication**: HTTP (Frontend ↔ Backend), MQTT (Backend ↔ ESP32)

Tất cả các thành phần được tích hợp chặt chẽ và có error handling tốt, đảm bảo hệ thống hoạt động ổn định ngay cả khi một số component không khả dụng.

