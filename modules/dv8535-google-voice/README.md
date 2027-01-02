# DV8535 - Google Voice Search

> Bản này chuyển từ module cùng tên của SEI500VT. Khác biệt: kiểm tra đúng máy DV8535, xin quyền xem danh sách app (Android 11+) và quyền mở app từ nền (Android 12).
>
> Đã thử trên DV8535 (module nằm sẵn trong ROM): nút giọng nói trên remote Bluetooth mở Google Voice Search 2.2, trang karaoke hiện kết quả. **Chưa thử trên DV8535:** các hàng TiviMate, TV360, MyTV, Netflix, Nuvio.

Module Magisk cho DV8535 (ViettelTV 4K BOX, tên máy `VTTV-SD4K-20`), Android 12, Magisk 27007. Chuyển từ module Cube3 Google Voice v0.15.0. Dùng Google Voice Search 2.2 có sẵn trong ROM. Không cần Zygisk.

- **Kênh TV:** nói "VTV1", hiện hàng của FPT Play, VTVgo, TV360, MyTV, TiviMate nếu máy có app đó. "Mở luôn kênh" bật trong cài đặt.
- **Phim:** hàng Nuvio và Netflix nếu có app.
- **Mở app:** "mở Netflix", hoặc lệnh riêng tự đặt. Có sẵn lệnh "tìm kiếm giọng nói" để mở app cài đặt của module.
- **YouTube:** "mở bài ...", "mở video ...".
- **Karaoke:** nói "karaoke ..." (hoặc chỉ tên bài, nếu chọn "Mọi tên bài"), mở trang chỉ có các bài karaoke trên YouTube, 4 bài một hàng, cuộn xuống tự tải thêm. Tìm phim thì nói "phim ...". Đổi trong cài đặt: Mọi tên bài, Khi nói karaoke, Tắt.
- **Cài đặt:** nút Action của module trong Magisk, hoặc app "Tìm kiếm giọng nói".

Đã bỏ so với bản Cube: thay nút Alexa, micro trên thân máy, "OK Google", đọc chữ vào bàn phím Fire TV, cấp micro cho app, tắt tiếng "bing".

Build: `./build.sh` (Android SDK, JDK, python3) ra file zip trong `dist/`. Khóa ký ở `../keys`: giữ lại và không chia sẻ; ký bằng khóa khác thì app mất cài đặt khi cập nhật.
Danh sách kênh và phim vẫn cập nhật hằng tuần từ `modules/cube3-google-voice/app/assets/` trong kho Cube3-ModuleStore; riêng VTVgo và TV360 lấy từ trang của chính dịch vụ đó.
