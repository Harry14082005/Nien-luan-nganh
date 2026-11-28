package com.nhom8.nien_luan_nganh.config;

import com.nhom8.nien_luan_nganh.entity.User;
import com.nhom8.nien_luan_nganh.enums.UserRole;
import com.nhom8.nien_luan_nganh.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class AdminInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        // Kiểm tra xem đã có Super Admin nào trong hệ thống chưa
        boolean hasSuperAdmin = userRepository.findByRole(UserRole.SUPER_ADMIN).stream().findAny().isPresent();

        if (!hasSuperAdmin) {
            String defaultEmail = "super_admin@feam.vn";

            // Nếu email này đã tồn tại thì bỏ qua hoặc nâng cấp role
            if (userRepository.existsByEmail(defaultEmail)) {
                User existing = userRepository.findByEmail(defaultEmail).get();
                existing.setRole(UserRole.SUPER_ADMIN);
                userRepository.save(existing);
                log.info(">> Đã nâng cấp tài khoản {} thành SUPER_ADMIN mặc định.", defaultEmail);
            } else {
                User superAdmin = User.builder()
                        .username("Super Admin")
                        .email(defaultEmail)
                        .password(passwordEncoder.encode("SpAdmin@1234")) // Mật khẩu khởi tạo
                        .role(UserRole.SUPER_ADMIN)
                        .isBanned(false)
                        .description("System Architect & Super Administrator")
                        .createdAt(LocalDateTime.now())
                        .build();

                userRepository.save(superAdmin);
                log.info("==================================================================");
                log.info(">> KHỞI TẠO TÀI KHOẢN SUPER ADMIN BAN ĐẦU THÀNH CÔNG:");
                log.info(">> Email   : {}", defaultEmail);
                log.info(">>SpAdmin@1234");
                log.info("==================================================================");
            }
        }
    }
}