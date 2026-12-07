package com.nhom8.nien_luan_nganh.repository;

import com.nhom8.nien_luan_nganh.entity.AiUserQuota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiUserQuotaRepository extends JpaRepository<AiUserQuota, UUID> {
}

