package com.nhom8.nien_luan_nganh.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.nhom8.nien_luan_nganh.exception.AppException;
import com.nhom8.nien_luan_nganh.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class CloudinaryService {

    private final Cloudinary cloudinary;

    /**
     * Kiểm tra Cloudinary đã được cấu hình đầy đủ API Key và Secret chưa.
     */
    public boolean isConfigured() {
        return cloudinary.config != null
                && StringUtils.hasText(cloudinary.config.cloudName)
                && StringUtils.hasText(cloudinary.config.apiKey)
                && StringUtils.hasText(cloudinary.config.apiSecret);
    }

    /**
     * Tải ảnh đại diện (User Avatar / Room Avatar) lên Cloudinary:
     * - Lưu vào thư mục chat_app/avatars
     * - Giữ nguyên 100% vùng ảnh mà người dùng đã kéo/phóng to thu nhỏ ở Frontend (không dùng gravity: face)
     * - Tối ưu chất lượng và định dạng nén nhẹ (f_auto, q_auto)
     * - Trả về đường dẫn HTTPS bảo mật (secure_url)
     */
    public String uploadAvatar(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        try {
            String publicId = "chat_app/avatars/" + UUID.randomUUID();
            Map<?, ?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            // Dùng asset_folder để Cloudinary Dynamic Folders tự tạo thư mục trong Media Library
                            "asset_folder", "chat_app/avatars",
                            "overwrite", true,
                            "resource_type", "image",
                            // Không dùng crop: fill hoặc gravity: face để tránh đè lên góc zoom/kéo thủ công của người dùng trên modal
                            "transformation", new com.cloudinary.Transformation<>()
                                    .quality("auto").fetchFormat("auto")
                    )
            );

            String secureUrl = (String) uploadResult.get("secure_url");
            log.info("Upload avatar Cloudinary thành công: {}", secureUrl);
            return secureUrl;
        } catch (IOException e) {
            log.error("Lỗi khi upload avatar lên Cloudinary: {}", e.getMessage(), e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    /**
     * Tải hình ảnh trong tin nhắn lên Cloudinary:
     * - Lưu vào thư mục chat_app/messages/{roomId}
     */
    public String uploadMessageImage(MultipartFile file, UUID roomId, UUID messageId) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        try {
            String folder = "chat_app/messages/" + roomId;
            String publicId = folder + "/" + messageId + "_" + UUID.randomUUID();

            Map<?, ?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            "asset_folder", folder,
                            "resource_type", "image",
                            "transformation", new com.cloudinary.Transformation<>()
                                    .quality("auto").fetchFormat("auto")
                    )
            );

            String secureUrl = (String) uploadResult.get("secure_url");
            log.info("Upload ảnh tin nhắn Cloudinary thành công: {}", secureUrl);
            return secureUrl;
        } catch (IOException e) {
            log.error("Lỗi khi upload ảnh tin nhắn lên Cloudinary: {}", e.getMessage(), e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    /**
     * Tải ảnh nền chủ đề (theme) của phòng chat lên Cloudinary:
     * - Lưu vào thư mục chat_app/themes/{roomId}
     */
    public String uploadRoomThemeImage(MultipartFile file, UUID roomId) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        try {
            String folder = "chat_app/themes/" + roomId;
            String publicId = folder + "/" + UUID.randomUUID();

            Map<?, ?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            "asset_folder", folder,
                            "resource_type", "image",
                            "transformation", new com.cloudinary.Transformation<>()
                                    .quality("auto").fetchFormat("auto")
                    )
            );

            String secureUrl = (String) uploadResult.get("secure_url");
            log.info("Upload ảnh nền chủ đề Cloudinary thành công: {}", secureUrl);
            return secureUrl;
        } catch (IOException e) {
            log.error("Lỗi khi upload ảnh nền chủ đề lên Cloudinary: {}", e.getMessage(), e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    /**
     * Tải tệp đính kèm / video / tài liệu trong tin nhắn lên Cloudinary:
     * - Tự động nhận diện resource_type (video hoặc raw)
     * - Giữ nguyên tên gốc của file
     */
    public String uploadMessageFile(MultipartFile file, UUID roomId, UUID messageId) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.INVALID_INPUT);
        }

        try {
            String originalFilename = file.getOriginalFilename();
            String cleanName = (originalFilename != null && !originalFilename.isBlank())
                    ? StringUtils.cleanPath(originalFilename)
                    : "file_" + UUID.randomUUID();

            String folder = "chat_app/messages/" + roomId;
            // Đính kèm messageId và mã định danh ngẫu nhiên để tuyệt đối không bị trùng lặp tên tệp giữa các người dùng
            String randomHash = UUID.randomUUID().toString().substring(0, 8);
            String publicId = folder + "/" + messageId + "_" + randomHash + "_" + cleanName;

            // Sử dụng resource_type = "auto" để Cloudinary tự phân loại image, video hay raw (.pdf, .zip, .docx)
            Map<?, ?> uploadResult = cloudinary.uploader().upload(
                    file.getBytes(),
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            "asset_folder", folder,
                            "resource_type", "auto",
                            "overwrite", false
                    )
            );

            String secureUrl = (String) uploadResult.get("secure_url");
            log.info("Upload file tin nhắn Cloudinary thành công (resource_type={}): {}",
                    uploadResult.get("resource_type"), secureUrl);
            return secureUrl;
        } catch (IOException e) {
            log.error("Lỗi khi upload file tin nhắn lên Cloudinary: {}", e.getMessage(), e);
            throw new AppException(ErrorCode.UNCATEGORIZED_EXCEPTION);
        }
    }

    /**
     * Xóa tệp từ URL Cloudinary:
     * - Tự động tách resource_type (image, video, raw) và public_id từ URL
     * - Bọc trong try-catch không làm gián đoạn luồng chính nếu lỗi mạng
     */
    public void deleteByUrl(String url) {
        if (!StringUtils.hasText(url) || !url.contains("res.cloudinary.com")) {
            return;
        }

        try {
            ParsedCloudinaryUrl parsed = parseCloudinaryUrl(url);
            if (parsed != null && StringUtils.hasText(parsed.publicId)) {
                Map<?, ?> result = cloudinary.uploader().destroy(
                        parsed.publicId,
                        ObjectUtils.asMap("resource_type", parsed.resourceType)
                );

                String status = (String) result.get("result");
                log.info("Xóa file Cloudinary (publicId={}, resourceType={}): result={}",
                        parsed.publicId, parsed.resourceType, status);

                // Nếu báo "not found" và resource_type không phải "raw", thử lại với "raw" phòng trường hợp Cloudinary xếp vào raw
                if ("not found".equalsIgnoreCase(status) && !"raw".equals(parsed.resourceType)) {
                    Map<?, ?> retryResult = cloudinary.uploader().destroy(
                            parsed.publicId,
                            ObjectUtils.asMap("resource_type", "raw")
                    );
                    log.info("Thử lại xóa Cloudinary dạng raw (publicId={}): result={}",
                            parsed.publicId, retryResult.get("result"));
                }
            }
        } catch (Exception e) {
            log.warn("Không thể xóa file Cloudinary từ url [{}]: {}", url, e.getMessage());
        }
    }

    /**
     * Phân tích cấu trúc URL Cloudinary để lấy resource_type và public_id chính xác.
     * Cấu trúc URL mẫu:
     * https://res.cloudinary.com/<cloud_name>/<resource_type>/upload/v<version>/<public_id>.<ext>
     */
    private record ParsedCloudinaryUrl(String resourceType, String publicId) {}

    private ParsedCloudinaryUrl parseCloudinaryUrl(String url) {
        int uploadIdx = url.indexOf("/upload/");
        if (uploadIdx == -1) {
            return null;
        }

        // 1. Trích xuất resource_type (nằm ngay trước /upload/)
        String prefix = url.substring(0, uploadIdx);
        String resourceType = prefix.substring(prefix.lastIndexOf('/') + 1);
        if (!List.of("image", "video", "raw").contains(resourceType)) {
            resourceType = "image";
        }

        // 2. Trích xuất phần sau /upload/
        String remainder = url.substring(uploadIdx + "/upload/".length());

        // Bỏ qua version (v1234567890/) nếu có
        Matcher vMatcher = Pattern.compile("(?:^|/)(v\\d+)/").matcher(remainder);
        String pathAfterVersion;
        if (vMatcher.find()) {
            pathAfterVersion = remainder.substring(vMatcher.end());
        } else {
            pathAfterVersion = remainder;
        }

        // Decode URL nếu tên file có dấu hoặc khoảng trắng
        try {
            pathAfterVersion = URLDecoder.decode(pathAfterVersion, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}

        // 3. Xử lý đuôi mở rộng:
        // - Với raw: Cloudinary giữ cả đuôi file trong public_id
        // - Với image / video: Cloudinary bỏ đuôi file khỏi public_id
        String publicId = pathAfterVersion;
        if (!"raw".equals(resourceType)) {
            int dotIdx = publicId.lastIndexOf('.');
            if (dotIdx != -1) {
                publicId = publicId.substring(0, dotIdx);
            }
        }

        return new ParsedCloudinaryUrl(resourceType, publicId);
    }
}
