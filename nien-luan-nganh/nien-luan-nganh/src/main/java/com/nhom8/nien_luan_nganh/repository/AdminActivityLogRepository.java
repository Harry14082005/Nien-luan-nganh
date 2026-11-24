package com.nhom8.nien_luan_nganh.repository;

import com.nhom8.nien_luan_nganh.entity.AdminActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AdminActivityLogRepository extends JpaRepository<AdminActivityLog, UUID> {
    List<AdminActivityLog> findAllByOrderByCreatedAtDesc();
    List<AdminActivityLog> findByAdminNameOrderByCreatedAtDesc(String adminName);
}
