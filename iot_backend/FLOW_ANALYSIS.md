# PHÂN TÍCH CHI TIẾT LUỒNG HOẠT ĐỘNG CÁC CHỨC NĂNG CHÍNH

## 📋 MỤC LỤC
1. [Chức năng 1: Bật/Tắt đèn](#1-chức-năng-1-bậttắt-đèn)
2. [Chức năng 2: Điều chỉnh độ sáng đèn](#2-chức-năng-2-điều-chỉnh-độ-sáng-đèn)
3. [Chức năng 3: Chatbot điều khiển đèn](#3-chức-năng-3-chatbot-điều-khiển-đèn)

---

## 1. CHỨC NĂNG 1: BẬT/TẮT ĐÈN

### 1.1 Tổng quan
**Mục đích**: User bấm nút bật/tắt trên web → Đèn LED trên ESP32 bật/tắt thực tế

### 1.2 Luồng hoạt động chi tiết từng bước

#### **BƯỚC 1: User tương tác trên Web UI**

**Vị trí**: `iot_ui/src/components/LightControl.jsx` (component hiển thị nút bật/tắt)

**Hành động**:
- User nhìn thấy nút "Bật" hoặc "Tắt" trên màn hình
- User click vào nút đó

**Code xử lý** (giả định trong LightControl):
```javascript
// Khi user click nút
const handleToggle = () => {
    const newIsOn = !light.isOn;  // Đảo trạng thái: true → false, false → true
    onLightUpdate(light.id, { isOn: newIsOn });  // Gọi callback từ App.jsx
}
```

**Giải thích**:
- `light.isOn` là trạng thái hiện tại của đèn (true = bật, false = tắt)
- `!light.isOn` đảo ngược trạng thái
- `onLightUpdate()` là hàm callback được truyền từ component cha (`App.jsx`)

---

#### **BƯỚC 2: Frontend xử lý và gọi API**

**Vị trí**: `iot_ui/src/App.jsx` → hàm `handleLightUpdate()`

**Chi tiết từng dòng code**:

```javascript
const handleLightUpdate = (lightId, updates) => {
    // 1. Tìm đèn hiện tại trong danh sách để lấy giá trị cũ
    const currentLight = lights.find(light => light.id === lightId);
    
    // 2. Xác định giá trị mới cho isOn và brightness
    const isOn = updates.isOn !== undefined 
        ? updates.isOn           // Nếu có truyền vào → dùng giá trị đó
        : (currentLight?.isOn ?? true);  // Nếu không → dùng giá trị hiện tại (hoặc mặc định true)
    
    const brightness = updates.brightness !== undefined
        ? updates.brightness
        : (currentLight?.brightness ?? 100);
    
    // 3. Gọi API để cập nhật đèn
    updateLight(lightId, isOn, brightness)
        .then((updatedLight) => {
            // 4. Khi API trả về thành công → cập nhật state
            const normalized = {
                ...updatedLight,
                isOn: updatedLight.isOn !== undefined
                    ? updatedLight.isOn
                    : (updatedLight.on ?? false),
            };
            
            // 5. Cập nhật danh sách đèn trong state
            setLights(
                lights.map((light) =>
                    light.id === lightId ? normalized : light
                )
            );
            
            // 6. Nếu đèn này đang được chọn để điều khiển → cập nhật selectedLight
            if (selectedLight && selectedLight.id === lightId) {
                setSelectedLight(normalized);
            }
        })
        .catch(err => {
            // 7. Nếu lỗi → hiển thị alert
            alert("Lỗi: " + errorMessage);
        });
};
```

**Giải thích từng phần**:

**Phần 1-2**: 
- Tìm đèn trong `lights` array (state hiện tại)
- Xác định giá trị `isOn` và `brightness` mới
- Nếu user chỉ truyền `{ isOn: true }` → `brightness` giữ nguyên giá trị cũ

**Phần 3**: 
- Gọi `updateLight()` từ `lightApi.js`
- Đây là hàm async → trả về Promise

**Phần 4-6**: 
- Khi Promise resolve (API thành công)
- Normalize data (đảm bảo `isOn` luôn có giá trị)
- Update `lights` state → React tự động re-render UI
- Update `selectedLight` nếu đang được chọn

**Phần 7**: 
- Nếu Promise reject (API lỗi) → hiển thị alert

---

#### **BƯỚC 3: API Client gửi HTTP Request**

**Vị trí**: `iot_ui/src/api/lightApi.js` → hàm `updateLight()`

**Code**:
```javascript
const updateLight = async (id, isOn, brightness) => {
    // Gọi GET request với query parameters
    const resp = await axios.get(`${BASE_URL}?id=${id}&isOn=${isOn}&brightness=${brightness}`);
    return resp.data;  // Trả về Light object từ server
}
```

**Giải thích**:
- `BASE_URL = "http://localhost:8080/api/v1/lights"`
- Ví dụ URL đầy đủ: `http://localhost:8080/api/v1/lights?id=1&isOn=true&brightness=100`
- `axios.get()` gửi HTTP GET request
- `await` đợi response từ server
- `resp.data` là JSON body được parse thành JavaScript object
- Return `Light` object: `{ id: 1, name: "LED", isOn: true, brightness: 100, ... }`

**Lưu ý**: 
- Dùng GET với query params (không phải PUT/PATCH) vì backend `lightSwitch()` dùng `@GetMapping`

---

#### **BƯỚC 4: Backend nhận HTTP Request**

**Vị trí**: `iot_backend/.../controller/LightController.java` → hàm `lightSwitch()`

**Annotation**:
```java
@GetMapping  // Nhận GET request
public ResponseEntity<?> lightSwitch(
    @RequestParam("isOn") Boolean isOn,      // Lấy từ query ?isOn=true
    @RequestParam("brightness") int brightness,  // Lấy từ query ?brightness=100
    @RequestParam("id") int lightId)        // Lấy từ query ?id=1
```

**Chi tiết từng bước trong hàm**:

**Bước 4.1: Tìm đèn trong database**
```java
Light light = this.lightRepository.findById(lightId).orElse(null);
```
- `lightRepository.findById(lightId)` → trả về `Optional<Light>`
- `.orElse(null)` → nếu không tìm thấy → trả về `null`
- **Kết quả**: `light` object hoặc `null`

**Bước 4.2: Kiểm tra đèn có tồn tại không**
```java
if (light == null) {
    log.warn("Light with id {} not found", lightId);
    return ResponseEntity.status(404).body(
        java.util.Map.of("error", "Light not found", "id", lightId));
}
```
- Nếu `light == null` → đèn không tồn tại
- Return HTTP 404 với JSON: `{"error": "Light not found", "id": 1}`
- Frontend nhận 404 → hiển thị error message

**Bước 4.3: Cập nhật trạng thái đèn**
```java
light.setBrightness(brightness);  // Ví dụ: setBrightness(100)
light.setOn(isOn);                 // Ví dụ: setOn(true)
```
- Cập nhật giá trị trong object `light` (trong memory)
- **Chưa lưu vào database** → chỉ thay đổi trong object

**Bước 4.4: Lưu vào database**
```java
this.lightRepository.save(light);
```
- `save()` thực hiện:
  - Nếu `light.id` đã tồn tại trong DB → **UPDATE** bảng `lights`
  - SQL tương đương: `UPDATE lights SET is_on = true, brightness = 100 WHERE id = 1`
- **Kết quả**: Database đã được cập nhật

**Bước 4.5: Gửi lệnh MQTT đến ESP32**
```java
String cmdTopic = "phu/iot/led/cmd";
String cmdMessage;
if (!light.getOn()) {
    cmdMessage = "OFF";  // Nếu tắt → gửi "OFF"
} else {
    cmdMessage = "B" + light.getBrightness();  // Nếu bật → gửi "B100"
}
```
- **Logic**: 
  - Nếu `isOn = false` → `cmdMessage = "OFF"`
  - Nếu `isOn = true` → `cmdMessage = "B" + brightness` (ví dụ: `"B100"`)

**Bước 4.6: Publish MQTT message**
```java
boolean published = mqttPublisher.publish(cmdTopic, cmdMessage);
```
- Gọi `MqttPublisher.publish("phu/iot/led/cmd", "B100")`
- **Chi tiết trong `MqttPublisher.publish()`**:
  1. Kiểm tra `mqttClient != null` và `mqttClient.isConnected()`
  2. Tạo `MqttMessage` với payload `"B100"`, QoS=1
  3. `mqttClient.publish("phu/iot/led/cmd", message)`
  4. MQTT broker nhận message và forward đến tất cả subscriber của topic `phu/iot/led/cmd`
- Return `true` nếu thành công, `false` nếu lỗi

**Bước 4.7: Return response về frontend**
```java
return ResponseEntity.ok(light);
```
- HTTP 200 OK với JSON body là `Light` object đã cập nhật
- Frontend nhận response → cập nhật UI

---

#### **BƯỚC 5: ESP32 nhận MQTT message**

**Vị trí**: Code Arduino trên ESP32 → hàm `onMqttMessage()`

**Chi tiết**:

**Bước 5.1: Callback được gọi**
```cpp
void onMqttMessage(char* topic, byte* payload, unsigned int length) {
    // Kiểm tra topic có phải "phu/iot/led/cmd" không
    if (strcmp(topic, mqtt_cmd) != 0) return;  // Nếu không phải → bỏ qua
```
- MQTT client library tự động gọi hàm này khi có message đến
- `topic` = `"phu/iot/led/cmd"`
- `payload` = byte array chứa `"OFF"` hoặc `"B100"`

**Bước 5.2: Parse message**
```cpp
char buf[32];
length = min(length, (unsigned int)(sizeof(buf)-1));
memcpy(buf, payload, length);
buf[length] = 0;  // Null-terminated string
String cmd = String(buf);
cmd.trim();
cmd.toUpperCase();  // "off" → "OFF", "b100" → "B100"
```

**Bước 5.3: Xử lý lệnh "OFF"**
```cpp
if (cmd == "OFF" || cmd == "0") {
    mode = MODE_MANUAL;        // Chuyển sang chế độ thủ công
    manualLedOn = false;       // Đặt cờ đèn = tắt
    client.publish(mqtt_ack, "OFF", true);  // Gửi ACK về broker
}
```

**Bước 5.4: Xử lý lệnh "B100" (bật với độ sáng)**
```cpp
else if (cmd[0] == 'B') {
    int value = cmd.substring(1).toInt();  // "B100" → 100
    value = constrain(value, 0, 100);      // Đảm bảo 0-100
    
    mode = MODE_MANUAL;                     // Chế độ thủ công
    manualLedOn = (value > 0);             // >0 thì bật, =0 thì tắt
    
    // Convert 0-100% → 0-255 (PWM value)
    manualLevel = map(value, 0, 100, 0, 255);  // 100 → 255
    
    client.publish(mqtt_ack, "B100", true);  // ACK
}
```

**Giải thích**:
- `cmd[0] == 'B'` → kiểm tra ký tự đầu là 'B'
- `cmd.substring(1)` → lấy phần sau 'B' (ví dụ: `"100"`)
- `.toInt()` → convert string → integer
- `map(value, 0, 100, 0, 255)` → ánh xạ 0-100% → 0-255 (giá trị PWM)
- `manualLevel` được lưu lại để dùng trong `loop()`

---

#### **BƯỚC 6: ESP32 điều khiển LED thực tế**

**Vị trí**: Code Arduino → hàm `loop()` (chạy liên tục)

**Chi tiết**:

**Bước 6.1: Chọn độ sáng theo mode**
```cpp
uint8_t bri;  // Biến lưu độ sáng cuối cùng (0-255)
if (mode == MODE_AUTO) {
    // Chế độ tự động: độ sáng theo cảm biến
    bri = bri_sensor;  // Đọc từ cảm biến ánh sáng
} else {
    // Chế độ thủ công: độ sáng theo lệnh MQTT/nút bấm
    bri = manualLedOn ? manualLevel : 0;
    // Nếu manualLedOn = true → dùng manualLevel (ví dụ: 255)
    // Nếu manualLedOn = false → bri = 0 (tắt)
}
```

**Bước 6.2: Áp dụng độ sáng lên LED**
```cpp
setBrightness(bri);
```

**Chi tiết trong `setBrightness()`**:
```cpp
void setBrightness(uint8_t bri) {
    uint8_t duty = INVERT ? (255 - bri) : bri;  // Nếu INVERT = false → duty = bri
    analogWrite(LED_PIN, duty);  // PWM: duty cycle = bri/255
}
```

**Giải thích**:
- `analogWrite(LED_PIN, duty)` → tạo PWM signal trên pin LED
- `duty` = 0 → LED tắt hoàn toàn
- `duty` = 255 → LED sáng tối đa
- `duty` = 128 → LED sáng 50%

**Kết quả**: LED trên ESP32 thay đổi độ sáng thực tế!

---

#### **BƯỚC 7: ESP32 gửi telemetry về backend**

**Vị trí**: Code Arduino → hàm `loop()` (mỗi 2 giây)

**Chi tiết**:

**Bước 7.1: Tạo JSON telemetry**
```cpp
unsigned long now = millis();
if (now - lastPub > PUBLISH_MS) {  // PUBLISH_MS = 2000 (2 giây)
    lastPub = now;
    
    char js[200];
    snprintf(js, sizeof(js),
        "{\"raw\":%d,\"ema\":%d,\"bri\":%u,\"mode\":\"%s\",\"manual_on\":%s}",
        raw, (int)raw_ema, bri,
        (mode == MODE_AUTO ? "AUTO" : "MANUAL"),
        manualLedOn ? "true" : "false");
```
- Ví dụ JSON: `{"raw":1507,"ema":1511,"bri":255,"mode":"MANUAL","manual_on":true}`

**Bước 7.2: Publish lên MQTT**
```cpp
client.publish(mqtt_topic, js, false);  // mqtt_topic = "phu/iot/led"
```
- Gửi JSON lên topic `phu/iot/led`
- MQTT broker forward đến tất cả subscriber (bao gồm backend)

---

#### **BƯỚC 8: Backend nhận telemetry và cập nhật database**

**Vị trí**: `iot_backend/.../mqtt/MqttSubscriber.java` → hàm `messageArrived()`

**Chi tiết**:

**Bước 8.1: Callback được gọi**
```java
@Override
public void messageArrived(String topic, MqttMessage message) {
    String payload = new String(message.getPayload());  // JSON string
    log.info("Received MQTT message from topic '{}': {}", topic, payload);
```
- MQTT client library tự động gọi khi có message đến topic đã subscribe

**Bước 8.2: Parse JSON**
```java
JsonNode root = objectMapper.readTree(payload);
int briRaw = root.path("bri").asInt(0);  // Lấy "bri": 255
boolean manualOn = root.path("manual_on").asBoolean(briRaw > 0);
```
- `objectMapper.readTree()` → parse JSON string thành `JsonNode`
- `root.path("bri")` → lấy field "bri" (0-255)
- `root.path("manual_on")` → lấy field "manual_on" (true/false)

**Bước 8.3: Convert brightness**
```java
int brightnessPercent = Math.max(0,
    Math.min(100, (int) Math.round(briRaw * 100.0 / 255.0)));
```
- Convert 0-255 → 0-100%
- Ví dụ: `briRaw = 255` → `brightnessPercent = 100`
- Ví dụ: `briRaw = 128` → `brightnessPercent = 50`

**Bước 8.4: Cập nhật database**
```java
lightRepository.findById(DEVICE_LIGHT_ID).ifPresent(light -> {
    Boolean oldOn = light.getOn();
    int oldBri = light.getBrightness();
    
    light.setOn(manualOn);              // Cập nhật isOn
    light.setBrightness(brightnessPercent);  // Cập nhật brightness
    lightRepository.save(light);         // Lưu vào database
    
    log.info("Updated light {} from MQTT telemetry: isOn {} -> {}, bri {} -> {}",
        DEVICE_LIGHT_ID, oldOn, manualOn, oldBri, brightnessPercent);
});
```
- Tìm đèn có `id = DEVICE_LIGHT_ID` (1)
- Cập nhật `isOn` và `brightness` từ telemetry
- `save()` → UPDATE database
- Log thay đổi để debug

**Kết quả**: Database đã được cập nhật với trạng thái thực tế từ ESP32!

---

#### **BƯỚC 9: Frontend polling cập nhật UI**

**Vị trí**: `iot_ui/src/App.jsx` → `useEffect()` với `setInterval`

**Chi tiết**:

**Bước 9.1: Polling định kỳ**
```javascript
useEffect(() => {
    // ... fetch lần đầu ...
    
    // Polling mỗi 3 giây
    const intervalId = setInterval(async () => {
        try {
            const data = await getList();  // GET /api/v1/lights/list
            const normalized = data.map(light => ({
                ...light,
                isOn: light.isOn !== undefined ? light.isOn : (light.on ?? false),
            }));
            setLights(normalized);  // Cập nhật state
        } catch (e) {
            console.debug("Background refresh lights failed:", e.message);
        }
    }, 3000);  // 3000ms = 3 giây
    
    return () => clearInterval(intervalId);  // Cleanup khi unmount
}, []);
```

**Bước 9.2: React re-render UI**
- Khi `setLights(normalized)` được gọi → `lights` state thay đổi
- React tự động re-render các component sử dụng `lights`
- `Dashboard` và `LightControl` hiển thị trạng thái mới

**Kết quả**: UI tự động cập nhật để khớp với trạng thái thực tế của đèn!

---

### 1.3 Tóm tắt luồng bật/tắt đèn

```
User click nút
    ↓
Frontend: handleLightUpdate()
    ↓
API: GET /api/v1/lights?id=1&isOn=true&brightness=100
    ↓
Backend: LightController.lightSwitch()
    ├─→ UPDATE database (isOn=true, brightness=100)
    └─→ MQTT publish: "B100" → topic "phu/iot/led/cmd"
         ↓
    ESP32: onMqttMessage()
         ├─→ Parse "B100" → manualLevel = 255
         └─→ loop() → setBrightness(255) → LED sáng
              ↓
         ESP32: Publish telemetry JSON → "phu/iot/led"
              ↓
    Backend: MqttSubscriber.messageArrived()
         └─→ UPDATE database (từ telemetry)
              ↓
    Frontend: Polling (3s) → GET /api/v1/lights/list
         └─→ Update UI với trạng thái mới
```

---

## 2. CHỨC NĂNG 2: ĐIỀU CHỈNH ĐỘ SÁNG ĐÈN

### 2.1 Tổng quan
**Mục đích**: User kéo slider độ sáng trên web → Đèn LED trên ESP32 thay đổi độ sáng thực tế

### 2.2 Luồng hoạt động chi tiết

#### **BƯỚC 1: User kéo slider**

**Vị trí**: `iot_ui/src/components/LightControl.jsx` (component có slider)

**Hành động**:
- User nhìn thấy slider (range input) với giá trị 0-100%
- User kéo slider từ 50% → 75%

**Code xử lý** (giả định):
```javascript
const handleBrightnessChange = (event) => {
    const newBrightness = parseInt(event.target.value);  // Lấy giá trị slider (0-100)
    onLightUpdate(light.id, { brightness: newBrightness });  // Gọi callback
}
```

**Giải thích**:
- `event.target.value` là giá trị slider (string, ví dụ: `"75"`)
- `parseInt()` convert thành integer: `75`
- `onLightUpdate()` được gọi với `{ brightness: 75 }` (không có `isOn`)

---

#### **BƯỚC 2-4: Giống như chức năng 1**

**Frontend xử lý** (`App.jsx`):
- `handleLightUpdate()` được gọi
- Xác định `isOn` = giá trị cũ (vì không truyền vào)
- Xác định `brightness` = `75` (từ slider)
- Gọi `updateLight(1, true, 75)` → API request

**Backend xử lý** (`LightController.lightSwitch()`):
- Nhận `isOn=true`, `brightness=75`, `id=1`
- UPDATE database: `brightness=75`
- Gửi MQTT: `"B75"` (vì `isOn=true`)

---

#### **BƯỚC 5: ESP32 nhận và xử lý "B75"**

**Chi tiết trong `onMqttMessage()`**:

```cpp
else if (cmd[0] == 'B') {
    int value = cmd.substring(1).toInt();  // "B75" → 75
    value = constrain(value, 0, 100);      // Đảm bảo 0-100
    
    mode = MODE_MANUAL;
    manualLedOn = (value > 0);             // 75 > 0 → true (bật)
    
    // Convert 75% → 191/255 (PWM value)
    manualLevel = map(value, 0, 100, 0, 255);
    // map(75, 0, 100, 0, 255) = (75 * 255) / 100 = 191.25 ≈ 191
}
```

**Giải thích**:
- `cmd.substring(1)` → `"75"` (bỏ ký tự 'B')
- `.toInt()` → `75`
- `map(75, 0, 100, 0, 255)` → `191` (75% của 255)
- `manualLevel = 191` → được lưu lại

---

#### **BƯỚC 6: ESP32 điều khiển LED với độ sáng mới**

**Trong `loop()`**:

```cpp
if (mode == MODE_MANUAL) {
    bri = manualLedOn ? manualLevel : 0;
    // manualLedOn = true, manualLevel = 191
    // → bri = 191
}
setBrightness(191);  // PWM duty = 191/255 ≈ 75%
```

**Kết quả**: LED sáng với độ sáng 75% (không phải 100% như trước)

---

#### **BƯỚC 7-9: Giống chức năng 1**

- ESP32 gửi telemetry với `"bri":191`
- Backend cập nhật database: `brightness=75`
- Frontend polling cập nhật UI: slider hiển thị 75%

---

### 2.3 Tóm tắt luồng điều chỉnh độ sáng

```
User kéo slider → 75%
    ↓
Frontend: handleLightUpdate(1, { brightness: 75 })
    ↓
API: GET /api/v1/lights?id=1&isOn=true&brightness=75
    ↓
Backend: LightController.lightSwitch()
    ├─→ UPDATE database (brightness=75)
    └─→ MQTT: "B75"
         ↓
    ESP32: Parse "B75" → manualLevel = 191
         └─→ setBrightness(191) → LED sáng 75%
              ↓
         Telemetry: {"bri":191}
              ↓
    Backend: UPDATE database (brightness=75)
              ↓
    Frontend: Polling → UI hiển thị slider = 75%
```

**Điểm khác biệt với bật/tắt**:
- User chỉ thay đổi `brightness`, không thay đổi `isOn`
- Backend vẫn gửi `"B75"` (không phải `"OFF"`)
- ESP32 vẫn bật đèn nhưng với độ sáng thấp hơn

---

## 3. CHỨC NĂNG 3: CHATBOT ĐIỀU KHIỂN ĐÈN

### 3.1 Tổng quan
**Mục đích**: User gõ/nói câu lệnh tiếng Việt → Chatbot hiểu và điều khiển đèn

### 3.2 Luồng hoạt động chi tiết (Ví dụ: "Bật đèn 80%")

#### **BƯỚC 1: User gõ câu lệnh**

**Vị trí**: `iot_ui/src/components/Chatbot.jsx`

**Hành động**:
- User mở chatbot window
- User gõ: `"Bật đèn 80%"`
- User bấm Enter hoặc button "Gửi"

**Code xử lý**:

```javascript
const sendMessage = async () => {
    const text = input.trim();  // "Bật đèn 80%"
    if (!text) return;  // Nếu rỗng → bỏ qua
    
    // 1. Thêm user message vào chat history
    const userMsg = { from: "user", text };
    setMessages((prev) => [...prev, userMsg]);
    
    // 2. Clear input field
    setInput("");
    
    // 3. Set loading state
    setLoading(true);
    
    // 4. Gọi API chatbot
    try {
        const resp = await axios.post("http://localhost:8080/api/v1/chat", {
            message: text  // { message: "Bật đèn 80%" }
        });
        
        // 5. Lấy câu trả lời
        const answer = resp.data?.answer || "Mình chưa hiểu lắm...";
        
        // 6. Thêm bot message vào chat history
        setMessages((prev) => [...prev, { from: "bot", text: answer }]);
    } catch (err) {
        // 7. Nếu lỗi → hiển thị error message
        setMessages((prev) => [...prev, {
            from: "bot",
            text: "Có lỗi khi gọi chatbot..."
        }]);
    } finally {
        setLoading(false);
    }
};
```

**Giải thích**:
- `setMessages()` → cập nhật state → React re-render chat window
- `axios.post()` → gửi HTTP POST request
- `await` → đợi response từ server
- `resp.data.answer` → câu trả lời từ chatbot

---

#### **BƯỚC 2: Backend nhận request và lấy danh sách đèn**

**Vị trí**: `iot_backend/.../controller/ChatController.java` → hàm `chat()`

**Chi tiết**:

```java
@PostMapping
public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
    // Bước 2.1: Lấy danh sách đèn hiện tại từ database
    List<Light> lights = lightRepository.findAll();
    // Ví dụ: lights = [Light{id=1, name="LED", type="bedroom", isOn=false, brightness=0}]
```

**Giải thích**:
- `lightRepository.findAll()` → SELECT * FROM lights
- Lấy tất cả đèn để đưa vào prompt cho Gemini
- Gemini cần biết trạng thái hiện tại để đưa ra lệnh phù hợp

---

#### **BƯỚC 3: Xây dựng prompt chi tiết cho Gemini**

**Chi tiết**:

```java
StringBuilder prompt = new StringBuilder();

// Phần 1: Giới thiệu vai trò
prompt.append("""
    Bạn là trợ lý điều khiển hệ thống đèn thông minh cho người dùng.
    Đây là danh sách các đèn hiện có (id, name, type, isOn, brightness):
    """);

// Phần 2: Liệt kê đèn
for (Light l : lights) {
    prompt.append(String.format(
        "- id=%d, name=%s, type=%s, isOn=%s, brightness=%d%n",
        l.getId(), l.getName(), l.getType(), l.getOn(), l.getBrightness()));
}
// Kết quả: "- id=1, name=LED, type=bedroom, isOn=false, brightness=0\n"

// Phần 3: Hướng dẫn format JSON
prompt.append("""
    Nhiệm vụ của bạn:
    - Phân tích câu lệnh.
    - Xác định hành động điều khiển đèn tương ứng.
    - CHỈ trả về MỘT JSON DUY NHẤT.
    
    JSON phải đúng cấu trúc:
    {
      "action": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE",
      "lightId": <id hoặc null>,
      "brightness": <0-100 hoặc null>,
      "scheduleAction": ...,
      "scheduleDelaySeconds": ...,
      "scheduleTime": ...,
      "reply": "<câu trả lời tiếng Việt>"
    }
    """);

// Phần 4: Ví dụ
prompt.append("""
    Một số ví dụ:
    - "Bật đèn phòng ngủ lên 80%" -> action=TURN_ON, lightId=1, brightness=80
    """);

// Phần 5: Câu lệnh user
prompt.append("\nCâu lệnh người dùng: \"")
    .append(request.getMessage())  // "Bật đèn 80%"
    .append("\"");
```

**Kết quả prompt** (ví dụ):
```
Bạn là trợ lý điều khiển hệ thống đèn thông minh cho người dùng.
Đây là danh sách các đèn hiện có:
- id=1, name=LED, type=bedroom, isOn=false, brightness=0

Nhiệm vụ của bạn:
- Phân tích câu lệnh.
- Xác định hành động điều khiển đèn tương ứng.
- CHỈ trả về MỘT JSON DUY NHẤT.

JSON phải đúng cấu trúc:
{
  "action": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE",
  ...
}

Câu lệnh người dùng: "Bật đèn 80%"
```

**Giải thích**:
- Prompt rất chi tiết để Gemini hiểu đúng nhiệm vụ
- Đưa context (danh sách đèn) để Gemini biết đèn nào đang tắt/bật
- Đưa ví dụ cụ thể để Gemini học pattern
- Yêu cầu trả về JSON với format cụ thể

---

#### **BƯỚC 4: Gọi Gemini API**

**Vị trí**: `iot_backend/.../service/GeminiService.java` → hàm `getGeminiResponse()`

**Chi tiết**:

```java
public String getGeminiResponse(String prompt) {
    // Bước 4.1: Xây dựng URL với API key
    String url = GEMINI_URL + "?key=" + apiKey;
    // "https://generativelanguage.googleapis.com/v1/models/gemini-2.5-flash:generateContent?key=AIzaSy..."
    
    // Bước 4.2: Xây dựng request body (JSON)
    Map<String, Object> body = Map.of(
        "contents", List.of(
            Map.of("parts", List.of(
                Map.of("text", prompt)))));
    // {
    //   "contents": [
    //     {
    //       "parts": [
    //         { "text": "<prompt dài>" }
    //       ]
    //     }
    //   ]
    // }
    
    // Bước 4.3: Tạo HTTP headers
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    
    // Bước 4.4: Tạo HTTP entity
    HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
    
    // Bước 4.5: Gửi POST request
    ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
    // Đợi response từ Google server (có thể mất vài trăm ms đến vài giây)
```

**Giải thích**:
- `restTemplate.exchange()` → gửi HTTP POST request
- `await` (trong Java là blocking call) → đợi response
- Response là JSON được parse thành `Map` object

**Bước 4.6: Parse response từ Gemini**

```java
// Response structure từ Gemini:
// {
//   "candidates": [
//     {
//       "content": {
//         "parts": [
//           { "text": "{\"action\":\"TURN_ON\",\"lightId\":1,\"brightness\":80,\"reply\":\"Đã bật đèn...\"}" }
//         ]
//       }
//     }
//   ]
// }

Object candidatesObj = resp.getBody().get("candidates");
List<?> candidates = (List<?>) candidatesObj;
Map<?, ?> firstCandidate = (Map<?, ?>) candidates.get(0);
Map<?, ?> content = (Map<?, ?>) firstCandidate.get("content");
List<?> parts = (List<?>) content.get("parts");
Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);
Object text = firstPart.get("text");
// text = "{\"action\":\"TURN_ON\",\"lightId\":1,\"brightness\":80,\"reply\":\"Đã bật đèn...\"}"

return text != null ? text.toString() : "";
```

**Kết quả**: Trả về string JSON từ Gemini

---

#### **BƯỚC 5: Làm sạch output từ Gemini**

**Vị trí**: `ChatController.sanitizeGeminiOutput()`

**Chi tiết**:

```java
private String sanitizeGeminiOutput(String raw) {
    // raw có thể là:
    // "```json\n{...}\n```"  hoặc  "{...}"
    
    if (raw == null) return "";
    String s = raw.trim();
    
    // Nếu bắt đầu bằng ``` (markdown code block)
    if (s.startsWith("```")) {
        // Tìm dòng đầu tiên (chứa ``` hoặc ```json)
        int firstNewline = s.indexOf('\n');
        if (firstNewline != -1 && firstNewline + 1 < s.length()) {
            s = s.substring(firstNewline + 1);  // Bỏ dòng đầu
        }
        
        // Tìm ``` cuối cùng
        int lastFence = s.lastIndexOf("```");
        if (lastFence != -1) {
            s = s.substring(0, lastFence);  // Bỏ phần sau ```
        }
    }
    
    return s.trim();
}
```

**Ví dụ**:
- Input: `"```json\n{\"action\":\"TURN_ON\"}\n```"`
- Output: `"{\"action\":\"TURN_ON\"}"`

**Lý do**: Gemini đôi khi trả về JSON trong markdown code block, cần loại bỏ để parse được

---

#### **BƯỚC 6: Parse JSON thành Command object**

**Chi tiết**:

```java
String finalReply = cleaned;  // Fallback nếu parse lỗi

try {
    // Parse JSON string → Command object
    Command cmd = objectMapper.readValue(cleaned, Command.class);
    // cleaned = "{\"action\":\"TURN_ON\",\"lightId\":1,\"brightness\":80,\"reply\":\"Đã bật đèn...\"}"
    // cmd = Command{action="TURN_ON", lightId=1, brightness=80, reply="Đã bật đèn...", ...}
    
    log.info("Parsed command from Gemini: {}", cmd);
```

**Giải thích**:
- `objectMapper.readValue()` → Jackson library parse JSON string thành Java object
- Nếu JSON đúng format → `cmd` object được tạo thành công
- Nếu JSON sai format → throw `JsonProcessingException`

**Command object sau khi parse**:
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

---

#### **BƯỚC 7: Thực thi lệnh từ Gemini**

**Vị trí**: `ChatController.executeCommand()`

**Chi tiết từng bước**:

**Bước 7.1: Lấy các giá trị từ Command**
```java
String action = cmd.getAction();           // "TURN_ON"
Integer lightId = cmd.getLightId();        // 1
Integer brightness = cmd.getBrightness();  // 80
```

**Bước 7.2: Tự động chọn lightId nếu null**
```java
if (lightId == null) {
    List<Light> allLights = lightRepository.findAll();
    if (allLights.size() == 1) {
        lightId = allLights.get(0).getId();  // Tự động chọn đèn duy nhất
        log.info("Tự động chọn đèn duy nhất với id={}", lightId);
    } else {
        log.warn("Không thể tự động chọn. Bỏ qua điều khiển đèn.");
        return;  // Nếu có nhiều đèn → không thể tự chọn
    }
}
```

**Bước 7.3: Thực thi hành động ngay lập tức**
```java
if (action != null && !"NONE".equalsIgnoreCase(action)) {
    if ("TURN_ON".equalsIgnoreCase(action)) {
        int bri = brightness != null ? brightness : 80;  // brightness=80
        lightController.lightSwitch(true, bri, lightId);
        // Gọi: lightController.lightSwitch(true, 80, 1)
    }
    // ... các action khác
}
```

**Giải thích**:
- `lightController.lightSwitch(true, 80, 1)` → **gọi nội bộ** (không qua HTTP)
- Hàm này sẽ:
  1. UPDATE database: `isOn=true`, `brightness=80`
  2. Gửi MQTT: `"B80"` lên topic `phu/iot/led/cmd`

**Từ đây, luồng giống hệt chức năng 1 và 2**:
- ESP32 nhận MQTT `"B80"`
- ESP32 điều khiển LED với độ sáng 80%
- ESP32 gửi telemetry về backend
- Backend cập nhật database
- Frontend polling cập nhật UI

---

#### **BƯỚC 8: Lấy câu trả lời và trả về frontend**

**Chi tiết**:

```java
// Nếu parse JSON thành công
if (cmd.getReply() != null && !cmd.getReply().isBlank()) {
    finalReply = cmd.getReply();  // "Đã bật đèn LED phòng ngủ lên 80%."
}

// Tạo response
ChatResponse resp = new ChatResponse();
resp.setAnswer(finalReply);
return ResponseEntity.ok(resp);
// HTTP 200 với body: {"answer": "Đã bật đèn LED phòng ngủ lên 80%."}
```

**Nếu parse JSON lỗi**:
```java
catch (Exception e) {
    log.warn("Không parse được JSON từ Gemini, trả về text.");
    // finalReply vẫn = cleaned (raw text từ Gemini)
}
```

---

#### **BƯỚC 9: Frontend hiển thị câu trả lời**

**Chi tiết**:

```javascript
const resp = await axios.post("http://localhost:8080/api/v1/chat", {
    message: text
});

const answer = resp.data?.answer || "Mình chưa hiểu lắm...";
// answer = "Đã bật đèn LED phòng ngủ lên 80%."

// Thêm bot message vào chat history
setMessages((prev) => [...prev, { from: "bot", text: answer }]);
```

**Kết quả**: 
- Chat window hiển thị:
  - User: "Bật đèn 80%"
  - Bot: "Đã bật đèn LED phòng ngủ lên 80%."
- UI tự động cập nhật (nhờ polling) → đèn hiển thị trạng thái mới

---

### 3.3 Luồng chatbot với hẹn giờ (Ví dụ: "Bật đèn, sau 10 giây tắt")

#### **Khác biệt so với luồng trên**:

**Bước 7: Thực thi lệnh (có thêm hẹn giờ)**

```java
// Bước 7.3: Thực thi ngay
if ("TURN_ON".equalsIgnoreCase(action)) {
    lightController.lightSwitch(true, 100, lightId);  // Bật đèn ngay
}

// Bước 7.4: Lên lịch hẹn giờ
if (scheduleAction != null && scheduleDelaySeconds != null && scheduleDelaySeconds > 0) {
    // scheduleAction = "TURN_OFF"
    // scheduleDelaySeconds = 10
    
    final Integer scheduledLightId = lightId;  // 1
    final String finalScheduleAction = scheduleAction;  // "TURN_OFF"
    final Integer finalScheduleDelaySeconds = scheduleDelaySeconds;  // 10
    
    // Lên lịch task sau 10 giây
    scheduler.schedule(() -> {
        log.info("Thực thi scheduleAction={} sau {} giây", finalScheduleAction, finalScheduleDelaySeconds);
        
        if ("TURN_OFF".equalsIgnoreCase(finalScheduleAction)) {
            lightController.lightSwitch(false, 0, scheduledLightId);
            // Sau 10 giây → gọi lightSwitch() để tắt đèn
        }
    }, 10, TimeUnit.SECONDS);
    
    log.info("Đã lên lịch scheduleAction={} sau {} giây", finalScheduleAction, finalScheduleDelaySeconds);
}
```

**Giải thích**:
- `scheduler.schedule(Runnable, delay, TimeUnit)` → lên lịch task
- Sau 10 giây, lambda function tự động chạy
- Lambda gọi `lightController.lightSwitch(false, 0, 1)` → tắt đèn
- Từ đây luồng giống chức năng 1 (tắt đèn)

---

### 3.4 Luồng chatbot với hẹn giờ theo mốc thời gian (Ví dụ: "Bật đèn lúc 11 giờ đêm rồi tắt")

#### **Khác biệt**:

**Bước 7: Tính toán số giây từ mốc thời gian**

```java
// Gemini trả về:
// scheduleTime = "23:00"
// scheduleDelaySeconds = null

if (scheduleDelaySeconds == null && scheduleTime != null && !scheduleTime.isBlank()) {
    ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
    ZonedDateTime now = ZonedDateTime.now(zone);
    // Ví dụ: now = 2025-12-03T22:15:00+07:00
    
    // Parse "23:00"
    LocalTime lt = LocalTime.parse("23:00");  // 23:00:00
    LocalDate today = now.toLocalDate();      // 2025-12-03
    ZonedDateTime targetTime = ZonedDateTime.of(today, lt, zone);
    // targetTime = 2025-12-03T23:00:00+07:00
    
    // Kiểm tra: nếu đã qua giờ đó hôm nay → chuyển sang ngày mai
    if (targetTime.isBefore(now)) {
        targetTime = targetTime.plusDays(1);  // 2025-12-04T23:00:00+07:00
    }
    
    // Tính số giây chờ
    long delaySeconds = Duration.between(now, targetTime).getSeconds();
    // Duration.between(22:15, 23:00) = 45 phút = 2700 giây
    
    if (delaySeconds > 0 && delaySeconds < Integer.MAX_VALUE) {
        scheduleDelaySeconds = (int) delaySeconds;  // 2700
    }
}

// Sau đó lên lịch như bình thường với scheduleDelaySeconds = 2700
scheduler.schedule(() -> {
    lightController.lightSwitch(false, 0, lightId);
}, 2700, TimeUnit.SECONDS);
```

**Giải thích**:
- Parse `"23:00"` thành `LocalTime`
- Ghép với ngày hôm nay và timezone `Asia/Ho_Chi_Minh`
- Tính `Duration.between(now, targetTime)` → số giây
- Lên lịch với số giây đó

---

### 3.5 Tóm tắt luồng chatbot

```
User gõ: "Bật đèn 80%"
    ↓
Frontend: POST /api/v1/chat { message: "Bật đèn 80%" }
    ↓
Backend: ChatController.chat()
    ├─→ Lấy danh sách đèn từ DB
    ├─→ Xây prompt chi tiết
    ├─→ Gọi GeminiService.getGeminiResponse()
    │      ↓
    │   Gemini API (Google)
    │      ↓
    │   Response: JSON string
    │      ↓
    ├─→ sanitizeGeminiOutput() → loại bỏ ```json
    ├─→ Parse JSON → Command object
    ├─→ executeCommand()
    │      ├─→ lightController.lightSwitch(true, 80, 1) [nội bộ]
    │      │      ├─→ UPDATE database
    │      │      └─→ MQTT: "B80"
    │      │            ↓
    │      │         ESP32: Điều khiển LED 80%
    │      │            ↓
    │      │         Telemetry → Backend → DB
    │      │            ↓
    │      │         Frontend polling → UI update
    │      │
    │      └─→ (Nếu có hẹn giờ) scheduler.schedule(...)
    │
    └─→ Return: {"answer": "Đã bật đèn..."}
         ↓
Frontend: Hiển thị câu trả lời trong chat window
```

---

## 4. SO SÁNH 3 CHỨC NĂNG

| Đặc điểm | Bật/Tắt | Điều chỉnh độ sáng | Chatbot |
|----------|---------|-------------------|---------|
| **Input từ user** | Click nút | Kéo slider | Gõ câu lệnh |
| **API endpoint** | GET /api/v1/lights | GET /api/v1/lights | POST /api/v1/chat |
| **Backend xử lý** | LightController | LightController | ChatController → Gemini → LightController |
| **MQTT message** | "OFF" hoặc "B100" | "B75" | "B80" (từ chatbot) |
| **ESP32 xử lý** | Giống nhau | Giống nhau | Giống nhau |
| **Telemetry** | Giống nhau | Giống nhau | Giống nhau |
| **UI update** | Polling 3s | Polling 3s | Polling 3s |
| **Độ trễ** | ~100-500ms | ~100-500ms | ~1-3 giây (do gọi Gemini) |
| **Hẹn giờ** | ❌ Không | ❌ Không | ✅ Có |

---

## 5. ĐIỂM QUAN TRỌNG CẦN NHỚ

### 5.1 Luồng chung cho tất cả chức năng

1. **User tương tác** (UI hoặc chatbot)
2. **Frontend gọi API** (HTTP request)
3. **Backend xử lý** (cập nhật database + gửi MQTT)
4. **ESP32 nhận MQTT** (parse command và điều khiển LED)
5. **ESP32 gửi telemetry** (JSON về backend)
6. **Backend cập nhật database** (từ telemetry)
7. **Frontend polling** (cập nhật UI)

### 5.2 Database là source of truth

- Database luôn chứa trạng thái **chính xác nhất** của đèn
- MQTT chỉ là cơ chế điều khiển, không phải storage
- Frontend polling database để đồng bộ UI

### 5.3 MQTT là cơ chế điều khiển

- Backend → ESP32: Command (`"OFF"`, `"B75"`)
- ESP32 → Backend: Telemetry (JSON với `bri`, `manual_on`, ...)
- MQTT broker là trung gian, không lưu trữ state

### 5.4 Chatbot là lớp abstraction

- Chatbot **không thay thế** logic điều khiển đèn
- Chatbot chỉ **chuyển đổi** ngôn ngữ tự nhiên → lệnh → gọi logic hiện có
- Tất cả đều đi qua `LightController.lightSwitch()` cuối cùng

---

## KẾT LUẬN

Ba chức năng này đều có **luồng chung**:
1. User input → Frontend API call
2. Backend xử lý → Database + MQTT
3. ESP32 nhận → Điều khiển LED
4. ESP32 gửi telemetry → Backend cập nhật DB
5. Frontend polling → UI update

**Khác biệt chính**:
- **Bật/tắt & Điều chỉnh độ sáng**: Input trực tiếp từ UI, xử lý nhanh
- **Chatbot**: Input là ngôn ngữ tự nhiên, cần AI để parse, có thể hẹn giờ, xử lý chậm hơn

Tất cả đều **tái sử dụng** cùng một logic điều khiển đèn (`LightController.lightSwitch()`), đảm bảo consistency và dễ maintain.

