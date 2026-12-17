# ⚽ KQ Bóng Đá Pro v2.0.0 (Android & Android TV)

Ứng dụng Android toàn diện theo dõi **tỷ số trực tuyến, sơ đồ đội hình sân cỏ, phong độ, lịch thi đấu, bảng xếp hạng, hồ sơ CLB, cảnh báo bàn thắng trực tiếp** các giải bóng đá hàng đầu thế giới theo **Giờ Việt Nam (GMT+7)**, tích hợp **Widget màn hình chính** và **tự động cập nhật OTA qua GitHub Releases**.

## ✨ Tính năng nổi bật (v2.0.0)
- **Chế độ "Tất cả giải" & 16 giải đấu lớn**: Gom nhóm trận đấu theo từng giải với bộ đếm số trận trực quan trên chip lọc; mở rộng thêm Cúp C3 Châu Âu, Carabao Cup, Cúp Nhà Vua, Coppa Italia, Cúp QG Đức, Saudi Pro League, MLS và World Cup.
- **Sơ đồ đội hình sân cỏ (Lineups)**: Vẽ sơ đồ chiến thuật trực quan (`4-2-3-1`, `4-3-3`, `3-5-2`...) kèm số áo, danh sách dự bị và đánh dấu cầu thủ vào/rời sân.
- **Phong độ 5 trận & Hồ sơ CLB**: Bấm vào bất kỳ CLB nào từ BXH hoặc màn hình Chi tiết để xem phong độ, kết quả gần đây và lịch sắp đấu riêng.
- **Tách cầu thủ ghi bàn 2 cột & Chia sẻ nhanh**: Hiển thị riêng Đội nhà / Đội khách, gom nhiều bàn cùng cầu thủ, chia sẻ nhanh qua Zalo/Messenger và tự làm mới 30 giây/lần khi trận đang đá.
- **Cảnh báo bàn thắng trực tiếp (Goal Alerts)**: Báo rung ngay khi CLB yêu thích ghi bàn hoặc kết thúc trận (cả trong app lẫn chạy nền).
- **Cá nhân hóa & Widget**: Tùy chỉnh giao diện **Tối / Sáng / Theo hệ thống**, thời gian nhắc trước trận (**15 / 30 / 60 phút**), **Widget 4x2 màn hình chính** và bộ nhớ đệm 2 tầng RAM/Disk xem được cả khi ngoại tuyến.
- **Kiến trúc hiện đại & Android TV / Tablet**: Tách 4 Fragment gọn gàng, cập nhật danh sách mượt bằng `DiffUtil`, lưới 2 cột tự động trên màn hình lớn (`sw600dp`) và viền focus D-Pad cho điều khiển Android TV.
- **Tự động cập nhật OTA qua GitHub**: Kiểm tra, tải có thanh tiến trình và cài đè bản mới trực tiếp trong ứng dụng.

## 📲 Tải ứng dụng
Tải tệp `.apk` mới nhất tại mục **[Releases](https://github.com/caothuspam2010-design/KQ-BongDa/releases/latest)**.

## 🛠️ Phát hành phiên bản mới (OTA)
1. Tăng `versionCode` và `versionName` trong `app/build.gradle`.
2. Giữ nguyên tệp `keystore/kqbongda-release.jks` và `keystore.properties` (không đẩy lên Git) để các máy cài đè trực tiếp không bị xung đột chữ ký.
3. Chạy `.\gradlew.bat testDebugUnitTest lintDebug assembleRelease`.
4. Tạo GitHub Release mới với tag `v<versionName>` và đính kèm tệp `KQ_BongDa_v<versionName>.apk`.
