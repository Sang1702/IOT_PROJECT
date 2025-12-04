# Hướng dẫn chạy script cleanup_lights.sql

## Cách 1: Chạy trực tiếp trong MySQL Command Line

1. Mở Command Prompt hoặc PowerShell
2. Kết nối MySQL:
   ```bash
   mysql -u root -p
   ```
3. Nhập password: `sbqpro2004`
4. Chọn database:
   ```sql
   USE test;
   ```
5. Chạy các lệnh SQL:
   ```sql
   DELETE FROM lights WHERE id != 1;
   
   INSERT INTO lights (id, name, type, is_on, brightness, code)
   VALUES (1, 'LED', 'bedroom', false, 0, 'LED_001')
   ON DUPLICATE KEY UPDATE
       name = 'LED',
       type = 'bedroom';
   ```
6. Kiểm tra kết quả:
   ```sql
   SELECT * FROM lights;
   ```
   (Phải chỉ còn 1 dòng với id=1, name='LED')
7. Thoát MySQL:
   ```sql
   EXIT;
   ```

## Cách 2: Chạy script từ file (nếu MySQL đã cấu hình PATH)

```bash
mysql -u root -p test < iot_backend/cleanup_lights.sql
```

## Sau khi chạy xong:

1. **Restart backend** (nếu đang chạy):
   - Dừng backend (Ctrl+C)
   - Chạy lại: `cd iot_backend && mvn spring-boot:run`

2. **Kiểm tra frontend**:
   - Mở trình duyệt, vào `http://localhost:5173`
   - Dashboard phải chỉ hiển thị **1 đèn** tên "LED"
   - Sidebar cũng chỉ có 1 đèn

3. **Test chatbot**:
   - Thử nói "bật đèn" hoặc "tắt đèn"
   - Chatbot sẽ tự động chọn đèn duy nhất (id=1)

