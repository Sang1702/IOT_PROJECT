# LUỒNG HOẠT ĐỘNG WEB DASHBOARD + AI CHATBOT ĐIỀU KHIỂN ĐÈN

## 📋 TỔNG QUAN HỆ THỐNG

Hệ thống có **2 cách điều khiển đèn**:
1. **Web Dashboard** - Điều khiển bằng nút bấm và slider (giao diện trực quan)
2. **AI Chatbot** - Điều khiển bằng câu lệnh tiếng Việt (giao diện chat)

Cả 2 cách đều:
- ✅ Điều khiển cùng một đèn LED trên ESP32
- ✅ Cập nhật cùng một database
- ✅ Gửi lệnh qua cùng một kênh MQTT
- ✅ Tự động đồng bộ trạng thái với nhau

---

## 🎯 PHẦN 1: WEB DASHBOARD ĐIỀU KHIỂN ĐÈN

### 1.1 Cấu trúc Web Dashboard

```
┌─────────────────────────────────────────┐
│         WEB DASHBOARD (React)            │
├─────────────────────────────────────────┤
│  ┌──────────┐  ┌────────────────────┐  │
│  │ Sidebar  │  │   Main Content     │  │
│  │          │  │                    │  │
│  │ - User   │  │  ┌──────────────┐  │  │
│  │ - Lights │  │  │  Dashboard   │  │  │
│  │   List   │  │  │  (Tổng quan) │  │  │
│  │          │  │  └──────────────┘  │  │
│  │          │  │                    │  │
│  │          │  │  ┌──────────────┐  │  │
│  │          │  │  │LightControl  │  │  │
│  │          │  │  │ (Điều khiển) │  │  │
│  │          │  │  └──────────────┘  │  │
│  └──────────┘  └────────────────────┘  │
│                    ┌──────────────┐    │
│                    │   Chatbot    │    │
│                    │  (Góc phải)  │    │
│                    └──────────────┘    │
└─────────────────────────────────────────┘
```

### 1.2 Luồng hoạt động Dashboard (Ví dụ: User bật đèn)

#### **BƯỚC 1: User mở trang web**

**Vị trí**: `iot_ui/src/App.jsx`

**Hành động**:
- User mở trình duyệt → truy cập `http://localhost:3000`
- React app khởi động → component `App` được render

**Code tự động chạy**:
```javascript
useEffect(() => {
    // 1. Tải danh sách đèn lần đầu
    fetchLights(true);
    
    // 2. Polling mỗi 3 giây để đồng bộ
    const intervalId = setInterval(async () => {
        const data = await getList();  // GET /api/v1/lights/list
        setLights(data);  // Cập nhật state
    }, 3000);
    
    return () => clearInterval(intervalId);
}, []);
```

**Kết quả**:
- Gọi API `GET /api/v1/lights/list` → lấy danh sách đèn từ database
- Hiển thị danh sách đèn trên Dashboard
- Tự động polling mỗi 3 giây để cập nhật trạng thái mới nhất

---

#### **BƯỚC 2: User xem Dashboard**

**Vị trí**: `iot_ui/src/components/Dashboard.jsx`

**Hiển thị**:
- **Thống kê**: Tổng số đèn, số đèn đang bật
- **Danh sách đèn**: Tên, trạng thái (bật/tắt), độ sáng
- **Nút "Điều khiển"** cho mỗi đèn

**Ví dụ hiển thị**:
```
┌─────────────────────────────────┐
│  Dashboard                      │
├─────────────────────────────────┤
│  💡 Tổng số đèn: 1              │
│  🔆 Đèn đang bật: 0             │
│                                 │
│  Đèn của bạn:                   │
│  ┌───────────────────────────┐ │
│  │ 🛏️ LED                    │ │
│  │    Đang tắt               │ │
│  │    [Điều khiển]           │ │
│  └───────────────────────────┘ │
└─────────────────────────────────┘
```

---

#### **BƯỚC 3: User click "Điều khiển"**

**Vị trí**: `Dashboard.jsx` → `onLightSelect(light)`

**Hành động**:
- User click nút "Điều khiển" trên đèn LED
- Gọi callback `onLightSelect(light)`

**Code xử lý** (trong `App.jsx`):
```javascript
const handleLightSelect = (light) => {
    setSelectedLight(light);           // Lưu đèn được chọn
    setCurrentView("light-control");   // Chuyển sang màn hình điều khiển
};
```

**Kết quả**:
- Màn hình chuyển từ Dashboard → LightControl
- Hiển thị giao diện điều khiển cho đèn đã chọn

---

#### **BƯỚC 4: User thấy màn hình điều khiển**

**Vị trí**: `iot_ui/src/components/LightControl.jsx`

**Hiển thị**:
- **Nút bật/tắt**: Toggle switch
- **Slider độ sáng**: 0-100%
- **Nút tăng/giảm**: +10% / -10%

**Ví dụ**:
```
┌─────────────────────────────────┐
│  Điều khiển đèn: LED            │
├─────────────────────────────────┤
│  ┌───────────────────────────┐ │
│  │  [Bật/Tắt]                │ │
│  └───────────────────────────┘ │
│                                 │
│  Độ sáng: 0%                    │
│  ────────────────●────────────  │
│  0%              50%           100%│
│                                 │
│  [ -10% ]  [ +10% ]             │
└─────────────────────────────────┘
```

---

#### **BƯỚC 5: User click nút "Bật"**

**Vị trí**: `LightControl.jsx` → `handleToggle()`

**Code xử lý**:
```javascript
const handleToggle = () => {
    // Đảo trạng thái: false → true
    onLightUpdate(light.id, { isOn: !light.isOn });
    // Gọi: onLightUpdate(1, { isOn: true })
};
```

**Giải thích**:
- `light.isOn` = `false` (đèn đang tắt)
- `!light.isOn` = `true` (đảo ngược)
- Gọi `onLightUpdate()` → callback từ `App.jsx`

---

#### **BƯỚC 6: App.jsx xử lý cập nhật**

**Vị trí**: `App.jsx` → `handleLightUpdate()`

**Code chi tiết**:
```javascript
const handleLightUpdate = (lightId, updates) => {
    // 1. Tìm đèn hiện tại
    const currentLight = lights.find(light => light.id === lightId);
    
    // 2. Xác định giá trị mới
    const isOn = updates.isOn !== undefined 
        ? updates.isOn           // Có truyền vào → dùng giá trị đó (true)
        : currentLight?.isOn;    // Không có → dùng giá trị cũ
    
    const brightness = updates.brightness !== undefined
        ? updates.brightness
        : currentLight?.brightness ?? 100;  // Mặc định 100%
    
    // 3. Gọi API để cập nhật
    updateLight(lightId, isOn, brightness)
        .then((updatedLight) => {
            // 4. Cập nhật state → React tự động re-render UI
            setLights(lights.map(light => 
                light.id === lightId ? updatedLight : light
            ));
        })
        .catch(err => {
            alert("Lỗi: " + err.message);
        });
};
```

**Giải thích**:
- `updates = { isOn: true }` (từ LightControl)
- `isOn = true` (dùng giá trị truyền vào)
- `brightness = 100` (mặc định vì không truyền vào)
- Gọi `updateLight(1, true, 100)`

---

#### **BƯỚC 7: API Client gửi HTTP Request**

**Vị trí**: `iot_ui/src/api/lightApi.js`

**Code**:
```javascript
const updateLight = async (id, isOn, brightness) => {
    const resp = await axios.get(
        `${BASE_URL}?id=${id}&isOn=${isOn}&brightness=${brightness}`
    );
    // GET http://localhost:8080/api/v1/lights?id=1&isOn=true&brightness=100
    return resp.data;
};
```

**Kết quả**:
- Gửi HTTP GET request đến backend
- Backend xử lý và trả về Light object đã cập nhật

---

#### **BƯỚC 8: Backend xử lý (LightController)**

**Vị trí**: `iot_backend/.../controller/LightController.java`

**Chi tiết**:
```java
@GetMapping
public ResponseEntity<?> lightSwitch(
    @RequestParam("isOn") Boolean isOn,      // true
    @RequestParam("brightness") int brightness,  // 100
    @RequestParam("id") int lightId)       // 1
{
    // 1. Tìm đèn trong database
    Light light = lightRepository.findById(lightId).orElse(null);
    
    // 2. Cập nhật trạng thái
    light.setOn(true);
    light.setBrightness(100);
    
    // 3. Lưu vào database
    lightRepository.save(light);
    // SQL: UPDATE lights SET is_on = true, brightness = 100 WHERE id = 1
    
    // 4. Gửi MQTT command
    String cmdMessage = "B" + light.getBrightness();  // "B100"
    mqttPublisher.publish("phu/iot/led/cmd", cmdMessage);
    
    // 5. Return response
    return ResponseEntity.ok(light);
}
```

**Kết quả**:
- ✅ Database đã cập nhật: `isOn=true`, `brightness=100`
- ✅ MQTT message `"B100"` đã được gửi đến ESP32

---

#### **BƯỚC 9: ESP32 nhận và điều khiển LED**

**Luồng**:
1. ESP32 nhận MQTT message `"B100"` từ topic `phu/iot/led/cmd`
2. Parse command → `manualLevel = 255` (100% = 255/255)
3. `setBrightness(255)` → LED sáng 100%
4. ESP32 gửi telemetry JSON về backend mỗi 2 giây

**Telemetry**:
```json
{
  "raw": 1507,
  "ema": 1511,
  "bri": 255,
  "mode": "MANUAL",
  "manual_on": true
}
```

---

#### **BƯỚC 10: Backend nhận telemetry và cập nhật database**

**Vị trí**: `iot_backend/.../mqtt/MqttSubscriber.java`

**Chi tiết**:
```java
@Override
public void messageArrived(String topic, MqttMessage message) {
    // Parse JSON từ ESP32
    JsonNode root = objectMapper.readTree(payload);
    int briRaw = root.path("bri").asInt();  // 255
    boolean manualOn = root.path("manual_on").asBoolean();  // true
    
    // Convert 0-255 → 0-100%
    int brightnessPercent = (int) Math.round(briRaw * 100.0 / 255.0);  // 100
    
    // Cập nhật database
    lightRepository.findById(1).ifPresent(light -> {
        light.setOn(true);
        light.setBrightness(100);
        lightRepository.save(light);
    });
}
```

**Kết quả**: Database đã được cập nhật với trạng thái thực tế từ ESP32

---

#### **BƯỚC 11: Frontend polling cập nhật UI**

**Vị trí**: `App.jsx` → `useEffect()` polling

**Chi tiết**:
```javascript
// Mỗi 3 giây tự động chạy
setInterval(async () => {
    const data = await getList();  // GET /api/v1/lights/list
    setLights(data);  // Cập nhật state
}, 3000);
```

**Kết quả**:
- Frontend gọi API → nhận trạng thái mới từ database
- React re-render → UI hiển thị đèn đã bật, độ sáng 100%

---

### 1.3 Tóm tắt luồng Dashboard

```
User click "Bật đèn"
    ↓
LightControl.handleToggle()
    ↓
App.handleLightUpdate(1, { isOn: true })
    ↓
API: GET /api/v1/lights?id=1&isOn=true&brightness=100
    ↓
Backend: LightController.lightSwitch()
    ├─→ UPDATE database (isOn=true, brightness=100)
    └─→ MQTT: "B100" → ESP32
         ↓
    ESP32: Điều khiển LED sáng 100%
         ↓
    ESP32: Telemetry JSON → Backend
         ↓
    Backend: MqttSubscriber → UPDATE database
         ↓
    Frontend: Polling (3s) → GET /api/v1/lights/list
         └─→ UI hiển thị đèn đã bật
```

---

## 🤖 PHẦN 2: AI CHATBOT ĐIỀU KHIỂN ĐÈN

### 2.1 Cấu trúc Chatbot

```
┌─────────────────────────────────┐
│      CHATBOT WINDOW             │
├─────────────────────────────────┤
│  💡 Chatbot điều khiển đèn      │
│  Gõ lệnh bằng tiếng Việt        │
├─────────────────────────────────┤
│  Bot: Xin chào! Mình có thể... │
│                                 │
│  User: Bật đèn 80%              │
│                                 │
│  Bot: Đang suy nghĩ...         │
│  Bot: Đã bật đèn LED lên 80%   │
├─────────────────────────────────┤
│  [Nhập lệnh...] [Gửi]          │
└─────────────────────────────────┘
```

### 2.2 Luồng hoạt động Chatbot (Ví dụ: "Bật đèn 80%")

#### **BƯỚC 1: User gõ câu lệnh**

**Vị trí**: `iot_ui/src/components/Chatbot.jsx`

**Hành động**:
- User mở chatbot window (góc phải dưới màn hình)
- User gõ: `"Bật đèn 80%"`
- User bấm Enter hoặc button "Gửi"

**Code xử lý**:
```javascript
const sendMessage = async () => {
    const text = input.trim();  // "Bật đèn 80%"
    if (!text) return;
    
    // 1. Thêm user message vào chat
    setMessages((prev) => [...prev, { from: "user", text }]);
    
    // 2. Clear input
    setInput("");
    
    // 3. Set loading
    setLoading(true);
    
    // 4. Gọi API chatbot
    const resp = await axios.post("http://localhost:8080/api/v1/chat", {
        message: text
    });
    
    // 5. Hiển thị câu trả lời
    const answer = resp.data?.answer || "Mình chưa hiểu...";
    setMessages((prev) => [...prev, { from: "bot", text: answer }]);
    
    setLoading(false);
};
```

**Kết quả**:
- Chat window hiển thị: `User: "Bật đèn 80%"`
- Hiển thị: `Bot: "Đang suy nghĩ..."`
- Gửi HTTP POST request đến backend

---

#### **BƯỚC 2: Backend nhận request**

**Vị trí**: `iot_backend/.../controller/ChatController.java`

**Chi tiết**:
```java
@PostMapping
public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
    // request.getMessage() = "Bật đèn 80%"
    
    // 1. Lấy danh sách đèn hiện tại
    List<Light> lights = lightRepository.findAll();
    // lights = [Light{id=1, name="LED", isOn=false, brightness=0}]
```

**Mục đích**: Đưa thông tin đèn vào prompt cho Gemini

---

#### **BƯỚC 3: Xây dựng prompt cho Gemini**

**Chi tiết**:
```java
StringBuilder prompt = new StringBuilder();

// Phần 1: Giới thiệu vai trò
prompt.append("""
    Bạn là trợ lý điều khiển hệ thống đèn thông minh.
    Đây là danh sách các đèn hiện có:
    - id=1, name=LED, type=bedroom, isOn=false, brightness=0
    """);

// Phần 2: Hướng dẫn format JSON
prompt.append("""
    Nhiệm vụ: Phân tích câu lệnh và trả về JSON:
    {
      "action": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE",
      "lightId": <id hoặc null>,
      "brightness": <0-100 hoặc null>,
      "reply": "<câu trả lời tiếng Việt>"
    }
    """);

// Phần 3: Ví dụ
prompt.append("""
    Ví dụ:
    - "Bật đèn phòng ngủ lên 80%" -> 
      {"action":"TURN_ON","lightId":1,"brightness":80,"reply":"Đã bật đèn..."}
    """);

// Phần 4: Câu lệnh user
prompt.append("\nCâu lệnh người dùng: \"")
    .append(request.getMessage())  // "Bật đèn 80%"
    .append("\"");
```

**Kết quả**: Prompt hoàn chỉnh được gửi đến Gemini API

---

#### **BƯỚC 4: Gọi Gemini API**

**Vị trí**: `iot_backend/.../service/GeminiService.java`

**Chi tiết**:
```java
public String getGeminiResponse(String prompt) {
    // 1. Xây dựng URL
    String url = "https://generativelanguage.googleapis.com/v1/models/gemini-2.5-flash:generateContent?key=" + apiKey;
    
    // 2. Xây dựng request body
    Map<String, Object> body = Map.of(
        "contents", List.of(
            Map.of("parts", List.of(
                Map.of("text", prompt)))));
    
    // 3. Gửi POST request
    ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
    
    // 4. Parse response
    // Response structure:
    // {
    //   "candidates": [{
    //     "content": {
    //       "parts": [{
    //         "text": "{\"action\":\"TURN_ON\",\"lightId\":1,\"brightness\":80,\"reply\":\"Đã bật đèn...\"}"
    //       }]
    //     }
    //   }]
    // }
    
    Object text = ((Map<?, ?>) ((List<?>) ((Map<?, ?>) ((List<?>) resp.getBody().get("candidates")).get(0)).get("content")).get("parts")).get(0)).get("text");
    
    return text.toString();
}
```

**Kết quả**: Nhận JSON string từ Gemini:
```json
{
  "action": "TURN_ON",
  "lightId": 1,
  "brightness": 80,
  "reply": "Đã bật đèn LED phòng ngủ lên 80%."
}
```

---

#### **BƯỚC 5: Làm sạch và parse JSON**

**Vị trí**: `ChatController.chat()`

**Chi tiết**:
```java
// 1. Làm sạch output (loại bỏ ```json nếu có)
String cleaned = sanitizeGeminiOutput(raw);
// Input: "```json\n{...}\n```"
// Output: "{...}"

// 2. Parse JSON → Command object
Command cmd = objectMapper.readValue(cleaned, Command.class);
// cmd = Command{
//     action = "TURN_ON",
//     lightId = 1,
//     brightness = 80,
//     reply = "Đã bật đèn LED phòng ngủ lên 80%."
// }
```

---

#### **BƯỚC 6: Thực thi lệnh**

**Vị trí**: `ChatController.executeCommand()`

**Chi tiết**:
```java
private void executeCommand(Command cmd) {
    String action = cmd.getAction();        // "TURN_ON"
    Integer lightId = cmd.getLightId();     // 1
    Integer brightness = cmd.getBrightness(); // 80
    
    // Tự động chọn lightId nếu null
    if (lightId == null) {
        List<Light> allLights = lightRepository.findAll();
        if (allLights.size() == 1) {
            lightId = allLights.get(0).getId();  // Tự động chọn đèn duy nhất
        }
    }
    
    // Thực thi hành động
    if ("TURN_ON".equalsIgnoreCase(action)) {
        int bri = brightness != null ? brightness : 80;  // 80
        // ✅ GỌI NỘI BỘ LightController (không qua HTTP)
        lightController.lightSwitch(true, bri, lightId);
        // Gọi: lightController.lightSwitch(true, 80, 1)
    }
}
```

**Điểm quan trọng**:
- Chatbot **gọi nội bộ** `lightController.lightSwitch()` (không qua HTTP)
- Từ đây, luồng **giống hệt Dashboard**:
  1. UPDATE database
  2. Gửi MQTT `"B80"`
  3. ESP32 điều khiển LED
  4. ESP32 gửi telemetry
  5. Backend cập nhật database
  6. Frontend polling cập nhật UI

---

#### **BƯỚC 7: Trả về câu trả lời**

**Chi tiết**:
```java
String finalReply = cmd.getReply();  // "Đã bật đèn LED phòng ngủ lên 80%."

ChatResponse resp = new ChatResponse();
resp.setAnswer(finalReply);
return ResponseEntity.ok(resp);
// HTTP 200 với body: {"answer": "Đã bật đèn LED phòng ngủ lên 80%."}
```

---

#### **BƯỚC 8: Frontend hiển thị câu trả lời**

**Vị trí**: `Chatbot.jsx`

**Chi tiết**:
```javascript
const resp = await axios.post("http://localhost:8080/api/v1/chat", {
    message: text
});

const answer = resp.data?.answer;  // "Đã bật đèn LED phòng ngủ lên 80%."

setMessages((prev) => [...prev, { from: "bot", text: answer }]);
```

**Kết quả**:
- Chat window hiển thị:
  - `User: "Bật đèn 80%"`
  - `Bot: "Đã bật đèn LED phòng ngủ lên 80%."`
- UI tự động cập nhật (nhờ polling) → đèn hiển thị trạng thái mới

---

### 2.3 Tóm tắt luồng Chatbot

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
    ├─→ Parse JSON → Command object
    ├─→ executeCommand()
    │      └─→ lightController.lightSwitch(true, 80, 1) [NỘI BỘ]
    │            ├─→ UPDATE database
    │            └─→ MQTT: "B80" → ESP32
    │                  ↓
    │               ESP32: Điều khiển LED 80%
    │                  ↓
    │               Telemetry → Backend → DB
    │                  ↓
    │               Frontend polling → UI update
    │
    └─→ Return: {"answer": "Đã bật đèn..."}
         ↓
Frontend: Hiển thị câu trả lời trong chat
```

---

## 🔄 PHẦN 3: ĐỒNG BỘ GIỮA DASHBOARD VÀ CHATBOT

### 3.1 Vấn đề đồng bộ

**Tình huống**:
- User bật đèn bằng **Dashboard** → đèn sáng
- User mở **Chatbot** → chatbot cần biết đèn đang bật hay tắt

**Giải pháp**: Cả 2 đều đọc từ **cùng một database**

### 3.2 Cơ chế đồng bộ

#### **Cơ chế 1: Database là source of truth**

```
┌─────────────┐
│  Database   │  ← Source of truth (trạng thái chính xác nhất)
│  (MySQL)    │
└──────┬──────┘
       │
       ├─→ Dashboard đọc từ DB
       ├─→ Chatbot đọc từ DB
       └─→ Cả 2 đều cập nhật DB
```

**Luồng**:
1. **Dashboard** điều khiển đèn:
   - `LightController.lightSwitch()` → UPDATE database
   - Database: `isOn=true`, `brightness=100`

2. **Chatbot** cần biết trạng thái:
   - `ChatController.chat()` → `lightRepository.findAll()` → đọc từ database
   - Gemini nhận thông tin: `"isOn=true, brightness=100"`
   - Gemini có thể trả lời: `"Đèn đang bật ở 100%"`

3. **Kết quả**: Cả 2 đều thấy cùng trạng thái

---

#### **Cơ chế 2: Frontend polling**

**Vị trí**: `App.jsx` → `useEffect()` với `setInterval`

**Chi tiết**:
```javascript
// Mỗi 3 giây tự động chạy
setInterval(async () => {
    const data = await getList();  // GET /api/v1/lights/list
    setLights(data);  // Cập nhật state
}, 3000);
```

**Tác dụng**:
- Nếu **Chatbot** điều khiển đèn → database cập nhật
- Sau **3 giây**, **Dashboard** tự động polling → nhận trạng thái mới
- **Dashboard UI tự động cập nhật** (không cần refresh)

**Ví dụ**:
1. User nói với Chatbot: `"Bật đèn 80%"`
2. Chatbot thực thi → database: `isOn=true`, `brightness=80`
3. Sau 3 giây, Dashboard polling → nhận `brightness=80`
4. Dashboard UI tự động cập nhật slider → hiển thị 80%

---

#### **Cơ chế 3: ESP32 telemetry đồng bộ**

**Luồng**:
```
ESP32 điều khiển LED
    ↓
ESP32 gửi telemetry JSON mỗi 2 giây
    ↓
Backend: MqttSubscriber nhận telemetry
    ↓
Backend: UPDATE database với trạng thái thực tế
    ↓
Frontend: Polling (3s) → đọc từ database
    ↓
UI hiển thị trạng thái thực tế
```

**Tác dụng**:
- Nếu user bật đèn **trực tiếp trên ESP32** (bằng nút vật lý)
- ESP32 gửi telemetry → backend cập nhật database
- Dashboard và Chatbot đều thấy trạng thái mới

---

### 3.3 Ví dụ đồng bộ thực tế

#### **Kịch bản 1: Dashboard → Chatbot**

```
1. User bật đèn bằng Dashboard (slider = 100%)
   → Database: isOn=true, brightness=100
   → ESP32: LED sáng 100%

2. User hỏi Chatbot: "Đèn đang bật bao nhiêu phần trăm?"
   → Chatbot đọc database: brightness=100
   → Gemini trả lời: "Đèn đang bật ở 100%"
```

#### **Kịch bản 2: Chatbot → Dashboard**

```
1. User nói với Chatbot: "Bật đèn 50%"
   → Database: isOn=true, brightness=50
   → ESP32: LED sáng 50%

2. Sau 3 giây, Dashboard polling
   → Dashboard đọc database: brightness=50
   → Dashboard UI tự động cập nhật slider → 50%
```

#### **Kịch bản 3: ESP32 → Dashboard + Chatbot**

```
1. User bật đèn bằng nút vật lý trên ESP32
   → ESP32: LED sáng 80%
   → ESP32 gửi telemetry: {"bri":204,"manual_on":true}

2. Backend nhận telemetry
   → Database: isOn=true, brightness=80

3. Dashboard polling (3s)
   → Dashboard UI hiển thị: đèn bật, slider=80%

4. User hỏi Chatbot: "Đèn đang bật không?"
   → Chatbot đọc database: isOn=true
   → Gemini trả lời: "Có, đèn đang bật ở 80%"
```

---

## 📊 PHẦN 4: SO SÁNH DASHBOARD VÀ CHATBOT

| Đặc điểm | Dashboard | Chatbot |
|----------|-----------|---------|
| **Giao diện** | Nút bấm, slider | Chat window |
| **Input** | Click, kéo slider | Gõ câu lệnh tiếng Việt |
| **Tốc độ** | Nhanh (~100-500ms) | Chậm hơn (~1-3 giây) |
| **Độ chính xác** | Chính xác 100% | Phụ thuộc AI |
| **Hẹn giờ** | ❌ Không có | ✅ Có (ví dụ: "sau 1 phút tắt") |
| **Tự nhiên** | Cần học UI | ✅ Rất tự nhiên |
| **API endpoint** | GET /api/v1/lights | POST /api/v1/chat |
| **Backend xử lý** | LightController | ChatController → Gemini → LightController |
| **Database** | ✅ Cùng database | ✅ Cùng database |
| **MQTT** | ✅ Cùng MQTT | ✅ Cùng MQTT |
| **Đồng bộ** | ✅ Tự động (polling) | ✅ Tự động (polling) |

---

## 🎯 KẾT LUẬN

### Điểm chung

1. **Cùng database**: Cả 2 đều đọc/ghi cùng một database
2. **Cùng MQTT**: Cả 2 đều gửi lệnh qua cùng một kênh MQTT
3. **Cùng ESP32**: Cả 2 đều điều khiển cùng một đèn LED
4. **Tự động đồng bộ**: Frontend polling đảm bảo UI luôn cập nhật

### Điểm khác biệt

1. **Dashboard**: 
   - ✅ Nhanh, chính xác
   - ✅ Giao diện trực quan
   - ❌ Không có hẹn giờ

2. **Chatbot**:
   - ✅ Tự nhiên, dễ dùng
   - ✅ Có hẹn giờ
   - ❌ Chậm hơn (do gọi AI)
   - ❌ Phụ thuộc chất lượng AI

### Luồng tổng thể

```
┌─────────────────────────────────────────────────┐
│              USER                                │
├─────────────────────────────────────────────────┤
│  ┌──────────────┐      ┌──────────────┐        │
│  │  Dashboard   │      │   Chatbot    │        │
│  │  (Nút/Slider)│      │  (Câu lệnh)  │        │
│  └──────┬───────┘      └──────┬───────┘        │
│         │                     │                 │
│         └─────────┬──────────┘                 │
│                   ↓                             │
│         ┌──────────────────┐                   │
│         │   Backend API    │                   │
│         │  (Spring Boot)  │                   │
│         └─────────┬────────┘                   │
│                   │                             │
│         ┌─────────┴────────┐                   │
│         │                   │                   │
│    ┌────▼────┐        ┌────▼────┐             │
│    │Database │        │  MQTT   │             │
│    │ (MySQL) │        │ Broker  │             │
│    └────┬────┘        └────┬────┘             │
│         │                  │                   │
│         └─────────┬────────┘                   │
│                   ↓                             │
│         ┌──────────────────┐                   │
│         │     ESP32        │                   │
│         │   (LED thực tế)  │                   │
│         └──────────────────┘                   │
└─────────────────────────────────────────────────┘
```

**Tất cả đều kết nối với nhau và tự động đồng bộ!** 🎉

