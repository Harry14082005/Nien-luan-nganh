package com.nhom8.nien_luan_nganh.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCode {
        // --- Lỗi chung hệ thống (1000 - 1009) ---
        UNCATEGORIZED_EXCEPTION(9999, "Lỗi không xác định từ hệ thống", HttpStatus.INTERNAL_SERVER_ERROR),
        INVALID_KEY(1001, "Mã khóa lỗi không hợp lệ", HttpStatus.BAD_REQUEST),
        UNAUTHENTICATED(1002, "Chưa xác thực thông tin đăng nhập", HttpStatus.UNAUTHORIZED),
        UNAUTHORIZED(1003, "Bạn không có quyền thực hiện hành động này", HttpStatus.FORBIDDEN),
        INVALID_INPUT(1004, "Dữ liệu đầu vào không hợp lệ", HttpStatus.BAD_REQUEST),
        NEW_PASSWORD_SAME_AS_OLD(1005, "Mật khẩu mới không được trùng với mật khẩu hiện tại", HttpStatus.BAD_REQUEST),

        // --- Phân hệ Người dùng & Xác thực (1010 - 10..) ---
        USER_NOT_EXISTED(1010, "Người dùng không tồn tại", HttpStatus.NOT_FOUND),
        USER_EXISTED(1011, "Tên đăng nhập đã tồn tại trên hệ thống", HttpStatus.BAD_REQUEST),
        EMAIL_EXISTED(1012, "Địa chỉ email đã được sử dụng", HttpStatus.BAD_REQUEST),
        PHONE_NUMBER_EXISTED(1013, "Số điện thoại đã được đăng ký", HttpStatus.BAD_REQUEST),
        INVALID_CREDENTIALS(1014, "Tên đăng nhập hoặc mật khẩu không chính xác", HttpStatus.BAD_REQUEST),
        USER_BANNED(1015, "Tài khoản của bạn đã bị khóa bởi quản trị viên", HttpStatus.FORBIDDEN),
        PASSWORD_NOT_MATCH(1016, "Mật khẩu xác nhận không khớp", HttpStatus.BAD_REQUEST),
        // Login & Register
        USERNAME_REQUIRED(1017, "Tên hiển thị không được để trống", HttpStatus.BAD_REQUEST),
        USERNAME_INVALID(1018, "Tên hiển thị phải từ 2 đến 50 ký tự", HttpStatus.BAD_REQUEST),
        EMAIL_REQUIRED(1019, "Email không được để trống", HttpStatus.BAD_REQUEST),
        EMAIL_INVALID(1020, "Email không đúng định dạng", HttpStatus.BAD_REQUEST),
        PASSWORD_REQUIRED(1021, "Mật khẩu không được để trống", HttpStatus.BAD_REQUEST),
        PASSWORD_TOO_SHORT(1022, "Mật khẩu phải từ 6 ký tự trở lên", HttpStatus.BAD_REQUEST),
        CONFIRM_PASSWORD_REQUIRED(1023, "Mật khẩu xác nhận không được để trống", HttpStatus.BAD_REQUEST),
        IDENTIFIER_REQUIRED(1024, "Email hoặc số điện thoại không được để trống", HttpStatus.BAD_REQUEST),
        REFRESH_TOKEN_REQUIRED(1025, "Refresh token không được để trống", HttpStatus.BAD_REQUEST),
        PHONE_REQUIRED(1026, "Số điện thoại không được để trống", HttpStatus.BAD_REQUEST),
        PHONE_INVALID(1027, "Số điện thoại không đúng định dạng", HttpStatus.BAD_REQUEST),
        IDENTIFIER_INVALID(1028, "Email hoặc số điện thoại không đúng định dạng", HttpStatus.BAD_REQUEST),
        OLD_PASSWORD_INCORRECT(1029, "Mật khẩu hiện tại không chính xác", HttpStatus.BAD_REQUEST),

        // -- Phân hệ Xác thực OTP ---
        OTP_REQUIRED(1037, "Vui lòng nhập mã xác thực OTP", HttpStatus.BAD_REQUEST),
        OTP_INVALID(1038, "Mã OTP không chính xác", HttpStatus.BAD_REQUEST),
        OTP_EXPIRED(1039, "Mã OTP đã hết hạn hoặc chưa được gửi", HttpStatus.BAD_REQUEST),
        OTP_TOO_MANY_ATTEMPTS(1040, "Bạn đã nhập sai OTP quá nhiều lần, vui lòng gửi lại mã mới", HttpStatus.BAD_REQUEST),

        // --- Phân hệ Phòng chat & Thành viên (1030 - 1049) ---
        ROOM_NOT_FOUND(1030, "Phòng chat không tồn tại", HttpStatus.NOT_FOUND),
        NOT_ROOM_MEMBER(1031, "Bạn không phải là thành viên trong phòng chat này", HttpStatus.FORBIDDEN),
        ALREADY_IN_ROOM(1032, "Người dùng đã tham gia phòng chat", HttpStatus.BAD_REQUEST),
        ROOM_MEMBER_PENDING(1033, "Yêu cầu tham gia nhóm của bạn đang chờ phê duyệt", HttpStatus.BAD_REQUEST),
        ROOM_MEMBER_NOT_FOUND(1034, "Không tìm thấy thông tin thành viên trong nhóm", HttpStatus.NOT_FOUND),
        NOT_ROOM_ADMIN(1035, "Hành động chỉ dành cho Quản trị viên", HttpStatus.FORBIDDEN),
        LAST_ADMIN_CANNOT_DEMOTE(1036, "Bạn không thể từ chức vì bạn là Quản trị viên duy nhất của nhóm",
                        HttpStatus.BAD_REQUEST),
        INVALID_INVITE_LINK(1036, "Link tham gia nhóm không hợp lệ hoặc không tồn tại", HttpStatus.NOT_FOUND),

        // --- Phân hệ Tin nhắn & Dịch thuật (1050 - 1069) ---
        MESSAGE_NOT_FOUND(1050, "Tin nhắn không tồn tại", HttpStatus.NOT_FOUND),
        MESSAGE_REVOKED(1051, "Tin nhắn đã bị thu hồi", HttpStatus.BAD_REQUEST),
        CANNOT_EDIT_MESSAGE(1052, "Bạn chỉ có thể chỉnh sửa tin nhắn của chính mình", HttpStatus.FORBIDDEN),
        CANNOT_REVOKE_MESSAGE(1053, "Bạn không có quyền thu hồi tin nhắn này", HttpStatus.FORBIDDEN),
        TRANSLATION_FAILED(1054, "Dịch vụ AI không thể hoàn thành việc dịch tin nhắn", HttpStatus.BAD_GATEWAY),
        AI_USER_BLOCKED(1060, "Tài khoản của bạn đã bị tạm khóa quyền sử dụng AI", HttpStatus.TOO_MANY_REQUESTS),
        AI_DAILY_QUOTA_EXCEEDED(1061, "Bạn đã dùng hết hạn mức AI hôm nay, vui lòng thử lại vào ngày mai", HttpStatus.TOO_MANY_REQUESTS),
        AI_GLOBAL_BUDGET_EXCEEDED(1062, "Hệ thống AI tạm thời đạt giới hạn ngân sách tháng", HttpStatus.TOO_MANY_REQUESTS),
        REACTION_INVALID(1055, "Loại cảm xúc tin nhắn không hợp lệ", HttpStatus.BAD_REQUEST),
        MESSAGE_CONTENT_REQUIRED(1056, "Nội dung tin nhắn không được để trống", HttpStatus.BAD_REQUEST),
        REPLIED_MESSAGE_NOT_FOUND(1057, "Tin nhắn phản hồi không tồn tại", HttpStatus.NOT_FOUND),
        REPLIED_MESSAGE_NOT_IN_SAME_ROOM(1058, "Tin nhắn phản hồi không thuộc cùng phòng chat", HttpStatus.BAD_REQUEST),
        PIN_LIMIT_EXCEEDED(1059, "Mỗi phòng chat chỉ được ghim tối đa 5 tin nhắn", HttpStatus.BAD_REQUEST),

        // --- Phân hệ Bình chọn (1070 - 1089) ---
        POLL_NOT_FOUND(1070, "Cuộc bình chọn không tồn tại", HttpStatus.NOT_FOUND),
        POLL_CLOSED(1071, "Cuộc bình chọn đã kết thúc hoặc bị đóng", HttpStatus.BAD_REQUEST),
        POLL_OPTION_NOT_FOUND(1072, "Lựa chọn bình chọn không tồn tại", HttpStatus.NOT_FOUND),
        ALREADY_VOTED(1073, "Bạn đã thực hiện bình chọn cho mục này rồi", HttpStatus.BAD_REQUEST),
        EXISTING_POLL_OPTION(1074, "Lựa chọn đã được tồn tại", HttpStatus.BAD_REQUEST),
        TOO_MANY_REQUESTS(1075, "Bạn gửi quá nhanh, vui lòng thử lại sau", HttpStatus.TOO_MANY_REQUESTS),

        // --- Phân hệ Lịch hẹn / Nhắc nhở (1090 - 1109) ---
        REMINDER_NOT_FOUND(1090, "Lịch hẹn không tồn tại", HttpStatus.NOT_FOUND),
        INVALID_REMINDER_TIME(1091, "Thời gian bắt đầu phải trước thời gian kết thúc", HttpStatus.BAD_REQUEST),
        CANNOT_CANCEL_REMINDER(1092, "Bạn không có quyền hủy lịch hẹn này", HttpStatus.FORBIDDEN),
        REMINDER_ALREADY_COMPLETED(1093, "Lịch hẹn đã diễn ra hoàn tất, không thể chỉnh sửa", HttpStatus.BAD_REQUEST),
        REMINDER_ALREADY_CANCELLED(1094, "Lịch hẹn này đã bị hủy trước đó", HttpStatus.BAD_REQUEST),
        START_TIME_IN_PAST(1095, "Thời gian bắt đầu lịch hẹn không được ở quá khứ", HttpStatus.BAD_REQUEST),

        // --- Phân hệ Quan hệ bạn bè (1110 - 1120) ---
        FRIENDSHIP_NOT_FOUND(1110, "Mối quan hệ bạn bè không tồn tại", HttpStatus.NOT_FOUND),
        FRIEND_REQUEST_EXISTED(1111, "Yêu cầu kết bạn đã được gửi trước đó", HttpStatus.BAD_REQUEST),
        CANNOT_ADD_YOURSELF(1112, "Không thể gửi yêu cầu kết bạn cho chính bản thân", HttpStatus.BAD_REQUEST),

        ALREADY_FRIENDS(1113, "Hai người đã là bạn bè của nhau", HttpStatus.BAD_REQUEST),
        USER_BLOCKED(1114, "Không thể thực hiện do mối quan hệ đã bị chặn", HttpStatus.FORBIDDEN),

        FRIEND_ID_REQUIRED(1115, "ID bạn bè không được để trống", HttpStatus.BAD_REQUEST),
        NOT_FRIEND_REQUEST_RECEIVER(1116, "Bạn không có quyền phản hồi lời mời kết bạn này", HttpStatus.FORBIDDEN),
        USER_ID_REQUIRED(1117, "ID người dùng không được để trống", HttpStatus.BAD_REQUEST),
        INVALID_REQUEST_STATUS(1118, "Trạng thái yêu cầu không hợp lệ", HttpStatus.BAD_REQUEST),
        CANNOT_BLOCK_YOURSELF(1119, "Không thể tự chặn chính bản thân", HttpStatus.BAD_REQUEST),
        BLOCKED_BY_USER(1120, "Bạn đã bị người dùng này chặn", HttpStatus.FORBIDDEN),
        ALREADY_BLOCKED(1121, "Người dùng này đã bị chặn từ trước", HttpStatus.BAD_REQUEST),
        NOTIFICATION_NOT_FOUND(1122, "Không tìm thấy thông báo", HttpStatus.NOT_FOUND),

        // --- Phân hệ Quản trị Admin (1130 - 1140) ---
        CANNOT_MODIFY_SUPER_ADMIN(1130,
                        "Không ai có thể sửa đổi hoặc thao tác lên tài khoản Super Admin ngoại trừ chính họ",
                        HttpStatus.FORBIDDEN),
        CANNOT_DELETE_SUPER_ADMIN(1131, "Tài khoản Super Admin không thể bị xóa khỏi hệ thống", HttpStatus.FORBIDDEN),
        ADMIN_CANNOT_DELETE_ADMIN(1132, "Chỉ có Super Admin mới có quyền xóa hoặc khóa tài khoản Quản trị viên khác",
                        HttpStatus.FORBIDDEN),
        CANNOT_GRANT_SUPER_ADMIN(1133, "Chỉ có Super Admin mới có quyền cấp vai trò Super Admin", HttpStatus.FORBIDDEN);

        private final int code;
        private final String message;
        private final HttpStatus httpStatus;

        ErrorCode(int code, String message, HttpStatus httpStatus) {
                this.code = code;
                this.message = message;
                this.httpStatus = httpStatus;
        }
}