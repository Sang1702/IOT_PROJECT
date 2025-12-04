# PHÂN TÍCH LOGIC HẸN GIỜ TRONG CHATBOT

## 📋 TỔNG QUAN

Chatbot hỗ trợ **2 loại hẹn giờ**:
1. **Hẹn giờ theo thời lượng** (ví dụ: "sau 10 giây", "sau 1 phút")
2. **Hẹn giờ theo mốc thời gian** (ví dụ: "lúc 11 giờ đêm", "lúc 23:00")

Cả 2 đều sử dụng **ScheduledExecutorService** để lên lịch thực thi lệnh sau một khoảng thời gian.

---

## 🔧 PHẦN 1: CẤU TRÚC DỮ LIỆU

### 1.1 Command Class

**Vị trí**: `ChatController.Command`

```java
@Data
public static class Command {
    private String action;                    // Hành động ngay: "TURN_ON", "TURN_OFF", ...
    private Integer lightId;                  // ID đèn
    private Integer brightness;               // Độ sáng 0-100
    private String scheduleAction;            // Hành động hẹn giờ: "TURN_ON", "TURN_OFF", ...
    private Integer scheduleDelaySeconds;     // Số giây chờ (ví dụ: 60 = 1 phút)
    private String scheduleTime;              // Mốc thời gian (ví dụ: "23:00" hoặc "2025-12-03T23:00:00+07:00")
    private String reply;                     // Câu trả lời cho user
}
```

**Giải thích**:
- `action`: Hành động thực thi **ngay lập tức**
- `scheduleAction`: Hành động thực thi **sau khi hết hẹn giờ**
- `scheduleDelaySeconds`: Số giây chờ (tính từ bây giờ)
- `scheduleTime`: Mốc thời gian cụ thể (backend sẽ tính `scheduleDelaySeconds` từ đây)

---

### 1.2 ScheduledExecutorService

**Vị trí**: `ChatController` - khởi tạo

```java
private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
```

**Giải thích**:
- `ScheduledExecutorService`: Java utility để lên lịch thực thi task
- `newSingleThreadScheduledExecutor()`: Tạo scheduler với **1 thread duy nhất**
- Thread này sẽ chạy các scheduled task theo thứ tự

**Lưu ý**:
- Scheduled tasks được lưu **trong memory** (RAM)
- Nếu server restart → **mất tất cả scheduled tasks** (chưa persist vào database)

---

## 🎯 PHẦN 2: HẸN GIỜ THEO THỜI LƯỢNG

### 2.1 Ví dụ: "Bật đèn, sau 10 giây nữa thì tắt"

#### **BƯỚC 1: User gõ câu lệnh**

```
User: "Bật đèn, sau 10 giây nữa thì tắt"
```

---

#### **BƯỚC 2: Gemini phân tích và trả về JSON**

**Prompt gửi đến Gemini**:
```
Bạn là trợ lý điều khiển hệ thống đèn thông minh.
Đây là danh sách các đèn hiện có:
- id=1, name=LED, type=bedroom, isOn=false, brightness=0

Nhiệm vụ: Phân tích câu lệnh và trả về JSON:
{
  "action": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE",
  "lightId": <id hoặc null>,
  "brightness": <0-100 hoặc null>,
  "scheduleAction": "TURN_ON" | "TURN_OFF" | "SET_BRIGHTNESS" | "NONE" | null,
  "scheduleDelaySeconds": <số giây chờ, ví dụ 60 cho 1 phút>,
  "scheduleTime": null,
  "reply": "<câu trả lời tiếng Việt>"
}

Ví dụ:
- "Bật đèn, sau 1 phút nữa thì tắt" -> 
  action=TURN_ON, scheduleAction=TURN_OFF, scheduleDelaySeconds=60

Câu lệnh người dùng: "Bật đèn, sau 10 giây nữa thì tắt"
```

**Gemini trả về**:
```json
{
  "action": "TURN_ON",
  "lightId": 1,
  "brightness": 80,
  "scheduleAction": "TURN_OFF",
  "scheduleDelaySeconds": 10,
  "scheduleTime": null,
  "reply": "Đã bật đèn. Đèn sẽ được tắt sau 10 giây nữa."
}
```

**Giải thích**:
- `action = "TURN_ON"`: Bật đèn **ngay lập tức**
- `scheduleAction = "TURN_OFF"`: Tắt đèn **sau khi hết hẹn giờ**
- `scheduleDelaySeconds = 10`: Chờ **10 giây**
- `scheduleTime = null`: Không dùng mốc thời gian

---

#### **BƯỚC 3: Backend parse JSON**

**Vị trí**: `ChatController.chat()`

```java
Command cmd = objectMapper.readValue(cleaned, Command.class);
// cmd = Command{
//     action = "TURN_ON",
//     lightId = 1,
//     brightness = 80,
//     scheduleAction = "TURN_OFF",
//     scheduleDelaySeconds = 10,
//     scheduleTime = null,
//     reply = "Đã bật đèn. Đèn sẽ được tắt sau 10 giây nữa."
// }
```

---

#### **BƯỚC 4: Thực thi hành động ngay**

**Vị trí**: `ChatController.executeCommand()`

```java
if (action != null && !"NONE".equalsIgnoreCase(action)) {
    if ("TURN_ON".equalsIgnoreCase(action)) {
        int bri = brightness != null ? brightness : 80;  // 80
        lightController.lightSwitch(true, bri, lightId);
        // ✅ BẬT ĐÈN NGAY: isOn=true, brightness=80
    }
}
```

**Kết quả**:
- Database: `isOn=true`, `brightness=80`
- MQTT: `"B80"` → ESP32
- ESP32: LED sáng 80%

---

#### **BƯỚC 5: Lên lịch hẹn giờ**

**Vị trí**: `ChatController.executeCommand()` - dòng 206-233

**Code chi tiết**:
```java
if (scheduleAction != null && !"NONE".equalsIgnoreCase(scheduleAction)
        && scheduleDelaySeconds != null && scheduleDelaySeconds > 0) {
    // scheduleAction = "TURN_OFF"
    // scheduleDelaySeconds = 10
    
    // ✅ TẠO FINAL VARIABLES (bắt buộc cho lambda)
    final Integer scheduledLightId = lightId;              // 1
    final Integer scheduledBrightness = brightness;       // 80
    final String finalScheduleAction = scheduleAction;    // "TURN_OFF"
    final Integer finalScheduleDelaySeconds = scheduleDelaySeconds;  // 10
    
    // ✅ LÊN LỊCH TASK
    scheduler.schedule(() -> {
        try {
            log.info("Thực thi scheduleAction={} sau {} giây cho lightId={}",
                    finalScheduleAction, finalScheduleDelaySeconds, scheduledLightId);
            
            // Thực thi hành động hẹn giờ
            if ("TURN_OFF".equalsIgnoreCase(finalScheduleAction)) {
                lightController.lightSwitch(false, 0, scheduledLightId);
                // ✅ TẮT ĐÈN: isOn=false, brightness=0
            } else if ("TURN_ON".equalsIgnoreCase(finalScheduleAction)) {
                int bri = (scheduledBrightness != null) ? scheduledBrightness : 80;
                lightController.lightSwitch(true, bri, scheduledLightId);
            } else if ("SET_BRIGHTNESS".equalsIgnoreCase(finalScheduleAction)
                    && scheduledBrightness != null) {
                lightController.lightSwitch(true, scheduledBrightness, scheduledLightId);
            }
        } catch (Exception ex) {
            log.error("Lỗi khi thực thi scheduleAction cho lightId={}", scheduledLightId, ex);
        }
    }, finalScheduleDelaySeconds, TimeUnit.SECONDS);
    // ↑ Sau 10 giây, lambda function sẽ được gọi
    
    log.info("Đã lên lịch scheduleAction={} sau {} giây cho lightId={}",
            finalScheduleAction, finalScheduleDelaySeconds, lightId);
}
```

**Giải thích từng phần**:

**Phần 1: Kiểm tra điều kiện**
```java
if (scheduleAction != null && !"NONE".equalsIgnoreCase(scheduleAction)
        && scheduleDelaySeconds != null && scheduleDelaySeconds > 0)
```
- `scheduleAction != null`: Có hành động hẹn giờ
- `!"NONE".equalsIgnoreCase(scheduleAction)`: Không phải "NONE"
- `scheduleDelaySeconds != null`: Có số giây chờ
- `scheduleDelaySeconds > 0`: Số giây > 0 (hợp lệ)

**Phần 2: Tạo final variables**
```java
final Integer scheduledLightId = lightId;
final String finalScheduleAction = scheduleAction;
final Integer finalScheduleDelaySeconds = scheduleDelaySeconds;
```
- **Lý do**: Lambda expression trong Java chỉ có thể truy cập **final** hoặc **effectively final** variables
- Nếu không dùng `final`, compiler sẽ báo lỗi

**Phần 3: Lên lịch task**
```java
scheduler.schedule(() -> {
    // Lambda function sẽ chạy sau scheduleDelaySeconds giây
    lightController.lightSwitch(false, 0, scheduledLightId);
}, 10, TimeUnit.SECONDS);
```
- `scheduler.schedule(Runnable, delay, TimeUnit)`: Lên lịch task
- `Runnable`: Lambda function sẽ chạy
- `delay = 10`: Chờ 10 giây
- `TimeUnit.SECONDS`: Đơn vị là giây

**Kết quả**:
- Scheduled task được thêm vào queue của scheduler
- Scheduler sẽ chờ 10 giây, sau đó tự động chạy lambda function

---

#### **BƯỚC 6: Sau 10 giây - Task tự động chạy**

**Thời điểm**: 10 giây sau khi user gửi câu lệnh

**Scheduler tự động gọi lambda function**:
```java
() -> {
    log.info("Thực thi scheduleAction=TURN_OFF sau 10 giây cho lightId=1");
    
    if ("TURN_OFF".equalsIgnoreCase("TURN_OFF")) {
        lightController.lightSwitch(false, 0, 1);
        // ✅ TẮT ĐÈN
    }
}
```

**Kết quả**:
- Database: `isOn=false`, `brightness=0`
- MQTT: `"OFF"` → ESP32
- ESP32: LED tắt

---

### 2.2 Tóm tắt luồng hẹn giờ theo thời lượng

```
User: "Bật đèn, sau 10 giây nữa thì tắt"
    ↓
Gemini: {
  "action": "TURN_ON",
  "scheduleAction": "TURN_OFF",
  "scheduleDelaySeconds": 10
}
    ↓
Backend: executeCommand()
    ├─→ Thực thi ngay: lightSwitch(true, 80, 1) → ĐÈN SÁNG
    └─→ Lên lịch: scheduler.schedule(() -> lightSwitch(false, 0, 1), 10, SECONDS)
         ↓
    [Chờ 10 giây...]
         ↓
    Scheduler tự động chạy lambda
         ↓
    lightSwitch(false, 0, 1) → ĐÈN TẮT
```

---

## ⏰ PHẦN 3: HẸN GIỜ THEO MỐC THỜI GIAN

### 3.1 Ví dụ: "Bật đèn lúc 11 giờ đêm rồi tắt"

#### **BƯỚC 1: User gõ câu lệnh**

```
User: "Bật đèn lúc 11 giờ đêm rồi tắt"
```

**Giả sử**: Hiện tại là `22:15:00` (10 giờ 15 phút tối)

---

#### **BƯỚC 2: Gemini phân tích và trả về JSON**

**Gemini trả về**:
```json
{
  "action": "TURN_ON",
  "lightId": 1,
  "brightness": 80,
  "scheduleAction": "TURN_OFF",
  "scheduleDelaySeconds": null,
  "scheduleTime": "23:00",
  "reply": "Đã bật đèn. Đèn sẽ được tắt lúc 11 giờ đêm."
}
```

**Giải thích**:
- `action = "TURN_ON"`: Bật đèn ngay
- `scheduleAction = "TURN_OFF"`: Tắt đèn sau khi hết hẹn giờ
- `scheduleDelaySeconds = null`: **Chưa tính** (backend sẽ tính từ `scheduleTime`)
- `scheduleTime = "23:00"`: Mốc thời gian **23:00** (11 giờ đêm)

---

#### **BƯỚC 3: Thực thi hành động ngay**

**Giống như phần 2.1 - Bước 4**:
```java
if ("TURN_ON".equalsIgnoreCase(action)) {
    lightController.lightSwitch(true, 80, lightId);
    // ✅ BẬT ĐÈN NGAY
}
```

---

#### **BƯỚC 4: Tính toán scheduleDelaySeconds từ scheduleTime**

**Vị trí**: `ChatController.executeCommand()` - dòng 174-204

**Code chi tiết**:
```java
if (scheduleAction != null && !"NONE".equalsIgnoreCase(scheduleAction)
        && scheduleDelaySeconds == null && scheduleTime != null && !scheduleTime.isBlank()) {
    // scheduleAction = "TURN_OFF"
    // scheduleDelaySeconds = null
    // scheduleTime = "23:00"
    
    try {
        // ✅ BƯỚC 4.1: Xác định timezone
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
        
        // ✅ BƯỚC 4.2: Lấy thời gian hiện tại
        ZonedDateTime now = ZonedDateTime.now(zone);
        // now = 2025-12-03T22:15:00+07:00 (ví dụ)
        
        // ✅ BƯỚC 4.3: Parse scheduleTime
        ZonedDateTime targetTime;
        
        if (scheduleTime.contains("T")) {
            // Nếu chứa "T" → ISO-8601 format (ví dụ: "2025-12-03T23:00:00+07:00")
            targetTime = ZonedDateTime.parse(scheduleTime);
        } else {
            // Nếu không chứa "T" → chỉ có giờ:phút (ví dụ: "23:00")
            LocalTime lt = LocalTime.parse(scheduleTime);  // "23:00" → 23:00:00
            LocalDate today = now.toLocalDate();          // 2025-12-03
            targetTime = ZonedDateTime.of(today, lt, zone);
            // targetTime = 2025-12-03T23:00:00+07:00
            
            // ✅ BƯỚC 4.4: Kiểm tra nếu giờ đó đã qua hôm nay
            if (targetTime.isBefore(now)) {
                // Nếu 23:00 đã qua (ví dụ: hiện tại là 00:30 ngày mai)
                // → Chuyển sang ngày mai
                targetTime = targetTime.plusDays(1);
                // targetTime = 2025-12-04T23:00:00+07:00
            }
        }
        
        // ✅ BƯỚC 4.5: Tính số giây chờ
        long delaySeconds = Duration.between(now, targetTime).getSeconds();
        // Duration.between(22:15, 23:00) = 45 phút = 2700 giây
        
        // ✅ BƯỚC 4.6: Kiểm tra hợp lệ và gán
        if (delaySeconds > 0 && delaySeconds < Integer.MAX_VALUE) {
            scheduleDelaySeconds = (int) delaySeconds;
            // scheduleDelaySeconds = 2700
            log.info("Đã tính scheduleDelaySeconds={} từ scheduleTime='{}'", 
                    scheduleDelaySeconds, scheduleTime);
        } else {
            log.warn("Giá trị delaySeconds không hợp lệ từ scheduleTime='{}': {}", 
                    scheduleTime, delaySeconds);
        }
    } catch (Exception ex) {
        log.warn("Không parse được scheduleTime='{}': {}", scheduleTime, ex.getMessage());
    }
}
```

**Giải thích từng bước**:

**Bước 4.1: Xác định timezone**
```java
ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
```
- Sử dụng timezone Việt Nam (UTC+7)
- Đảm bảo tính toán thời gian chính xác

**Bước 4.2: Lấy thời gian hiện tại**
```java
ZonedDateTime now = ZonedDateTime.now(zone);
// Ví dụ: 2025-12-03T22:15:00+07:00
```

**Bước 4.3: Parse scheduleTime**

**Trường hợp 1: ISO-8601 format** (chứa "T")
```java
if (scheduleTime.contains("T")) {
    targetTime = ZonedDateTime.parse(scheduleTime);
    // Ví dụ: "2025-12-03T23:00:00+07:00" → ZonedDateTime
}
```

**Trường hợp 2: Chỉ có giờ:phút** (không chứa "T")
```java
else {
    LocalTime lt = LocalTime.parse(scheduleTime);  // "23:00" → 23:00:00
    LocalDate today = now.toLocalDate();          // 2025-12-03
    targetTime = ZonedDateTime.of(today, lt, zone);
    // Ghép: 2025-12-03 + 23:00:00 + Asia/Ho_Chi_Minh
    // → 2025-12-03T23:00:00+07:00
}
```

**Bước 4.4: Xử lý trường hợp giờ đã qua**
```java
if (targetTime.isBefore(now)) {
    targetTime = targetTime.plusDays(1);
}
```

**Ví dụ**:
- Hiện tại: `2025-12-03T23:30:00+07:00` (11:30 tối)
- `scheduleTime = "23:00"` → `targetTime = 2025-12-03T23:00:00+07:00`
- `targetTime.isBefore(now)` → `true` (23:00 < 23:30)
- `targetTime.plusDays(1)` → `2025-12-04T23:00:00+07:00` (ngày mai)

**Bước 4.5: Tính số giây chờ**
```java
long delaySeconds = Duration.between(now, targetTime).getSeconds();
```

**Ví dụ**:
- `now = 2025-12-03T22:15:00+07:00`
- `targetTime = 2025-12-03T23:00:00+07:00`
- `Duration.between(22:15, 23:00) = 45 phút = 2700 giây`
- `delaySeconds = 2700`

**Bước 4.6: Kiểm tra hợp lệ**
```java
if (delaySeconds > 0 && delaySeconds < Integer.MAX_VALUE) {
    scheduleDelaySeconds = (int) delaySeconds;
}
```
- `delaySeconds > 0`: Phải > 0 (không thể là quá khứ)
- `delaySeconds < Integer.MAX_VALUE`: Phải < 2,147,483,647 (giới hạn int)

---

#### **BƯỚC 5: Lên lịch hẹn giờ**

**Sau khi tính được `scheduleDelaySeconds = 2700`**, code tiếp tục như phần 2.1 - Bước 5:

```java
if (scheduleAction != null && !"NONE".equalsIgnoreCase(scheduleAction)
        && scheduleDelaySeconds != null && scheduleDelaySeconds > 0) {
    // scheduleDelaySeconds = 2700 (đã được tính từ scheduleTime)
    
    final Integer scheduledLightId = lightId;
    final String finalScheduleAction = scheduleAction;
    final Integer finalScheduleDelaySeconds = scheduleDelaySeconds;  // 2700
    
    scheduler.schedule(() -> {
        lightController.lightSwitch(false, 0, scheduledLightId);
    }, 2700, TimeUnit.SECONDS);
    // ↑ Sau 2700 giây (45 phút), lambda function sẽ được gọi
}
```

**Kết quả**:
- Scheduled task được thêm vào queue
- Scheduler sẽ chờ **2700 giây** (45 phút), sau đó tự động chạy lambda function

---

#### **BƯỚC 6: Sau 45 phút - Task tự động chạy**

**Thời điểm**: `23:00:00` (11 giờ đêm)

**Scheduler tự động gọi lambda function**:
```java
() -> {
    lightController.lightSwitch(false, 0, 1);
    // ✅ TẮT ĐÈN
}
```

**Kết quả**:
- Database: `isOn=false`, `brightness=0`
- MQTT: `"OFF"` → ESP32
- ESP32: LED tắt

---

### 3.2 Tóm tắt luồng hẹn giờ theo mốc thời gian

```
User: "Bật đèn lúc 11 giờ đêm rồi tắt"
    ↓
Gemini: {
  "action": "TURN_ON",
  "scheduleAction": "TURN_OFF",
  "scheduleDelaySeconds": null,
  "scheduleTime": "23:00"
}
    ↓
Backend: executeCommand()
    ├─→ Thực thi ngay: lightSwitch(true, 80, 1) → ĐÈN SÁNG
    ├─→ Tính toán: scheduleTime="23:00" → scheduleDelaySeconds=2700 (45 phút)
    └─→ Lên lịch: scheduler.schedule(() -> lightSwitch(false, 0, 1), 2700, SECONDS)
         ↓
    [Chờ 45 phút...]
         ↓
    Scheduler tự động chạy lambda (lúc 23:00)
         ↓
    lightSwitch(false, 0, 1) → ĐÈN TẮT
```

---

## 🔄 PHẦN 4: CÁC TRƯỜNG HỢP ĐẶC BIỆT

### 4.1 Trường hợp 1: scheduleDelaySeconds và scheduleTime đều có

**Ví dụ JSON từ Gemini**:
```json
{
  "action": "TURN_ON",
  "scheduleAction": "TURN_OFF",
  "scheduleDelaySeconds": 60,
  "scheduleTime": "23:00"
}
```

**Xử lý**:
- Code **ưu tiên `scheduleDelaySeconds`** (dòng 174-204 chỉ chạy nếu `scheduleDelaySeconds == null`)
- Nếu `scheduleDelaySeconds != null` → dùng giá trị đó, **bỏ qua `scheduleTime`**

**Kết quả**: Lên lịch sau **60 giây** (không tính từ "23:00")

---

### 4.2 Trường hợp 2: scheduleTime là quá khứ

**Ví dụ**:
- Hiện tại: `23:30:00` (11:30 tối)
- `scheduleTime = "23:00"` (11 giờ tối - đã qua)

**Xử lý**:
```java
if (targetTime.isBefore(now)) {
    targetTime = targetTime.plusDays(1);  // Chuyển sang ngày mai
}
```

**Kết quả**: Lên lịch cho **23:00 ngày mai** (không phải hôm nay)

---

### 4.3 Trường hợp 3: scheduleTime không parse được

**Ví dụ**: `scheduleTime = "abc"` (không phải format thời gian)

**Xử lý**:
```java
try {
    LocalTime lt = LocalTime.parse(scheduleTime);  // ❌ Throw DateTimeParseException
    // ...
} catch (Exception ex) {
    log.warn("Không parse được scheduleTime='{}': {}", scheduleTime, ex.getMessage());
    // scheduleDelaySeconds vẫn = null
}
```

**Kết quả**: 
- Log warning
- `scheduleDelaySeconds = null`
- **Không lên lịch** (vì điều kiện `scheduleDelaySeconds != null` không thỏa)

---

### 4.4 Trường hợp 4: scheduleDelaySeconds <= 0

**Ví dụ**: `scheduleDelaySeconds = -10` (số âm)

**Xử lý**:
```java
if (scheduleDelaySeconds != null && scheduleDelaySeconds > 0) {
    // ❌ Không vào đây vì -10 <= 0
}
```

**Kết quả**: **Không lên lịch**

---

### 4.5 Trường hợp 5: Server restart

**Vấn đề**:
- Scheduled tasks được lưu **trong memory** (RAM)
- Nếu server restart → **mất tất cả scheduled tasks**

**Giải pháp hiện tại**: ❌ Chưa có (cần persist vào database)

**Giải pháp đề xuất**:
1. Lưu scheduled tasks vào database
2. Khi server khởi động lại, đọc từ database và tạo lại scheduled tasks

---

## 📊 PHẦN 5: SO SÁNH 2 LOẠI HẸN GIỜ

| Đặc điểm | Hẹn giờ theo thời lượng | Hẹn giờ theo mốc thời gian |
|----------|------------------------|---------------------------|
| **Input từ Gemini** | `scheduleDelaySeconds = 60` | `scheduleTime = "23:00"` |
| **Tính toán** | ✅ Không cần (đã có sẵn) | ✅ Cần tính từ `scheduleTime` |
| **Độ chính xác** | ✅ Chính xác 100% | ⚠️ Phụ thuộc timezone và parse |
| **Ví dụ câu lệnh** | "sau 10 giây", "sau 1 phút" | "lúc 11 giờ đêm", "lúc 23:00" |
| **Xử lý quá khứ** | ❌ Không áp dụng | ✅ Tự động chuyển sang ngày mai |
| **Code xử lý** | Dòng 206-233 | Dòng 174-204 + 206-233 |

---

## 🎯 PHẦN 6: TÓM TẮT LOGIC TỔNG THỂ

### 6.1 Luồng xử lý hẹn giờ

```
executeCommand(Command cmd)
    ↓
1. Thực thi hành động ngay (action)
    ↓
2. Kiểm tra có scheduleAction không?
    ├─→ Không → Kết thúc
    └─→ Có → Tiếp tục
         ↓
3. Kiểm tra scheduleDelaySeconds
    ├─→ Có (không null) → Dùng giá trị đó
    └─→ Không (null) → Kiểm tra scheduleTime
         ├─→ Có scheduleTime → Tính scheduleDelaySeconds
         └─→ Không có → Không lên lịch
              ↓
4. Lên lịch với scheduler.schedule()
    ↓
5. Sau delaySeconds giây → Lambda tự động chạy
    ↓
6. Thực thi scheduleAction
```

### 6.2 Điều kiện lên lịch

**Điều kiện bắt buộc**:
1. ✅ `scheduleAction != null`
2. ✅ `scheduleAction != "NONE"`
3. ✅ `scheduleDelaySeconds != null` (hoặc có thể tính từ `scheduleTime`)
4. ✅ `scheduleDelaySeconds > 0`

**Nếu thiếu bất kỳ điều kiện nào** → **Không lên lịch**

---

## 🔍 PHẦN 7: DEBUG VÀ LOG

### 7.1 Các log quan trọng

**Khi tính toán scheduleDelaySeconds từ scheduleTime**:
```
Đã tính scheduleDelaySeconds=2700 từ scheduleTime='23:00'
```

**Khi lên lịch task**:
```
Đã lên lịch scheduleAction=TURN_OFF sau 2700 giây cho lightId=1
```

**Khi task chạy**:
```
Thực thi scheduleAction=TURN_OFF sau 2700 giây cho lightId=1
```

**Khi có lỗi**:
```
Không parse được scheduleTime='abc': Text 'abc' could not be parsed at index 0
Giá trị delaySeconds không hợp lệ từ scheduleTime='23:00': -100
Lỗi khi thực thi scheduleAction cho lightId=1: ...
```

### 7.2 Cách debug

1. **Kiểm tra log**: Xem có log "Đã lên lịch" không
2. **Kiểm tra scheduleDelaySeconds**: Xem giá trị có hợp lệ không
3. **Kiểm tra thời gian**: Xem task có chạy đúng thời điểm không
4. **Kiểm tra exception**: Xem có lỗi khi parse `scheduleTime` không

---

## 🎉 KẾT LUẬN

Logic hẹn giờ hoạt động theo **2 bước chính**:

1. **Tính toán thời gian chờ**:
   - Nếu có `scheduleDelaySeconds` → dùng trực tiếp
   - Nếu có `scheduleTime` → tính `scheduleDelaySeconds` từ mốc thời gian

2. **Lên lịch thực thi**:
   - Dùng `ScheduledExecutorService.schedule()`
   - Sau `delaySeconds` giây, lambda function tự động chạy
   - Lambda thực thi `scheduleAction` (TURN_ON, TURN_OFF, SET_BRIGHTNESS)

**Điểm mạnh**:
- ✅ Hỗ trợ cả 2 loại hẹn giờ
- ✅ Tự động xử lý timezone
- ✅ Tự động xử lý trường hợp quá khứ

**Điểm yếu**:
- ❌ Scheduled tasks không persist (mất khi server restart)
- ❌ Không có cơ chế hủy scheduled task
- ❌ Không có UI để xem danh sách scheduled tasks

