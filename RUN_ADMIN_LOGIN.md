# SAVORY – Admin & Login Upgrade

## 1. Chức năng mới

- **Màn hình đăng nhập chung:** chọn ADMIN / STAFF / KITCHEN / CASHIER.
- **Admin Dashboard:** tổng quan số tài khoản, món ăn, client online và đơn chưa thanh toán.
- **Quản lý tài khoản:** thêm, sửa thông tin, đổi mật khẩu, khóa/mở tài khoản, xóa tài khoản.
- **Quản lý thực đơn:** thêm, sửa tên/danh mục/giá, bật tắt món, xóa món (database sẽ chặn nếu món đã được tham chiếu trong đơn).
- **Giám sát hệ thống:** danh sách phiên client, vai trò, IP, hostname, thời điểm đăng nhập và trạng thái.
- **Bảo mật mật khẩu:** PBKDF2WithHmacSHA256 + salt riêng cho từng tài khoản.
- **Đồng bộ thực đơn:** danh mục client được tải từ bảng `foods` khi khởi động ứng dụng. Sau khi Admin thay đổi thực đơn, đóng và mở lại các cửa sổ STAFF/KITCHEN/CASHIER để tải dữ liệu mới.

## 2. Chuẩn bị MySQL

1. Mở MySQL/XAMPP và tạo database bằng cách import file `database/restaurant_schema.sql` trong phpMyAdmin hoặc MySQL Workbench.
2. Kiểm tra cấu hình kết nối trong `src/database/DatabaseConnection.java` hoặc đặt biến môi trường:
   - `DB_HOST` (mặc định `localhost`)
   - `DB_PORT` (mặc định `3306`)
   - `DB_NAME` (mặc định `restaurant_db`)
   - `DB_USER` (mặc định `root`)
   - `DB_PASSWORD` (mặc định rỗng)
3. Bảng `app_users` được tự tạo và tài khoản demo được seed khi mở màn hình Login lần đầu. Có thể import `database/auth_schema.sql` trước nếu muốn.

## 3. Chạy trên Windows

1. Mở thư mục project bằng Eclipse hoặc VS Code.
2. Bật MySQL và đảm bảo đã import schema.
3. Chạy `start_servers_windows.bat` để bật 2 RMI node ở cổng `1099` và `1100`.
4. Chạy `run_login_windows.bat` để mở màn hình đăng nhập.
5. Đăng nhập bằng tài khoản demo:

| Vai trò | Username | Password |
|---|---|---|
| Admin | `admin` | `admin123` |
| Phục vụ | `staff` | `123456` |
| Bếp | `kitchen` | `123456` |
| Thu ngân | `cashier` | `123456` |

Chọn vai trò tương ứng. Với STAFF/KITCHEN/CASHIER, LoginApp tự kết nối RMI đến host/port đã nhập (mặc định `localhost:1099`, backup `localhost:1100`). Admin làm việc trực tiếp với database, không cần đăng nhập RMI.

## 4. Chạy trên macOS / Linux

```bash
chmod +x start_servers_mac_linux.sh run_login_mac_linux.sh
./start_servers_mac_linux.sh
```

Mở terminal thứ hai:

```bash
./run_login_mac_linux.sh
```

## 5. Tạo tài khoản mới

Đăng nhập Admin → **Quản lý tài khoản** → **Thêm tài khoản**. Chọn vai trò và đặt mật khẩu. Tài khoản bị khóa sẽ không đăng nhập được. Không thể xóa tài khoản Admin đang đăng nhập.

## 6. Lưu ý

- Các tài khoản demo chỉ dùng để chạy thử đồ án; hãy đổi mật khẩu Admin trước khi demo/chạy thật.
- Ứng dụng vẫn giữ các cửa sổ nghiệp vụ STAFF, KITCHEN, CASHIER sẵn có. LoginApp là điểm vào tập trung mới.
- Phần theo dõi client lấy dữ liệu từ `client_sessions`, bảng được RMI server tạo tự động.
- Menu cũ đã được chuyển sang đọc dữ liệu MySQL khi mở ứng dụng. Mã món hiện ánh xạ theo ID 1–24 trong `OrderDAO.foodId`; khi thêm món mới, dùng ID trống trong khoảng này để tương thích với giao thức đặt món hiện tại.
