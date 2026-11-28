package com.nhom8.nien_luan_nganh.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.nhom8.nien_luan_nganh.enums.UserRole;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

//@Data Transfer Object (DTO) chứa thông tin người dùng để trả về cho Client.
//@Lưu ý bảo mật: Tuyệt đối không chứa trường 'password' nhằm bảo vệ mật khẩu người dùng.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserResponse {

  private UUID userId;
  private String username;
  private String email;
  private String phoneNumber;
  private String avatarUrl;
  private String gender;
  private String preferredLanguage;
  private Boolean autoTranslate;
  private Boolean aiSuggestionsEnabled;
  private Boolean messageNotifications;
  private Boolean readReceiptsEnabled;
  private UserRole role;
  private String description;
  private Boolean isBanned;
  private LocalDateTime bannedAt;
  private LocalDateTime lastSeenAt;

  @JsonProperty("isOnline")
  private Boolean isOnline;

  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;

}
