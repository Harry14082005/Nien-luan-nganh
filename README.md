# Web nhắn tin tích hợp trợ lý ảo AI (Feam)

> **ĐỀ TÀI NIÊN LUẬN NGÀNH KỸ THUẬT PHẦN MỀM**  
> **Nhóm thực hiện:** Nhóm 8  
> **Tên đề tài:** *Web nhắn tin tích hợp trợ lý ảo AI*

Hệ thống nhắn tin trực tuyến thời gian thực tích hợp trí tuệ nhân tạo (Groq AI), hỗ trợ giao tiếp 1-1, trò chuyện nhóm, cộng tác công việc (bình chọn, nhắc hẹn) và bảng điều khiển quản trị giám sát chi phí AI.

---

## Thành viên nhóm (Nhóm 8)

| Thành viên | Trách nhiệm & Module chức năng đảm nhiệm |
| :--- | :--- |
| **Phú Thịnh** | • Đăng ký, đăng nhập, quản lý tài khoản & thông tin cá nhân.<br>• Tìm kiếm người dùng, tìm kiếm cuộc trò chuyện.<br>• Ghim tin nhắn, quản lý lịch sử trò chuyện.<br>• Tích hợp AI dịch nội dung tin nhắn. |
| **Ngọc Thịnh** | • Nhắn tin cá nhân (1:1) và nhắn tin nhóm (Group Chat).<br>• Tạo và quản lý nhóm chat, phân quyền thành viên (OWNER, ADMIN, MEMBER).<br>• Gửi các loại nội dung: văn bản, hình ảnh, file đính kèm.<br>• Tích hợp AI phát hiện nội dung cần biểu quyết → hỗ trợ tạo Poll. |
| **Tuấn Kiệt** | • Tạo và quản lý lịch hẹn (Reminder) & bình chọn (Poll).<br>• Hệ thống thông báo thời gian thực cho người dùng (Notification).<br>• Tích hợp AI phát hiện nội dung lịch hẹn → hỗ trợ tạo sự kiện/lịch. |

---

## Công nghệ sử dụng

- **Backend:** Java 21, Spring Boot, Spring Security (JWT), Spring Data JPA, WebSocket (STOMP), MySQL
- **Frontend:** Vue 3 (Composition API), Vite, Pinia, Vue Router, Axios, PWA
- **Dịch vụ tích hợp:**
  - **Groq Cloud API:** Dịch tin nhắn đa ngôn ngữ theo ngữ cảnh và gợi ý tạo lịch hẹn / bình chọn thông minh
  - **Cloudinary:** Lưu trữ hình ảnh, tệp đính kèm và ảnh đại diện
  - **Gmail SMTP:** Gửi mã xác thực OTP và khôi phục mật khẩu

---

## Tính năng chính

### 1. Tài khoản & Bảo mật
- Đăng ký tài khoản kèm xác thực OTP 6 chữ số qua Email / SĐT.
- Đăng nhập / Đăng xuất với Access Token & Refresh Token (JWT), mã hóa mật khẩu BCrypt.
- Quên mật khẩu, cập nhật hồ sơ cá nhân, đổi mật khẩu.

### 2. Kết bạn & Quản lý phòng chat
- Tìm kiếm người dùng, gửi / chấp nhận / từ chối lời mời kết bạn, chặn / bỏ chặn.
- Tạo nhóm chat, mời thành viên, tham gia qua mã/link mời, duyệt thành viên và phân quyền quản trị nhóm.

### 3. Nhắn tin thời gian thực
- Gửi / nhận tin nhắn tức thời qua WebSocket (STOMP).
- Hỗ trợ hình ảnh, tệp đính kèm (Cloudinary); tự động chuyển tin nhắn văn bản dài (> 200 từ) thành tệp Markdown (`.md`).
- Trả lời (reply), chỉnh sửa, thu hồi, ghim tin nhắn và thả cảm xúc (reaction).
- Thông báo thời gian thực (toast, popover, đếm số chưa đọc, đánh dấu đã đọc, xóa thông báo).

### 4. Tiện ích cộng tác & Trợ lý ảo AI
- **Bình chọn (Poll):** Tạo bình chọn nhiều lựa chọn, bỏ phiếu và đóng bình chọn ngay trong phòng chat.
- **Nhắc hẹn (Reminder):** Tạo lịch hẹn cá nhân/nhóm, xác nhận tham gia (RSVP) và nhận thông báo nhắc lịch.
- **Dịch thuật AI:** Tự động nhận diện ngôn ngữ và dịch tin nhắn theo ngữ cảnh hội thoại (có lưu cache vào CSDL).
- **Gợi ý thông minh AI:** Phát hiện ngữ cảnh hội thoại để gợi ý tạo nhanh lịch hẹn hoặc bình chọn.

### 5. Quản trị hệ thống (Admin)
- Thống kê tổng quan người dùng, lưu lượng tin nhắn và trạng thái API.
- Quản lý tài khoản người dùng (thêm, sửa, khóa/mở khóa, xóa, khôi phục mật khẩu).
- **Giám sát AI & Chi phí:** Theo dõi lượt gọi, token theo ngày/tháng, biểu đồ 30 ngày, cấu hình hạn mức/ngân sách, khóa hoặc đặt hạn mức riêng cho từng người dùng.
- Kiểm tra kết nối trực tiếp tới các dịch vụ tích hợp (Groq AI, Cloudinary, Gmail SMTP, JWT) và xem nhật ký hoạt động quản trị viên.

---

## Cấu trúc thư mục

```text
Nien-luan-nganh/
├── nien-luan-nganh/
│   ├── nien-luan-nganh/     # Backend (Spring Boot)
│   └── front-end/           # Frontend (Vue 3 + Vite)
└── README.md
```

---

## Hướng dẫn chạy dự án

### 1. Backend (Spring Boot)
1. Tạo database MySQL `chat_db` (hoặc để `createDatabaseIfNotExist=true` tự tạo).
2. Cấu hình biến môi trường / `application.properties` (`spring.datasource.*`, `GROQ_API_KEY`, `CLOUDINARY_*`, `MAIL_*`, `jwt.secret`).
3. Chạy backend:
   ```bash
   cd nien-luan-nganh/nien-luan-nganh
   ./mvnw spring-boot:run
   ```

### 2. Frontend (Vue 3)
```bash
cd nien-luan-nganh/front-end
npm install
npm run dev
```
