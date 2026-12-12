# Lướt Ảnh – dọn thư viện ảnh kiểu Tinder

- Lướt **trái** = cho vào thùng rác (không hỏi xác nhận), lướt **phải** = giữ ảnh.
- Thùng rác trong app: khôi phục từng ảnh hoặc tất cả, hoặc **Xóa vĩnh viễn**.
- Chạm vào ảnh để xem phóng to (chụm 2 ngón để zoom, chạm 2 lần để phóng nhanh).
- Nút ↻ để hoàn tác lần lướt vừa rồi.
- Lần đầu mở app sẽ tự xin quyền đọc ảnh.

## Build ra file APK bằng GitHub (không cần cài gì)

1. Đăng nhập https://github.com → bấm **New repository** → đặt tên (ví dụ `LuotAnh`) → **Create**.
2. Trong repo mới, bấm **uploading an existing file**, kéo **toàn bộ nội dung** thư mục `LuotAnh` vào
   (bao gồm cả thư mục `.github`, `app`, `gradle` và các file `gradlew`, `*.kts`) → **Commit changes**.
   > Lưu ý: thư mục `.github` bắt đầu bằng dấu chấm nên Windows có thể ẩn – hãy bật "Hiện mục ẩn".
3. Mở tab **Actions** → chờ dòng **Build APK** chuyển sang dấu ✓ xanh (khoảng 5–8 phút).
4. Bấm vào lần chạy đó → cuối trang mục **Artifacts** → tải **LuotAnh-apk** (file .zip chứa `LuotAnh.apk`).
5. Chép `LuotAnh.apk` vào điện thoại và cài (cho phép "Cài ứng dụng không rõ nguồn gốc").

## Build bằng Android Studio
Mở thư mục này trong Android Studio → **Build > Build APK(s)**.
