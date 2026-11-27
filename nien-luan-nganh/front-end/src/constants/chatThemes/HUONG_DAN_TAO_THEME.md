# HƯỚNG DẪN TẠO CHỦ ĐỀ (THEME) TÙY CHỈNH CHO PHÒNG CHAT

Tài liệu này hướng dẫn bạn cách tự tạo thêm các chủ đề hình nền nghệ thuật mới cho hệ thống chat Feam/Bluespace, đảm bảo hình nền khớp hoàn hảo với giao diện, không bị méo mó, và các thành phần chữ/nút luôn tương phản rõ ràng, đẹp mắt.

---

## 1. Cấu trúc thư mục Theme trong mã nguồn

Tất cả các chủ đề tùy chỉnh được đặt tại:
`front-end/src/constants/chatThemes/`

```text
chatThemes/
├── index.js                     # File tổng hợp toàn bộ theme (gradient + nghệ thuật + trích xuất màu)
├── HUONG_DAN_TAO_THEME.md       # Tài liệu này
└── customPresetThemes/          # Thư mục lưu các file định nghĩa theme hình ảnh tùy chỉnh
    ├── cyberCity.js             # Mẫu: Thành phố Cyberpunk
    ├── starryNight.js           # Mẫu: Bầu trời sao đêm
    ├── animeLandscape.js        # Mẫu: Bình minh Anime
    └── cozyCoffee.js            # Mẫu: Quán cà phê ấm áp
```

---

## 2. Tiêu chuẩn thiết kế Hình nền để Khớp Giao diện

Khi tạo ảnh nền cho khung chat, cần tuân thủ các quy chuẩn sau:

| Tiêu chí | Khuyến nghị | Lý do |
| :--- | :--- | :--- |
| **Tỷ lệ khung hình** | `16:9` hoặc `16:10` | Khớp với màn hình máy tính thông dụng |
| **Độ phân giải chuẩn** | `1920 x 1080 px` hoặc `2560 x 1440 px` | Sắc nét trên màn hình Full HD & 2K |
| **Dung lượng tệp** | Dưới `600 KB` (Khuyên dùng định dạng `.webp` hoặc `.jpg` nén 80%) | Tải nhanh, không gây giật lag khi chuyển phòng chat |
| **Vùng trọng tâm (Focal Point)** | Nằm ở **2/3 phía trên và lệch sang phải/trái** | Tránh bị thanh gõ tin nhắn (`ChatInput`) bên dưới che khuất |
| **Màu sắc nền** | Tránh các vùng hoa văn có độ tương phản quá gắt hoặc quá rối | Giúp tin nhắn dạng văn bản luôn dễ đọc |

> [!TIP]
> Hệ thống hiển thị sử dụng thuộc tính:
> ```css
> background-size: cover;
> background-position: center center;
> background-repeat: no-repeat;
> ```
> Giúp ảnh tự động co giãn thông minh, không bao giờ bị méo hình trên cả máy tính lẫn điện thoại di động!

---

## 3. Cấu trúc của một File Theme Nghệ thuật

Để tạo một theme mới, bạn chỉ cần tạo một file `.js` mới trong thư mục `customPresetThemes/` (ví dụ: `myFantasyForest.js`) theo mẫu dưới đây:

```javascript
/**
 * Chủ đề: Rừng Thần Tiên (Fantasy Forest)
 */
export default {
  // 1. Định danh duy nhất (không trùng lặp)
  id: 'preset_fantasy_forest',

  // 2. Tên hiển thị trên giao diện người dùng
  name: 'Rừng Thần Tiên',

  // 3. Loại theme ('image')
  type: 'image',

  // 4. Ảnh thu nhỏ hiển thị trong ô vuông chọn theme (kích thước khoảng 300x300px)
  thumbnail: 'https://link-anh-cua-ban.com/thumb.jpg',

  // 5. Ảnh nền chất lượng cao hiển thị cho toàn bộ khung chat (1920x1080px)
  backgroundImage: 'https://link-anh-cua-ban.com/wallpaper.jpg',

  // 6. Lớp phủ tương phản (Overlay):
  // - Nếu ảnh sáng: dùng 'rgba(255, 255, 255, 0.15)' đến 'rgba(255, 255, 255, 0.3)'
  // - Nếu ảnh tối: dùng 'rgba(15, 23, 42, 0.4)' đến 'rgba(15, 23, 42, 0.55)'
  overlay: 'rgba(15, 23, 42, 0.4)',

  // 7. Ảnh này thuộc tone tối hay sáng: true nếu là nền tối, false nếu là nền sáng
  isDark: true,

  // 8. Bảng màu quy định các thành phần giao diện khung chat
  colors: {
    // Màu điểm nhấn (nút gửi, icon hover, focus viền)
    accent: '#10b981',
    accentGlow: 'rgba(16, 185, 129, 0.25)',

    // Màu bong bóng tin nhắn của chính bạn gửi đi
    sendBubbleBg: 'linear-gradient(135deg, #059669, #10b981)',
    sendBubbleText: '#ffffff',

    // Màu bong bóng tin nhắn của đối phương / người khác trong phòng
    receiveBubbleBg: 'rgba(30, 41, 59, 0.92)', // Nền kính mờ (frosted glass) sang trọng
    receiveBubbleText: '#f8fafc',              // Màu chữ người khác
    receiveBubbleBorder: 'rgba(255, 255, 255, 0.15)',

    // Màu thanh gõ tin nhắn (ChatInput)
    inputBg: 'rgba(30, 41, 59, 0.85)',
    inputBorder: 'rgba(16, 185, 129, 0.35)',

    // Màu thanh tiêu đề phòng chat (ChatHeader)
    headerBg: 'rgba(15, 23, 42, 0.88)',
    headerText: '#f8fafc'
  }
}
```

---

## 4. Các bước để đăng ký Theme mới vào Hệ thống

Sau khi tạo xong file theme (ví dụ `myFantasyForest.js`):

1. Mở file `front-end/src/constants/chatThemes/index.js`.
2. Import file theme của bạn ở đầu file:
   ```javascript
   import myFantasyForest from './customPresetThemes/myFantasyForest'
   ```
3. Thêm vào mảng `PRESET_IMAGE_THEMES`:
   ```javascript
   export const PRESET_IMAGE_THEMES = [
     cyberCity,
     starryNight,
     animeLandscape,
     cozyCoffee,
     myFantasyForest // <-- Thêm vào đây
   ]
   ```
4. Lưu file. Giao diện người dùng trong phần Cài đặt nhóm / Chat riêng sẽ **tự động cập nhật** ô theme hình vuông mới với đầy đủ hiệu ứng và màu sắc bạn đã cấu hình!
