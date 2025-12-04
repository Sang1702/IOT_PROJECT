# CÁCH CODE LẤY VÀ XỬ LÝ THỜI GIAN THỰC

## 📋 TỔNG QUAN

Code sử dụng **Java Time API** (package `java.time`) để:
- ✅ Lấy thời gian hiện tại
- ✅ Parse thời gian từ string
- ✅ Tính toán khoảng thời gian
- ✅ Xử lý timezone

---

## 🕐 PHẦN 1: JAVA TIME API - CÁC CLASS CHÍNH

### 1.1 ZoneId - Múi giờ

**Mục đích**: Xác định múi giờ (timezone)

**Code**:
```java
ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
```

**Giải thích**:
- `ZoneId`: Class đại diện cho múi giờ
- `"Asia/Ho_Chi_Minh"`: Múi giờ Việt Nam (UTC+7)
- Các múi giờ khác: `"UTC"`, `"America/New_York"`, `"Europe/London"`, ...

**Ví dụ**:
```java
ZoneId vietnam = ZoneId.of("Asia/Ho_Chi_Minh");  // UTC+7
ZoneId utc = ZoneId.of("UTC");                   // UTC+0
ZoneId newYork = ZoneId.of("America/New_York");  // UTC-5 (mùa đông)
```

**Tại sao cần timezone?**
- Thời gian hiện tại khác nhau ở các múi giờ
- Ví dụ: 23:00 ở Việt Nam = 16:00 ở London (UTC+0)
- Cần timezone để tính toán chính xác

---

### 1.2 ZonedDateTime - Thời gian với timezone

**Mục đích**: Lưu trữ thời gian đầy đủ (năm, tháng, ngày, giờ, phút, giây, timezone)

**Cấu trúc**:
```
ZonedDateTime = LocalDateTime + ZoneId
```

**Ví dụ**:
```
2025-12-03T22:15:30+07:00[Asia/Ho_Chi_Minh]
│         │         │   │
│         │         │   └─ Timezone
│         │         └───── Offset (UTC+7)
│         └─────────────── Giờ:phút:giây
└───────────────────────── Ngày:tháng:năm
```

**Code lấy thời gian hiện tại**:
```java
ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
ZonedDateTime now = ZonedDateTime.now(zone);
// now = 2025-12-03T22:15:30+07:00[Asia/Ho_Chi_Minh]
```

**Giải thích**:
- `ZonedDateTime.now(zone)`: Lấy thời gian hiện tại từ **hệ thống** (system clock)
- Hệ thống tự động lấy thời gian từ **OS** (Operating System)
- OS lấy thời gian từ **hardware clock** (RTC - Real-Time Clock)

**Luồng lấy thời gian**:
```
Hardware Clock (RTC)
    ↓
Operating System (OS)
    ↓
Java Runtime (JVM)
    ↓
ZonedDateTime.now()
```

---

### 1.3 LocalTime - Chỉ có giờ:phút:giây

**Mục đích**: Lưu trữ chỉ phần thời gian (không có ngày, không có timezone)

**Ví dụ**:
```java
LocalTime time = LocalTime.parse("23:00");
// time = 23:00:00 (không có ngày, không có timezone)
```

**Cấu trúc**:
```
LocalTime = HH:mm:ss
```

**Parse từ string**:
```java
LocalTime lt1 = LocalTime.parse("23:00");      // 23:00:00
LocalTime lt2 = LocalTime.parse("23:00:30");  // 23:00:30
LocalTime lt3 = LocalTime.parse("23:00:30.500"); // 23:00:30.500 (có milliseconds)
```

**Lấy thời gian hiện tại**:
```java
LocalTime now = LocalTime.now();  // Lấy giờ hiện tại (theo timezone hệ thống)
// Ví dụ: 22:15:30
```

---

### 1.4 LocalDate - Chỉ có ngày:tháng:năm

**Mục đích**: Lưu trữ chỉ phần ngày (không có giờ, không có timezone)

**Ví dụ**:
```java
LocalDate date = LocalDate.now();
// date = 2025-12-03 (không có giờ, không có timezone)
```

**Cấu trúc**:
```
LocalDate = yyyy-MM-dd
```

**Lấy ngày từ ZonedDateTime**:
```java
ZonedDateTime now = ZonedDateTime.now(zone);
LocalDate today = now.toLocalDate();
// today = 2025-12-03
```

---

### 1.5 Duration - Khoảng thời gian

**Mục đích**: Tính toán khoảng thời gian giữa 2 mốc thời gian

**Ví dụ**:
```java
ZonedDateTime start = ZonedDateTime.parse("2025-12-03T22:15:00+07:00");
ZonedDateTime end = ZonedDateTime.parse("2025-12-03T23:00:00+07:00");

Duration duration = Duration.between(start, end);
long seconds = duration.getSeconds();  // 2700 giây (45 phút)
```

**Các method hữu ích**:
```java
Duration duration = Duration.between(now, targetTime);

long seconds = duration.getSeconds();        // Tổng số giây
long minutes = duration.toMinutes();        // Tổng số phút
long hours = duration.toHours();            // Tổng số giờ
long days = duration.toDays();              // Tổng số ngày

// Hoặc lấy từng phần
long hours2 = duration.toHoursPart();      // Phần giờ (0-23)
long minutes2 = duration.toMinutesPart();  // Phần phút (0-59)
long seconds2 = duration.toSecondsPart();  // Phần giây (0-59)
```

---

## 🔧 PHẦN 2: CODE THỰC TẾ TRONG DỰ ÁN

### 2.1 Lấy thời gian hiện tại

**Vị trí**: `ChatController.executeCommand()` - dòng 178

**Code**:
```java
ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
ZonedDateTime now = ZonedDateTime.now(zone);
```

**Giải thích từng dòng**:

**Dòng 1**: `ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");`
- Tạo object `ZoneId` với múi giờ Việt Nam
- Lưu vào biến `zone` để dùng sau

**Dòng 2**: `ZonedDateTime now = ZonedDateTime.now(zone);`
- `ZonedDateTime.now()`: Static method lấy thời gian hiện tại
- Tham số `zone`: Xác định múi giờ
- Kết quả: `ZonedDateTime` object chứa thời gian hiện tại

**Ví dụ kết quả**:
```java
now = 2025-12-03T22:15:30.123+07:00[Asia/Ho_Chi_Minh]
```

**Chi tiết**:
- `2025-12-03`: Ngày 3 tháng 12 năm 2025
- `T`: Separator giữa ngày và giờ
- `22:15:30.123`: 22 giờ 15 phút 30 giây 123 milliseconds
- `+07:00`: Offset UTC+7 (7 giờ trước UTC)
- `[Asia/Ho_Chi_Minh]`: Timezone

---

### 2.2 Parse thời gian từ string

**Vị trí**: `ChatController.executeCommand()` - dòng 181-190

#### **Trường hợp 1: ISO-8601 format (có "T")**

**Code**:
```java
if (scheduleTime.contains("T")) {
    targetTime = ZonedDateTime.parse(scheduleTime);
}
```

**Ví dụ input**:
```java
scheduleTime = "2025-12-03T23:00:00+07:00"
```

**Giải thích**:
- `scheduleTime.contains("T")`: Kiểm tra string có chứa ký tự "T" không
- `ZonedDateTime.parse(scheduleTime)`: Parse string thành `ZonedDateTime`
- Format ISO-8601: `yyyy-MM-ddTHH:mm:ss+HH:mm`

**Kết quả**:
```java
targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]
```

---

#### **Trường hợp 2: Chỉ có giờ:phút (không có "T")**

**Code**:
```java
else {
    LocalTime lt = LocalTime.parse(scheduleTime);  // "23:00" → 23:00:00
    LocalDate today = now.toLocalDate();          // 2025-12-03
    targetTime = ZonedDateTime.of(today, lt, zone);
    // Ghép: 2025-12-03 + 23:00:00 + Asia/Ho_Chi_Minh
}
```

**Ví dụ input**:
```java
scheduleTime = "23:00"
now = 2025-12-03T22:15:30+07:00[Asia/Ho_Chi_Minh]
```

**Giải thích từng dòng**:

**Dòng 1**: `LocalTime lt = LocalTime.parse(scheduleTime);`
- Parse string `"23:00"` thành `LocalTime`
- Kết quả: `lt = 23:00:00` (chỉ có giờ:phút:giây)

**Dòng 2**: `LocalDate today = now.toLocalDate();`
- Lấy phần ngày từ `ZonedDateTime now`
- `toLocalDate()`: Convert `ZonedDateTime` → `LocalDate`
- Kết quả: `today = 2025-12-03` (chỉ có ngày:tháng:năm)

**Dòng 3**: `targetTime = ZonedDateTime.of(today, lt, zone);`
- Ghép 3 phần lại:
  - `today` (2025-12-03) + `lt` (23:00:00) + `zone` (Asia/Ho_Chi_Minh)
- Kết quả: `targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]`

**Sơ đồ ghép**:
```
LocalDate:  2025-12-03
    +
LocalTime:  23:00:00
    +
ZoneId:     Asia/Ho_Chi_Minh
    ↓
ZonedDateTime: 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]
```

---

### 2.3 Xử lý trường hợp quá khứ

**Vị trí**: `ChatController.executeCommand()` - dòng 187-189

**Code**:
```java
if (targetTime.isBefore(now)) {
    targetTime = targetTime.plusDays(1);
}
```

**Ví dụ**:
```java
// Hiện tại
now = 2025-12-03T23:30:00+07:00[Asia/Ho_Chi_Minh]  // 11:30 tối

// scheduleTime = "23:00" (11 giờ tối - đã qua)
targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]  // 11:00 tối

// Kiểm tra
targetTime.isBefore(now)  // true (23:00 < 23:30)

// Chuyển sang ngày mai
targetTime = targetTime.plusDays(1);
// targetTime = 2025-12-04T23:00:00+07:00[Asia/Ho_Chi_Minh]  // 11:00 tối ngày mai
```

**Giải thích**:
- `isBefore(now)`: Kiểm tra `targetTime` có **trước** `now` không
- Nếu có → giờ đó đã qua hôm nay
- `plusDays(1)`: Cộng thêm 1 ngày → chuyển sang ngày mai

**Tại sao cần xử lý?**
- User nói "lúc 11 giờ đêm" nhưng hiện tại đã 11:30
- Nếu không xử lý → `delaySeconds` sẽ âm → không lên lịch được
- Xử lý → tự động chuyển sang 11 giờ đêm ngày mai

---

### 2.4 Tính toán khoảng thời gian

**Vị trí**: `ChatController.executeCommand()` - dòng 192

**Code**:
```java
long delaySeconds = Duration.between(now, targetTime).getSeconds();
```

**Ví dụ**:
```java
// Hiện tại
now = 2025-12-03T22:15:00+07:00[Asia/Ho_Chi_Minh]  // 10:15 tối

// Mốc thời gian
targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]  // 11:00 tối

// Tính khoảng thời gian
Duration duration = Duration.between(now, targetTime);
// duration = PT45M (45 phút)

long delaySeconds = duration.getSeconds();
// delaySeconds = 2700 (45 * 60 = 2700 giây)
```

**Giải thích**:
- `Duration.between(now, targetTime)`: Tính khoảng thời gian từ `now` đến `targetTime`
- `getSeconds()`: Lấy tổng số giây
- Kết quả: `2700` giây = 45 phút

**Công thức**:
```
delaySeconds = (targetTime - now) tính bằng giây
```

**Ví dụ tính toán**:
```
23:00:00 - 22:15:00 = 00:45:00
00:45:00 = 45 phút = 45 * 60 = 2700 giây
```

---

## 📊 PHẦN 3: VÍ DỤ ĐẦY ĐỦ

### 3.1 Ví dụ 1: "Bật đèn lúc 11 giờ đêm rồi tắt"

**Input**:
```java
scheduleTime = "23:00"
// Giả sử hiện tại: 2025-12-03T22:15:00+07:00
```

**Code thực thi**:
```java
// Bước 1: Xác định timezone
ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");

// Bước 2: Lấy thời gian hiện tại
ZonedDateTime now = ZonedDateTime.now(zone);
// now = 2025-12-03T22:15:00+07:00[Asia/Ho_Chi_Minh]

// Bước 3: Parse scheduleTime
LocalTime lt = LocalTime.parse("23:00");
// lt = 23:00:00

LocalDate today = now.toLocalDate();
// today = 2025-12-03

ZonedDateTime targetTime = ZonedDateTime.of(today, lt, zone);
// targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]

// Bước 4: Kiểm tra quá khứ
if (targetTime.isBefore(now)) {
    // 23:00 > 22:15 → false → không vào đây
    targetTime = targetTime.plusDays(1);
}

// Bước 5: Tính khoảng thời gian
Duration duration = Duration.between(now, targetTime);
// duration = PT45M (45 phút)

long delaySeconds = duration.getSeconds();
// delaySeconds = 2700 (45 * 60 = 2700 giây)

// Bước 6: Gán vào scheduleDelaySeconds
scheduleDelaySeconds = (int) delaySeconds;
// scheduleDelaySeconds = 2700
```

**Kết quả**: Lên lịch tắt đèn sau **2700 giây** (45 phút)

---

### 3.2 Ví dụ 2: scheduleTime là quá khứ

**Input**:
```java
scheduleTime = "23:00"
// Giả sử hiện tại: 2025-12-03T23:30:00+07:00 (11:30 tối)
```

**Code thực thi**:
```java
// Bước 1-3: Giống ví dụ 1
ZonedDateTime now = ZonedDateTime.now(zone);
// now = 2025-12-03T23:30:00+07:00[Asia/Ho_Chi_Minh]

ZonedDateTime targetTime = ZonedDateTime.of(today, lt, zone);
// targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]

// Bước 4: Kiểm tra quá khứ
if (targetTime.isBefore(now)) {
    // 23:00 < 23:30 → true → VÀO ĐÂY
    targetTime = targetTime.plusDays(1);
    // targetTime = 2025-12-04T23:00:00+07:00[Asia/Ho_Chi_Minh] (ngày mai)
}

// Bước 5: Tính khoảng thời gian
Duration duration = Duration.between(now, targetTime);
// duration = PT23H30M (23 giờ 30 phút)

long delaySeconds = duration.getSeconds();
// delaySeconds = 84600 (23.5 * 3600 = 84600 giây)
```

**Kết quả**: Lên lịch tắt đèn sau **84600 giây** (23.5 giờ = ngày mai 11 giờ đêm)

---

### 3.3 Ví dụ 3: ISO-8601 format

**Input**:
```java
scheduleTime = "2025-12-03T23:00:00+07:00"
```

**Code thực thi**:
```java
if (scheduleTime.contains("T")) {
    // "2025-12-03T23:00:00+07:00".contains("T") → true
    targetTime = ZonedDateTime.parse(scheduleTime);
    // targetTime = 2025-12-03T23:00:00+07:00[Asia/Ho_Chi_Minh]
    // (Timezone được parse từ +07:00)
}
```

**Kết quả**: Parse trực tiếp, không cần ghép `LocalDate` và `LocalTime`

---

## 🔍 PHẦN 4: CÁC METHOD HỮU ÍCH KHÁC

### 4.1 Format thời gian thành string

**Code**:
```java
ZonedDateTime now = ZonedDateTime.now(zone);

// Format theo pattern
DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
String formatted = now.format(formatter);
// formatted = "03/12/2025 22:15:30"

// Format ISO-8601
String iso = now.toString();
// iso = "2025-12-03T22:15:30+07:00[Asia/Ho_Chi_Minh]"
```

---

### 4.2 So sánh thời gian

**Code**:
```java
ZonedDateTime time1 = ZonedDateTime.parse("2025-12-03T22:00:00+07:00");
ZonedDateTime time2 = ZonedDateTime.parse("2025-12-03T23:00:00+07:00");

boolean isBefore = time1.isBefore(time2);   // true (22:00 < 23:00)
boolean isAfter = time1.isAfter(time2);     // false (22:00 không > 23:00)
boolean isEqual = time1.isEqual(time2);     // false (không bằng)
int compare = time1.compareTo(time2);        // -1 (time1 < time2)
```

---

### 4.3 Thao tác thời gian (cộng/trừ)

**Code**:
```java
ZonedDateTime now = ZonedDateTime.now(zone);

// Cộng thêm
ZonedDateTime future = now.plusSeconds(60);      // +60 giây
ZonedDateTime future2 = now.plusMinutes(30);     // +30 phút
ZonedDateTime future3 = now.plusHours(2);       // +2 giờ
ZonedDateTime future4 = now.plusDays(1);        // +1 ngày
ZonedDateTime future5 = now.plusWeeks(1);       // +1 tuần
ZonedDateTime future6 = now.plusMonths(1);      // +1 tháng
ZonedDateTime future7 = now.plusYears(1);      // +1 năm

// Trừ đi
ZonedDateTime past = now.minusSeconds(60);      // -60 giây
ZonedDateTime past2 = now.minusMinutes(30);     // -30 phút
ZonedDateTime past3 = now.minusHours(2);        // -2 giờ
ZonedDateTime past4 = now.minusDays(1);         // -1 ngày
```

---

### 4.4 Lấy từng phần của thời gian

**Code**:
```java
ZonedDateTime now = ZonedDateTime.now(zone);
// now = 2025-12-03T22:15:30+07:00[Asia/Ho_Chi_Minh]

int year = now.getYear();           // 2025
int month = now.getMonthValue();    // 12
int day = now.getDayOfMonth();      // 3
int hour = now.getHour();           // 22
int minute = now.getMinute();       // 15
int second = now.getSecond();       // 30
int nano = now.getNano();           // 123000000 (nanoseconds)
```

---

## 🎯 PHẦN 5: TÓM TẮT

### 5.1 Các class chính

| Class | Mục đích | Ví dụ |
|-------|----------|-------|
| `ZoneId` | Múi giờ | `ZoneId.of("Asia/Ho_Chi_Minh")` |
| `ZonedDateTime` | Thời gian đầy đủ + timezone | `2025-12-03T22:15:30+07:00` |
| `LocalTime` | Chỉ giờ:phút:giây | `23:00:00` |
| `LocalDate` | Chỉ ngày:tháng:năm | `2025-12-03` |
| `Duration` | Khoảng thời gian | `PT45M` (45 phút) |

### 5.2 Các method quan trọng

| Method | Mục đích | Ví dụ |
|--------|----------|-------|
| `ZonedDateTime.now(zone)` | Lấy thời gian hiện tại | `ZonedDateTime.now(zone)` |
| `LocalTime.parse("23:00")` | Parse string → LocalTime | `LocalTime.parse("23:00")` |
| `ZonedDateTime.of(date, time, zone)` | Ghép date + time + zone | `ZonedDateTime.of(today, lt, zone)` |
| `Duration.between(start, end)` | Tính khoảng thời gian | `Duration.between(now, targetTime)` |
| `duration.getSeconds()` | Lấy số giây | `duration.getSeconds()` |
| `targetTime.isBefore(now)` | So sánh thời gian | `targetTime.isBefore(now)` |
| `targetTime.plusDays(1)` | Cộng thêm ngày | `targetTime.plusDays(1)` |

### 5.3 Luồng xử lý thời gian trong code

```
1. Lấy thời gian hiện tại
   ZonedDateTime.now(zone)
    ↓
2. Parse scheduleTime từ string
   LocalTime.parse("23:00")
    ↓
3. Ghép với ngày hôm nay
   ZonedDateTime.of(today, lt, zone)
    ↓
4. Kiểm tra quá khứ
   if (targetTime.isBefore(now)) → plusDays(1)
    ↓
5. Tính khoảng thời gian
   Duration.between(now, targetTime).getSeconds()
    ↓
6. Lên lịch với scheduler
   scheduler.schedule(..., delaySeconds, SECONDS)
```

---

## 🎉 KẾT LUẬN

**Cách code lấy thời gian thực**:
1. ✅ Dùng `ZonedDateTime.now(zone)` → lấy từ **system clock**
2. ✅ System clock lấy từ **OS**
3. ✅ OS lấy từ **hardware clock (RTC)**

**Cách code xử lý thời gian**:
1. ✅ Parse string → `LocalTime` hoặc `ZonedDateTime`
2. ✅ Ghép `LocalDate` + `LocalTime` + `ZoneId` → `ZonedDateTime`
3. ✅ Tính khoảng thời gian với `Duration.between()`
4. ✅ Xử lý trường hợp quá khứ với `isBefore()` và `plusDays()`

**Java Time API** rất mạnh và dễ sử dụng, đảm bảo tính toán thời gian chính xác! 🕐

