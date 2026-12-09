# ⚽ KQ Bóng Đá Pro (Android)

Ứng dụng Android theo dõi **tỷ số trực tuyến, lịch thi đấu, bảng xếp hạng, diễn biến tiếng Việt và thống kê chi tiết** các giải bóng đá hàng đầu châu Âu theo **Giờ Việt Nam (GMT+7)**, tích hợp sẵn tính năng **tự động cập nhật OTA qua GitHub Releases**.

## ✨ Tính năng nổi bật (v1.8.0)
- **Tách cầu thủ ghi bàn theo từng đội**: Hiển thị 2 cột rõ ràng Đội nhà (trái, xanh lục) và Đội khách (phải, xanh dương) ngay trên thẻ trận đấu và màn hình Chi tiết; tự động gom nhiều bàn của cùng cầu thủ (`Saka 9', 43' (P)`), phân rõ `(OG)` / `(P)`, kèm nhãn đội phân màu trên Timeline.
- **Tỷ số trực tuyến chuẩn GMT+7**: Ngoại Hạng Anh, Cúp C1 Châu Âu, La Liga, Serie A, Bundesliga, Ligue 1, Cúp C2, Cúp FA.
- **Hiển thị chuẩn trạng thái**: Trực tiếp (LIVE), Nghỉ giữa hiệp (HT), Hiệp phụ (AET), Luân lưu (PEN), Hoãn/Hủy, và đầy đủ ngày + giờ bóng lăn cho trận sắp đấu.
- **Giao diện Sport Dark Pro**: Thiết kế tối hiện đại, viền nhấn đỏ cho trận đang đá, tìm kiếm nhanh CLB, bảng xếp hạng có dải màu phân vùng C1/C2/Xuống hạng và tối ưu cho màn hình điện thoại nhỏ.
- **Chi tiết trận đấu & Dịch tiếng Việt**: Diễn biến, tình huống VAR, thẻ phạt, thay người dịch sang tiếng Việt cùng thống kê đối đầu trực quan; hỗ trợ kéo làm mới và ghim yêu thích/nhắc nhở.
- **Nhắc nhở trước giờ bóng lăn 15 phút**: Lưu lịch bền vững kể cả sau khi khởi động lại máy.
- **Tự động cập nhật từ GitHub**: Kiểm tra bản mới qua GitHub Releases API, hiển thị ghi chú phiên bản, thanh tiến trình tải APK và mở trình cài đặt trực tiếp trong app.

## 📲 Tải ứng dụng
Tải tệp `.apk` mới nhất tại mục **[Releases](https://github.com/caothuspam2010-design/KQ-BongDa/releases/latest)**.

## 🛠️ Phát hành phiên bản mới (OTA)
1. Tăng `versionCode` và `versionName` trong `app/build.gradle`.
2. Đảm bảo giữ nguyên tệp `keystore/kqbongda-release.jks` và `keystore.properties` (không đẩy lên Git) để người dùng cài đè trực tiếp không bị xung đột chữ ký.
3. Chạy `.\gradlew.bat testDebugUnitTest assembleRelease`.
4. Tạo GitHub Release mới với tag `v<versionName>` và đính kèm tệp `KQ_BongDa_v<versionName>.apk`. Ứng dụng sẽ tự động phát hiện bản mới khi mở hoặc khi bấm nút **Cập nhật**.
