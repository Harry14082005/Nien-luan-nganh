package com.nhom8.nien_luan_nganh.repository;

import com.nhom8.nien_luan_nganh.entity.Room;
import com.nhom8.nien_luan_nganh.enums.RoomMemberStatus;
import com.nhom8.nien_luan_nganh.enums.RoomType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RoomRepository extends JpaRepository<Room, UUID> {

        // Tranh tao trung phong 1:1
        @Query("SELECT r FROM Room r JOIN r.roomMembers rm1 JOIN r.roomMembers rm2 "
                        + "WHERE r.roomType = :roomType "
                        + "AND rm1.user.userId = :userId1 AND rm2.user.userId = :userId2")
        Optional<Room> findDirectRoom(@Param("userId1") UUID userId1,
                        @Param("userId2") UUID userId2,
                        @Param("roomType") RoomType roomType);

        @Query("SELECT r FROM Room r "
                        + "JOIN r.roomMembers rm "
                        + "WHERE r.roomType = :roomType "
                        + "AND rm.user.userId = :userId")
        Optional<Room> findSelfRoom(@Param("userId") UUID userId, @Param("roomType") RoomType roomType);

        Optional<Room> findByInviteCode(String inviteCode);

        @Query(value = "SELECT DISTINCT r FROM Room r JOIN r.roomMembers rm WHERE rm.roomMemberId.userId = :userId AND rm.status = :status", countQuery = "SELECT COUNT(DISTINCT r) FROM Room r JOIN r.roomMembers rm WHERE rm.roomMemberId.userId = :userId AND rm.status = :status")
        Page<Room> findDistinctByRoomMembers_User_UserIdAndStatus(
                        @Param("userId") UUID userId,
                        @Param("status") RoomMemberStatus status,
                        Pageable pageable);

        @Query(value = "SELECT DISTINCT r FROM Room r JOIN r.roomMembers rm WHERE rm.roomMemberId.userId = :userId AND r.roomType = :roomType AND rm.status = :status", countQuery = "SELECT COUNT(DISTINCT r) FROM Room r JOIN r.roomMembers rm WHERE rm.roomMemberId.userId = :userId AND r.roomType = :roomType AND rm.status = :status")
        Page<Room> findDistinctByRoomMembers_User_UserIdAndRoomTypeAndStatus(
                        @Param("userId") UUID userId,
                        @Param("roomType") RoomType roomType,
                        @Param("status") RoomMemberStatus status,
                        Pageable pageable);

}
