package com.asif.userarchiveservice.repository;


import com.asif.userarchiveservice.dto.ArchiveDbResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Repository
public class ArchiveRepository {

    private final JdbcTemplate profileAdminJdbc;
    private final JdbcTemplate masterGroupJdbc;

    public ArchiveRepository(@Qualifier("profileAdminJdbc") JdbcTemplate profileAdminJdbc,
                             @Qualifier("masterGroupJdbc") JdbcTemplate masterGroupJdbc) {
        this.profileAdminJdbc = profileAdminJdbc;
        this.masterGroupJdbc = masterGroupJdbc;
    }

    public ArchiveDbResponse archiveInProfileAdminDb(List<String> userIds, Long sequenceNumber, String auditUserId) {
        log.info("Archiving {} users in Profile Admin DB with sequence number: {}, auditUserId: {}",
                userIds.size(), sequenceNumber, auditUserId);

        try {
            // Stage user IDs first
            stageUsersIdsInProfileAdmin(userIds, sequenceNumber);
            log.debug("Successfully staged {} user IDs in Profile Admin staging table", userIds.size());

            final int[] out = new int[1];
            var nonExistUsers = new ArrayList<String>();
            var alreadyArchivedUsers = new ArrayList<String>();
            var archivedUsers = new ArrayList<String>();

            profileAdminJdbc.execute((Connection conn) -> {
                        log.debug("Executing stored procedure: user_archive_pkg.archive_and_delete_users");

                        try (CallableStatement cs = conn.prepareCall("{call user_archive_pkg.archive_and_delete_users(?,?,?,?,?,?)}")) {
                            cs.setLong(1, sequenceNumber);
                            cs.setString(2, auditUserId);
                            cs.registerOutParameter(3, Types.REF_CURSOR);
                            cs.registerOutParameter(4, Types.REF_CURSOR);
                            cs.registerOutParameter(5, Types.REF_CURSOR);
                            cs.registerOutParameter(6, Types.INTEGER);

                            cs.execute();

                            out[0] = cs.getInt(6);
                            log.debug("Stored procedure returned status: {}", out[0]);

                            // Process non-existent users
                            try (ResultSet rs1 = (ResultSet) cs.getObject(3)) {
                                while (rs1 != null && rs1.next()) {
                                    nonExistUsers.add(rs1.getString(1));
                                }
                            }

                            // Process already archived users
                            try (ResultSet rs2 = (ResultSet) cs.getObject(4)) {
                                while (rs2 != null && rs2.next()) {
                                    alreadyArchivedUsers.add(rs2.getString(1));
                                }
                            }

                            // Process successfully archived users
                            try (ResultSet rs3 = (ResultSet) cs.getObject(5)) {
                                while (rs3 != null && rs3.next()) {
                                    archivedUsers.add(rs3.getString(1));
                                }
                            }
                        } catch (SQLException e) {
                            log.error("SQL error executing archive stored for sequence {} : {}",
                                    sequenceNumber, e.getMessage());
                            throw e;
                        }
                        return null;
                    }
            );

            return ArchiveDbResponse.builder()
                    .nonExistUsers(nonExistUsers)
                    .alreadyArchivedUsers(alreadyArchivedUsers)
                    .successfullyArchivedUsers(archivedUsers)
                    .status(out[0])
                    .build();

        } catch (DataAccessException e) {
            log.error("Database access error during Profile Admin archival for sequence {}: {}",
                    sequenceNumber, e.getMessage(), e);
            // Let DataAccessException propagate - will be handled as 502 Bad Gateway
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error during Profile Admin archival for sequence {}: {}",
                    sequenceNumber, e.getMessage(), e);
            // Let unexpected errors propagate - will be handled as 500 Internal Server Error
            throw new RuntimeException("Unexpected error during Profile Admin archival", e);
        }
    }

    public void archiveInMasterGroupDb(List<String> userIds, Long sequenceNumber) {
        log.info("Archiving {} users in Master Group DB with sequence number: {}", userIds.size(), sequenceNumber);

        try {
            // Stage user IDs first
            stageUsersIdsMasterGroup(userIds, sequenceNumber);
            log.debug("Successfully staged {} user IDs in Master Group staging table", userIds.size());

            // Delete users from Master Group
            int deletedCount = masterGroupJdbc.update("""
                    DELETE FROM DB2.USER t 
                    WHERE EXISTS (
                        SELECT 1 FROM DB2.stg_archive_user_ids s 
                        WHERE s.sequence_number = ? AND s.USER_ID = t.USER_ID
                    )
                    """, sequenceNumber);

            log.info("Deleted {} users from Master Group DB", deletedCount);

            if (deletedCount != userIds.size()) {
                log.warn("Expected to delete {} users but deleted {}. Some users may not exist in Master Group.",
                        userIds.size(), deletedCount);
            }

        } catch (DataAccessException e) {
            log.error("Database access error during Master Group archival for sequence {}: {}",
                    sequenceNumber, e.getMessage(), e);
            // Let DataAccessException propagate - will be handled as 502 Bad Gateway
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error during Master Group archival for sequence {}: {}",
                    sequenceNumber, e.getMessage(), e);
            // Let unexpected errors propagate - will be handled as 500 Internal Server Error
            throw new RuntimeException("Unexpected error during Master Group archival", e);
        }
    }

    public List<String> findPresentUsersInMasterGroup(List<String> usersIds) {
        if (usersIds == null || usersIds.isEmpty()) {
            log.debug("No user IDs provided to check in Master Group");
            return List.of();
        }

        log.debug("Checking {} users for presence in Master Group", usersIds.size());

        try {
            String qMarks = String.join(",", Collections.nCopies(usersIds.size(), "?"));
            String sql = "SELECT t.USER_ID FROM DB2.USER t WHERE t.USER_ID IN (" + qMarks + ")";

            List<String> presentUsers = masterGroupJdbc.query(sql, usersIds.toArray(), (rs, i) -> rs.getString(1));

            if (!presentUsers.isEmpty()) {
                log.info("Found {} users still present in Master Group: {}", presentUsers.size(), presentUsers);
            } else {
                log.debug("No users from the provided list found in Master Group");
            }

            return presentUsers;

        } catch (DataAccessException e) {
            log.error("Database access error while finding present users in Master Group: {}", e.getMessage(), e);
            // Let DataAccessException propagate - will be handled as 502 Bad Gateway
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error while finding present users in Master Group: {}", e.getMessage(), e);
            // Let unexpected errors propagate - will be handled as 500 Internal Server Error
            throw new RuntimeException("Unexpected error while finding present users in Master Group", e);
        }
    }

    private void stageUsersIdsMasterGroup(List<String> userIds, Long sequenceNumber) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        log.debug("Staging {} user IDs in Master Group staging table with sequence: {}", userIds.size(), sequenceNumber);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        masterGroupJdbc.batchUpdate(
                "INSERT INTO DB2.stg_archive_user_ids (SEQUENCE_NUMBER, USER_ID, CREATED_DATE) VALUES (?,?,?)",
                userIds, 1000,
                (ps, id) -> {
                    ps.setLong(1, sequenceNumber);
                    ps.setString(2, id);
                    ps.setTimestamp(3, now);
                });

        log.debug("Successfully staged {} user IDs in Master Group (batch size: 1000)", userIds.size());
    }

    private void stageUsersIdsInProfileAdmin(List<String> userIds, Long sequenceNumber) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        log.debug("Staging {} user IDs in Profile Admin staging table with sequence: {}", userIds.size(), sequenceNumber);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        profileAdminJdbc.batchUpdate(
                "INSERT INTO stg_archive_user_ids (SEQUENCE_NUMBER, USER_ID, CREATED_DATE) VALUES (?,?,?)",
                userIds, 1000,
                (ps, id) -> {
                    ps.setLong(1, sequenceNumber);
                    ps.setString(2, id);
                    ps.setTimestamp(3, now);
                });
        log.debug("Successfully staged {} user IDs in Profile Admin (batch size: 1000)", userIds.size());
    }
}
