-- Script để xóa các đèn không cần thiết, chỉ giữ lại 1 đèn
-- Chạy script này trong MySQL để giữ lại chỉ đèn id=1

-- Xóa tất cả đèn ngoại trừ id=1
DELETE FROM lights WHERE id != 1;

-- Nếu đèn id=1 chưa tồn tại, tạo mới
INSERT INTO lights (id, name, type, is_on, brightness, code)
VALUES (1, 'LED', 'bedroom', false, 0, 'LED_001')
ON DUPLICATE KEY UPDATE
    name = 'LED',
    type = 'bedroom';

-- Kiểm tra kết quả
SELECT * FROM lights;

