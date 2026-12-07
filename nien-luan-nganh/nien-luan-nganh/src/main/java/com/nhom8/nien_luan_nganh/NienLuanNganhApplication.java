package com.nhom8.nien_luan_nganh;

import com.nhom8.nien_luan_nganh.config.FileStorageConfig;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling // Kích hoạt chạy tác vụ ngầm định kỳ (cho ReminderScheduler quét lịch hẹn hết
					// hạn)
public class NienLuanNganhApplication {

	public static void main(String[] args) {
		SpringApplication.run(NienLuanNganhApplication.class, args);
	}

	/**
	 * Đảm bảo cột rooms.theme được nâng cấp sang kiểu TEXT (vì Hibernate ddl-auto=update
	 * không tự động ALTER thu hẹp/mở rộng cột VARCHAR(50) đã tồn tại).
	 */
	@Bean
	public ApplicationRunner ensureRoomThemeColumnIsText(JdbcTemplate jdbcTemplate) {
		return args -> {
			try {
				jdbcTemplate.execute("ALTER TABLE rooms MODIFY COLUMN theme TEXT");
			} catch (Exception ignored) {
				// Bỏ qua nếu bảng chưa tồn tại hoặc đã là TEXT
			}
			try {
				jdbcTemplate.execute("ALTER TABLE rooms MODIFY COLUMN room_type VARCHAR(20) NOT NULL");
			} catch (Exception ignored) {
				// Bỏ qua nếu bảng chưa tồn tại hoặc đã là VARCHAR
			}
		};
	}

}
