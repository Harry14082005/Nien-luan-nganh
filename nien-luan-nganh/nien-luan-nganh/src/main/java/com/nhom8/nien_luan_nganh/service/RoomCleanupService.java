package com.nhom8.nien_luan_nganh.service;

import com.nhom8.nien_luan_nganh.entity.Message;
import com.nhom8.nien_luan_nganh.entity.Room;
import com.nhom8.nien_luan_nganh.enums.MessageType;
import com.nhom8.nien_luan_nganh.repository.MessageRepository;
import com.nhom8.nien_luan_nganh.repository.NotificationRepository;
import com.nhom8.nien_luan_nganh.repository.PollRepository;
import com.nhom8.nien_luan_nganh.repository.ReminderRepository;
import com.nhom8.nien_luan_nganh.repository.RoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dịch vụ dùng chung để xóa sạch dữ liệu phòng chat (tránh phụ thuộc vòng giữa RoomService và RoomMemberService):
 * - Xóa Polls, Reminders, Notifications, gỡ self-reference repliedMessage, xóa Messages, xóa Room (cascade room_members).
 * - Dọn dẹp toàn bộ ảnh/file liên quan trên Cloudinary hoặc thư mục local.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RoomCleanupService {

    private static final Pattern CLOUDINARY_THEME_PATTERN =
            Pattern.compile("https://res\\.cloudinary\\.com/[^\"\\\\\\s,}]+/chat_app/themes/[^\"\\\\\\s,}]+");
    private static final Pattern LOCAL_THEME_PATTERN =
            Pattern.compile("messages/[a-zA-Z0-9-]+/themes/[^\"\\\\\\s,}]+");

    private final PollRepository pollRepository;
    private final ReminderRepository reminderRepository;
    private final NotificationRepository notificationRepository;
    private final MessageRepository messageRepository;
    private final RoomRepository roomRepository;
    private final FileStorageService fileStorageService;

    @Transactional
    public void deleteRoomAndAllData(Room room) {
        if (room == null || room.getRoomId() == null) {
            return;
        }
        UUID roomId = room.getRoomId();
        List<String> filesToDelete = new ArrayList<>();

        if (room.getRoomAvatarURL() != null && !room.getRoomAvatarURL().isBlank()) {
            filesToDelete.add(room.getRoomAvatarURL());
        }
        String theme = room.getTheme();
        if (theme != null) {
            Matcher cloudMatcher = CLOUDINARY_THEME_PATTERN.matcher(theme);
            if (cloudMatcher.find()) {
                filesToDelete.add(cloudMatcher.group());
            } else {
                Matcher localMatcher = LOCAL_THEME_PATTERN.matcher(theme);
                if (localMatcher.find()) {
                    filesToDelete.add(localMatcher.group());
                }
            }
        }

        // 1. Xóa Polls và Reminders của phòng (cascade xóa options, votes, participants, resources)
        pollRepository.deleteAll(pollRepository.findByRoom_RoomIdOrderByCreatedAtDesc(roomId));
        reminderRepository.deleteAll(reminderRepository.findByRoom_RoomIdOrderByCreatedAtDesc(roomId));

        // 2. Xóa thông báo liên quan đến phòng
        notificationRepository.deleteByRoomId(roomId);

        // 3. Thu thập file/ảnh tin nhắn, gỡ self-reference repliedMessage và xóa toàn bộ tin nhắn
        List<Message> roomMessages = messageRepository.findByRoom_RoomId(roomId);
        for (Message m : roomMessages) {
            if ((m.getMessageType() == MessageType.IMAGE || m.getMessageType() == MessageType.FILE)
                    && m.getContent() != null && !m.getContent().isBlank()) {
                filesToDelete.add(m.getContent().trim());
            }
        }
        messageRepository.clearRepliedMessagesByRoomId(roomId);
        messageRepository.deleteAll(roomMessages);

        // 4. Xóa phòng (cascade xóa room_members)
        roomRepository.delete(room);

        // 5. Dọn file trên Cloudinary / Local
        for (String fileKey : filesToDelete) {
            try {
                fileStorageService.deleteFile(fileKey);
            } catch (Exception e) {
                log.warn("Không thể xóa file {} khi xóa phòng {}: {}", fileKey, roomId, e.getMessage());
            }
        }
    }
}
