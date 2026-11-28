package com.nhom8.nien_luan_nganh.service;

import com.nhom8.nien_luan_nganh.dto.request.AiSuggestRequest;
import com.nhom8.nien_luan_nganh.dto.response.AiSuggestionResponse;
import com.nhom8.nien_luan_nganh.entity.Message;
import com.nhom8.nien_luan_nganh.entity.Room;
import com.nhom8.nien_luan_nganh.entity.RoomMember;
import com.nhom8.nien_luan_nganh.entity.User;
import com.nhom8.nien_luan_nganh.enums.MessageType;
import com.nhom8.nien_luan_nganh.enums.SuggestionType;
import com.nhom8.nien_luan_nganh.repository.MessageRepository;
import com.nhom8.nien_luan_nganh.repository.RoomMemberRepository;
import com.nhom8.nien_luan_nganh.repository.RoomRepository;
import com.nhom8.nien_luan_nganh.service.ai.AiPromptBuilder;
import com.nhom8.nien_luan_nganh.service.ai.AiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AiReminderSuggestionTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private RoomMemberRepository roomMemberRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private ChatContextService chatContextService;

    @Mock
    private RateLimiterService rateLimiterService;

    @Mock
    private AiService aiService;

    private ObjectMapper objectMapper;
    private AiSuggestionService aiSuggestionService;

    private UUID roomId;
    private UUID currentUserId;
    private UUID anchorMessageId;
    private Room mockRoom;
    private Message mockAnchorMessage;
    private User mockSender;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        aiSuggestionService = new AiSuggestionService(
                roomRepository,
                roomMemberRepository,
                messageRepository,
                chatContextService,
                rateLimiterService,
                aiService,
                objectMapper
        );

        roomId = UUID.randomUUID();
        currentUserId = UUID.randomUUID();
        anchorMessageId = UUID.randomUUID();

        mockRoom = new Room();
        mockRoom.setRoomId(roomId);

        mockSender = new User();
        mockSender.setUserId(currentUserId);
        mockSender.setUsername("phuthinh");

        mockAnchorMessage = new Message();
        mockAnchorMessage.setMessageId(anchorMessageId);
        mockAnchorMessage.setRoom(mockRoom);
        mockAnchorMessage.setSender(mockSender);
        mockAnchorMessage.setContent("Tối mai 8h tụi mình họp nhóm đồ án nha");
        mockAnchorMessage.setMessageType(MessageType.TEXT);
        mockAnchorMessage.setIsRevoked(false);
    }

    private void mockCommonDependencies() {
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(mockRoom));
        when(roomMemberRepository.findByRoomMemberId_UserIdAndRoomMemberId_RoomId(currentUserId, roomId))
                .thenReturn(Optional.of(new RoomMember()));
        when(messageRepository.findByIdWithSender(anchorMessageId)).thenReturn(Optional.of(mockAnchorMessage));

        Map<String, UUID> codeMap = new HashMap<>();
        codeMap.put("m1", anchorMessageId);
        ChatContextService.ContextResult contextResult = ChatContextService.ContextResult.builder()
                .items(Collections.emptyList())
                .codeToMessageIdMap(codeMap)
                .formattedContextText("[m1] phuthinh: Tối mai 8h tụi mình họp nhóm đồ án nha")
                .build();
        when(chatContextService.extractRecentContext(roomId, mockAnchorMessage)).thenReturn(contextResult);
    }

    @Test
    @DisplayName("Prompt Reminder chứa đầy đủ quy tắc xử lý tiếng Việt và thời gian chuẩn")
    void testExtractReminderPrompt_ContainsVietnameseRules() {
        String prompt = AiPromptBuilder.extractReminderPrompt(
                "[m1] An: Tối mai 8h họp nha",
                "An",
                "Tối mai 8h họp nha",
                "2026-11-23T20:00:00",
                "MONDAY"
        );

        assertNotNull(prompt);
        assertTrue(prompt.contains("Asia/Ho_Chi_Minh (+07:00)"));
        assertTrue(prompt.contains("TEMPORAL RESOLUTION RULES (VIETNAMESE & RELATIVE DATES)"));
        assertTrue(prompt.contains("TIME OF DAY & DEFAULT RULES"));
        assertTrue(prompt.contains("2026-11-23T20:00:00"));
        assertTrue(prompt.contains("Tối mai 8h họp nha"));
    }

    @Test
    @DisplayName("Gợi ý Reminder thành công với đầy đủ ngày giờ, tiêu đề và địa điểm")
    void testSuggestReminder_SuccessWithFullData() {
        mockCommonDependencies();

        String aiJson = """
                {
                  "found": true,
                  "title": "Họp nhóm đồ án",
                  "description": "Phòng tự học tầng 2",
                  "startAt": "2026-11-24T20:00:00",
                  "endAt": "2026-11-24T21:30:00",
                  "source_codes": ["m1"]
                }
                """;
        when(aiService.generateJson(anyString())).thenReturn(aiJson);

        AiSuggestRequest request = new AiSuggestRequest();
        request.setType(SuggestionType.REMINDER);
        request.setAnchorMessageId(anchorMessageId);

        AiSuggestionResponse response = aiSuggestionService.suggest(roomId, request, currentUserId);

        assertNotNull(response);
        assertTrue(response.isFound());
        assertTrue(response.getData() instanceof AiSuggestionResponse.ReminderSuggestionData);

        AiSuggestionResponse.ReminderSuggestionData data = (AiSuggestionResponse.ReminderSuggestionData) response.getData();
        assertEquals("Họp nhóm đồ án", data.getTitle());
        assertEquals("Phòng tự học tầng 2", data.getDescription());
        assertEquals("2026-11-24T20:00:00", data.getStartAt());
        assertEquals("2026-11-24T21:30:00", data.getEndAt());
        assertTrue(response.getSourceMessageIds().contains(anchorMessageId));
    }

    @Test
    @DisplayName("Tự động dời thời gian sang ngày tiếp theo nếu startAt rơi vào giờ quá khứ trong cùng ngày")
    void testSuggestReminder_AutoRollForwardPastTimeSameDay() {
        mockCommonDependencies();

        ZoneId hcmZone = ZoneId.of("Asia/Ho_Chi_Minh");
        LocalDateTime nowHcm = LocalDateTime.now(hcmZone);

        // Tạo 1 mốc giờ sớm hơn thời điểm hiện tại hôm nay
        LocalDateTime pastHourToday = nowHcm.minusHours(2).withMinute(0).withSecond(0);
        String pastIso = pastHourToday.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);

        String aiJson = String.format("""
                {
                  "found": true,
                  "title": "Họp gấp",
                  "description": null,
                  "startAt": "%s",
                  "endAt": null,
                  "source_codes": ["m1"]
                }
                """, pastIso);
        when(aiService.generateJson(anyString())).thenReturn(aiJson);

        AiSuggestRequest request = new AiSuggestRequest();
        request.setType(SuggestionType.REMINDER);
        request.setAnchorMessageId(anchorMessageId);

        AiSuggestionResponse response = aiSuggestionService.suggest(roomId, request, currentUserId);

        assertNotNull(response);
        assertTrue(response.isFound());
        AiSuggestionResponse.ReminderSuggestionData data = (AiSuggestionResponse.ReminderSuggestionData) response.getData();

        // Kiểm tra startAt đã được tự động dời sang ngày tiếp theo
        LocalDateTime adjustedStart = LocalDateTime.parse(data.getStartAt());
        assertEquals(pastHourToday.plusDays(1).toLocalDate(), adjustedStart.toLocalDate());
        assertEquals(pastHourToday.toLocalTime(), adjustedStart.toLocalTime());
    }

    @Test
    @DisplayName("Loại bỏ endAt nếu endAt sớm hơn hoặc bằng startAt")
    void testSuggestReminder_DiscardsInvalidEndAt() {
        mockCommonDependencies();

        String aiJson = """
                {
                  "found": true,
                  "title": "Họp nhóm",
                  "description": null,
                  "startAt": "2026-11-25T15:00:00",
                  "endAt": "2026-11-25T14:00:00",
                  "source_codes": ["m1"]
                }
                """;
        when(aiService.generateJson(anyString())).thenReturn(aiJson);

        AiSuggestRequest request = new AiSuggestRequest();
        request.setType(SuggestionType.REMINDER);
        request.setAnchorMessageId(anchorMessageId);

        AiSuggestionResponse response = aiSuggestionService.suggest(roomId, request, currentUserId);

        assertNotNull(response);
        assertTrue(response.isFound());
        AiSuggestionResponse.ReminderSuggestionData data = (AiSuggestionResponse.ReminderSuggestionData) response.getData();
        assertEquals("2026-11-25T15:00:00", data.getStartAt());
        assertNull(data.getEndAt(), "endAt trước startAt phải bị loại bỏ thành null");
    }

    @Test
    @DisplayName("Chấp nhận định dạng ngày có khoảng trắng hoặc thiếu giây")
    void testSuggestReminder_HandlesFlexibleDateTimeFormats() {
        mockCommonDependencies();

        String aiJson = """
                {
                  "found": true,
                  "title": "Nộp báo cáo",
                  "description": null,
                  "startAt": "2026-11-26 14:30",
                  "endAt": null,
                  "source_codes": []
                }
                """;
        when(aiService.generateJson(anyString())).thenReturn(aiJson);

        AiSuggestRequest request = new AiSuggestRequest();
        request.setType(SuggestionType.REMINDER);
        request.setAnchorMessageId(anchorMessageId);

        AiSuggestionResponse response = aiSuggestionService.suggest(roomId, request, currentUserId);

        assertNotNull(response);
        assertTrue(response.isFound());
        AiSuggestionResponse.ReminderSuggestionData data = (AiSuggestionResponse.ReminderSuggestionData) response.getData();
        assertEquals("2026-11-26T14:30:00", data.getStartAt());
        // Khi source_codes rỗng, hệ thống tự bù anchorMessageId vào
        assertTrue(response.getSourceMessageIds().contains(anchorMessageId));
    }

    @Test
    @DisplayName("Trả về found: false nếu AI không phát hiện lịch hẹn hoặc title trống")
    void testSuggestReminder_NotFoundOrEmptyTitle() {
        mockCommonDependencies();

        String aiJsonNotFound = """
                {
                  "found": false,
                  "title": null,
                  "description": null,
                  "startAt": null,
                  "endAt": null,
                  "source_codes": []
                }
                """;
        when(aiService.generateJson(anyString())).thenReturn(aiJsonNotFound);

        AiSuggestRequest request = new AiSuggestRequest();
        request.setType(SuggestionType.REMINDER);
        request.setAnchorMessageId(anchorMessageId);

        AiSuggestionResponse response = aiSuggestionService.suggest(roomId, request, currentUserId);

        assertNotNull(response);
        assertFalse(response.isFound());
        assertNull(response.getData());
    }

    @Test
    @DisplayName("ChatContextService: Dừng quét ngữ cảnh cũ khi gặp ranh giới chuyển chủ đề (ê thêm nữa là...)")
    void testExtractRecentContext_TopicShiftBoundary() {
        ChatContextService realContextService = new ChatContextService(messageRepository);

        LocalDateTime now = LocalDateTime.now();
        List<Message> beforeMessagesFromRepo = new ArrayList<>();

        // Giả lập danh sách từ Repository trả về theo thứ tự thời gian giảm dần (mới nhất -> cũ nhất)
        // Anchor là: "okay chốt đi" (now)
        // Các tin trước đó:
        Message m10 = new Message(); m10.setMessageId(UUID.randomUUID()); m10.setContent("có trùng lịch bạn hong"); m10.setCreatedAt(now.minusSeconds(10));
        Message m9 = new Message(); m9.setMessageId(UUID.randomUUID()); m9.setContent("à ở vịnh hạ long"); m9.setCreatedAt(now.minusSeconds(20));
        Message m8 = new Message(); m8.setMessageId(UUID.randomUUID()); m8.setContent("okay mà ở đâu mình quên rồi"); m8.setCreatedAt(now.minusSeconds(30));
        Message m7 = new Message(); m7.setMessageId(UUID.randomUUID()); m7.setContent("có hả"); m7.setCreatedAt(now.minusSeconds(40));
        Message m6 = new Message(); m6.setMessageId(UUID.randomUUID()); m6.setContent("ủa"); m6.setCreatedAt(now.minusSeconds(50));
        Message m5 = new Message(); m5.setMessageId(UUID.randomUUID()); m5.setContent("có chuyến dã ngoại từ 7h sáng tới 10h tối"); m5.setCreatedAt(now.minusSeconds(60));
        Message m4 = new Message(); m4.setMessageId(UUID.randomUUID()); m4.setContent("ê thêm nữa là tuần sau"); m4.setCreatedAt(now.minusSeconds(70));
        Message m3 = new Message(); m3.setMessageId(UUID.randomUUID()); m3.setContent("okay"); m3.setCreatedAt(now.minusSeconds(80));
        Message m2 = new Message(); m2.setMessageId(UUID.randomUUID()); m2.setContent("10h tới 12h nha nha"); m2.setCreatedAt(now.minusSeconds(90));
        Message m1 = new Message(); m1.setMessageId(UUID.randomUUID()); m1.setContent("ê hoi 10h đi"); m1.setCreatedAt(now.minusSeconds(100));

        // Repo trả về từ mới đến cũ: m10, m9, ..., m1
        beforeMessagesFromRepo.add(m10);
        beforeMessagesFromRepo.add(m9);
        beforeMessagesFromRepo.add(m8);
        beforeMessagesFromRepo.add(m7);
        beforeMessagesFromRepo.add(m6);
        beforeMessagesFromRepo.add(m5);
        beforeMessagesFromRepo.add(m4);
        beforeMessagesFromRepo.add(m3);
        beforeMessagesFromRepo.add(m2);
        beforeMessagesFromRepo.add(m1);

        when(messageRepository.findRecentContextMessages(eq(roomId), any(), any(), any()))
                .thenReturn(beforeMessagesFromRepo);
        when(messageRepository.findRecentContextMessagesAfter(eq(roomId), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        Message anchor = new Message();
        anchor.setMessageId(UUID.randomUUID());
        anchor.setContent("okay chốt đi");
        anchor.setCreatedAt(now);

        ChatContextService.ContextResult result = realContextService.extractRecentContext(roomId, anchor);

        assertNotNull(result);
        String formatted = result.getFormattedContextText();

        // Ngữ cảnh PHẢI chứa thông tin của sự kiện 2:
        assertTrue(formatted.contains("ê thêm nữa là tuần sau"));
        assertTrue(formatted.contains("có chuyến dã ngoại từ 7h sáng tới 10h tối"));
        assertTrue(formatted.contains("à ở vịnh hạ long"));
        assertTrue(formatted.contains("okay chốt đi"));

        // Ngữ cảnh KHÔNG ĐƯỢC CHỨA thông tin sự kiện cũ (10h tới 12h, ê hoi 10h đi)
        assertFalse(formatted.contains("10h tới 12h nha nha"));
        assertFalse(formatted.contains("ê hoi 10h đi"));
    }

    @Test
    @DisplayName("ChatContextService: Lấy thêm các tin nhắn bổ sung giờ/địa điểm sau anchor trong vòng 10 phút")
    void testExtractRecentContext_IncludeMessagesAfterAnchor() {
        ChatContextService realContextService = new ChatContextService(messageRepository);

        LocalDateTime now = LocalDateTime.now();

        // Anchor là tin mở đầu: "mai đi học bài nha"
        Message anchor = new Message();
        anchor.setMessageId(UUID.randomUUID());
        anchor.setContent("mai đi học bài nha");
        anchor.setCreatedAt(now);

        // Không có tin nào trước anchor
        when(messageRepository.findRecentContextMessages(eq(roomId), any(), any(), any()))
                .thenReturn(Collections.emptyList());

        // Các tin nhắn sau anchor bổ sung giờ/địa điểm
        List<Message> afterMessagesFromRepo = new ArrayList<>();
        Message after1 = new Message(); after1.setMessageId(UUID.randomUUID()); after1.setContent("mấy giờ, mà ở đâu á"); after1.setCreatedAt(now.plusMinutes(1));
        Message after2 = new Message(); after2.setMessageId(UUID.randomUUID()); after2.setContent("chắc tầm 7h sáng"); after2.setCreatedAt(now.plusMinutes(2));
        Message after3 = new Message(); after3.setMessageId(UUID.randomUUID()); after3.setContent("học tới 10h"); after3.setCreatedAt(now.plusMinutes(3));

        afterMessagesFromRepo.add(after1);
        afterMessagesFromRepo.add(after2);
        afterMessagesFromRepo.add(after3);

        when(messageRepository.findRecentContextMessagesAfter(eq(roomId), any(), any(), any()))
                .thenReturn(afterMessagesFromRepo);

        ChatContextService.ContextResult result = realContextService.extractRecentContext(roomId, anchor);

        assertNotNull(result);
        String formatted = result.getFormattedContextText();

        // Ngữ cảnh phải chứa cả anchor và các tin nhắn bổ sung sau anchor
        assertTrue(formatted.contains("mai đi học bài nha"));
        assertTrue(formatted.contains("mấy giờ, mà ở đâu á"));
        assertTrue(formatted.contains("chắc tầm 7h sáng"));
        assertTrue(formatted.contains("học tới 10h"));

        // Kiểm tra thứ tự: [m1] là anchor, [m2], [m3], [m4] là các tin sau
        assertEquals(4, result.getItems().size());
        assertEquals("m1", result.getItems().get(0).getCode());
        assertEquals("mai đi học bài nha", result.getItems().get(0).getContent());
        assertEquals("m2", result.getItems().get(1).getCode());
        assertEquals("m mấy giờ, mà ở đâu á".substring(2), result.getItems().get(1).getContent());
        assertEquals("m3", result.getItems().get(2).getCode());
        assertEquals("chắc tầm 7h sáng", result.getItems().get(2).getContent());
        assertEquals("m4", result.getItems().get(3).getCode());
        assertEquals("học tới 10h", result.getItems().get(3).getContent());
    }

    @Test
    @DisplayName("AiPromptBuilder: Kiểm tra nhận diện topic shift và event closing")
    void testAiPromptBuilder_PatternDetection() {
        assertTrue(AiPromptBuilder.isTopicShift("ê thêm nữa là tuần sau"));
        assertTrue(AiPromptBuilder.isTopicShift("ngoài ra chủ nhật này rảnh"));
        assertTrue(AiPromptBuilder.isTopicShift("với lại mình bận"));
        assertFalse(AiPromptBuilder.isTopicShift("mai đi học nha"));

        assertTrue(AiPromptBuilder.isEventClosing("okay chốt đi"));
        assertTrue(AiPromptBuilder.isEventClosing("chốt nha"));
        assertTrue(AiPromptBuilder.isEventClosing("thống nhất vậy nha"));
        assertFalse(AiPromptBuilder.isEventClosing("ở đâu mình quên rồi"));
    }

    @Test
    @DisplayName("AiPromptBuilder: Prompt phải chứa chỉ dẫn về chuỗi thương lượng và quy tắc hỏi - đáp giờ kết thúc")
    void testAiPromptBuilder_NegotiationAndEndTimeInquiryRules() {
        String prompt = AiPromptBuilder.extractReminderPrompt(
                "[m1] User1: oke đi lúc 5h chiều mai nha\n[m2] User2: oke dị 5h đi, mà đi tới mấy giờ\n[m3] User1: 9h được hong, uống nước nói chuyện xíu rồi về",
                "User1",
                "9h được hong, uống nước nói chuyện xíu rồi về",
                "2026-11-24T17:10:00",
                "TUESDAY");

        assertNotNull(prompt);
        assertTrue(prompt.contains("MULTI-MESSAGE END-TIME INQUIRY & RESPONSE"));
        assertTrue(prompt.contains("NEGOTIATION THREAD OF A SINGLE EVENT"));
        assertTrue(prompt.contains("AM/PM COHERENCE"));
        assertTrue(prompt.contains("9h tối"));
        assertTrue(prompt.contains("5h chiều"));
    }
}
