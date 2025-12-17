package com.asif.userarchiveservice.service.impl;


import com.asif.userarchiveservice.dto.ArchiveDbResponse;
import com.asif.userarchiveservice.dto.ArchiveRequest;
import com.asif.userarchiveservice.dto.ArchiveResponse;
import com.asif.userarchiveservice.exception.ArchiveRejectedException;
import com.asif.userarchiveservice.exception.LdapException;
import com.asif.userarchiveservice.exception.UserNotFoundException;
import com.asif.userarchiveservice.repository.ArchiveRepository;
import com.asif.userarchiveservice.service.ArchiveService;
import com.asif.userarchiveservice.service.LdapService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArchiveServiceImpl implements ArchiveService {

    private final ArchiveRepository archiveRepository;
    private final LdapService ldapService;
    private final AtomicLong sequenceGenerator = new AtomicLong(System.currentTimeMillis());

    @Override
    @Transactional
    public ArchiveResponse archive(ArchiveRequest archiveRequest) {
        log.info("Starting archive process for {} users, auditUserId: {}",
                archiveRequest.userIds().size(), archiveRequest.auditUserId());

        Long sequenceNumber = generateUniqueSequenceNumber();
        log.debug("Generated sequence number: {} for archive operation", sequenceNumber);

        try {
            // Archive in Profile Admin DB
            ArchiveDbResponse archiveDbResponse = archiveRepository
                    .archiveInProfileAdminDb(archiveRequest.userIds(), sequenceNumber, archiveRequest.auditUserId());

            checkStatusFromProfileAdmin(archiveDbResponse.getStatus());

            var successfullyArchivedUsers = archiveDbResponse.getSuccessfullyArchivedUsers();
            var alreadyArchivedUsers = archiveDbResponse.getAlreadyArchivedUsers();
            var nonExistUsers = archiveDbResponse.getNonExistUsers();

            log.info("Profile Admin DB results - Successfully archived: {}, Already archived: {}, Non-existent: {}",
                    successfullyArchivedUsers.size(), alreadyArchivedUsers.size(),
                    nonExistUsers);

            if (!nonExistUsers.isEmpty()) {
                log.warn("Non-existent users found: {}", nonExistUsers);
            }


            // Check Master Group for already archived users
            var stillPresentUsersInMasterGroup = archiveRepository
                    .findPresentUsersInMasterGroup(alreadyArchivedUsers);

            if (!stillPresentUsersInMasterGroup.isEmpty()) {
                log.info("Found {} users marked as archived but still present in Master Group: {}",
                        stillPresentUsersInMasterGroup.size(), stillPresentUsersInMasterGroup);
                successfullyArchivedUsers.addAll(stillPresentUsersInMasterGroup);
                alreadyArchivedUsers.removeAll(stillPresentUsersInMasterGroup);
            }

            // Archive in Master Group DB
            if (!successfullyArchivedUsers.isEmpty()) {
                log.debug("Archiving {} users in Master Group DB", successfullyArchivedUsers.size());
                archiveRepository.archiveInMasterGroupDb(successfullyArchivedUsers, sequenceNumber);
                log.info("Successfully archived {} users in Master Group DB", successfullyArchivedUsers.size());
            }

            // Verify LDAP status for already archived users
            if (!alreadyArchivedUsers.isEmpty()) {
                for (String user : List.copyOf(alreadyArchivedUsers)) {
                    try {
                        boolean isLdapArchived = ldapService.isArchived(user);
                        if (!isLdapArchived) {
                            log.info("User {} was marked as archived but not found in LDAP archive, will archive", user);
                            successfullyArchivedUsers.add(user);
                            alreadyArchivedUsers.remove(user);
                        }
                    } catch (UserNotFoundException e) {
                        log.warn("User not found in LDAP during verification: {}", user);
                        // User not found means not archived, so we'll archive it
                        successfullyArchivedUsers.add(user);
                        alreadyArchivedUsers.remove(user);
                    } catch (LdapException e) {
                        log.error("LDAP error checking archive status for user {}: {}", user, e.getMessage(), e);
                        throw e;
                    } catch (RuntimeException e) {
                        log.error("Unexpected error checking LDAP archive status for user {}: {}", user, e.getMessage(), e);
                        throw new RuntimeException("Failed to verify LDAP status for user: " + user, e);
                    }
                }
            }

            // Archive in LDAP
            if (!successfullyArchivedUsers.isEmpty()) {
                log.debug("Preparing to archive {} users in LDAP", successfullyArchivedUsers.size());
                archiveInLdap(successfullyArchivedUsers);
            }

            log.info("Archive process completed successfully. Final counts - Archived: {}, Already archived: {}, Non-existent: {}",
                    successfullyArchivedUsers.size(), alreadyArchivedUsers.size(),
                    archiveDbResponse.getNonExistUsers().size());

            return ArchiveResponse.builder()
                    .archivedUsers(successfullyArchivedUsers)
                    .alreadyArchivedUsers(alreadyArchivedUsers)
                    .nonExistUsers(archiveDbResponse.getNonExistUsers())
                    .build();

        } catch (ArchiveRejectedException e) {
            log.error("Archive rejected for sequence {}: {}", sequenceNumber, e.getMessage());
            throw e;
        } catch (LdapException | DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("Unexpected runtime error during archive process for sequence {}: {}",
                    sequenceNumber, e.getMessage(), e);
            throw new RuntimeException("Archive process failed unexpectedly", e);
        }
    }

    /**
     * Generates a unique sequence number using timestamp and atomic counter
     * Format: timestamp (milliseconds) + incremental counter
     */
    private Long generateUniqueSequenceNumber() {
        long timestamp = System.currentTimeMillis();
        long sequence = sequenceGenerator.incrementAndGet();

        // Combine timestamp with sequence to ensure uniqueness
        // This allows up to 1000 operations per millisecond
        long uniqueNumber = (timestamp * 1000) + (sequence % 1000);

        return uniqueNumber;
    }

    private void archiveInLdap(List<String> userIds) {
        log.debug("Registering LDAP archive synchronization for {} users", userIds.size());

        List<String> ldapApplied = new ArrayList<>(userIds.size());

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {


            @Override
            public void beforeCommit(boolean readOnly) {
                log.info("Transaction beforeCommit: Archiving {} users in LDAP", userIds.size());

                for (String userId : userIds) {
                    try {
                        log.debug("Archiving user in LDAP: {}", userId);
                        ldapService.archiveUsersByUserId(userId);
                        ldapApplied.add(userId);
                    } catch (LdapException e) {
                        log.error("LDAP error during archive operation for user {}: {}", userId, e.getMessage(), e);
                        throw e;
                    } catch (RuntimeException e) {
                        log.error("Unexpected runtime error during LDAP archive for user {}: {}", userId, e.getMessage(), e);
                        throw new RuntimeException("LDAP archival failed for user: " + userId, e);
                    }
                }
                log.info("Successfully archived all {} users in LDAP", userIds.size());

            }

            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    if (ldapApplied.isEmpty()) {
                        log.warn("Transaction rolled back. No ldap changes to revert");
                        return;
                    }

                    log.warn("Transaction roled back. reverting {} LDAP changes", ldapApplied.size());
                    ListIterator<String> it = ldapApplied.listIterator(ldapApplied.size());
                    while (it.hasPrevious()) {
                        String userId = it.previous();
                        try {
                            log.debug("Rolling back Ldap archive for user: {}", userId);
                            ldapService.rollBackArchive(userId);
                        } catch (Exception exception) {
                            log.error("CRITICAL: Failed to rollback LDAP changes for user. Manual intervention may be required. " +
                                    "userId={}, error={}", userId, exception.getMessage(), exception);
                        }
                    }
                    log.info("LDAP rollback attempt completed for {} users", ldapApplied.size());
                } else if (status == STATUS_COMMITTED) {
                    log.debug("Transaction committed successfully");
                } else {
                    log.warn("Transaction completed with unknown status: {}", status);
                }
            }
        });
    }

    private void checkStatusFromProfileAdmin(int status) {
        if (status == 0) {
            log.info("Users successfully archived in Profile Admin DB: status={}", status);
        } else {
            log.error("Users could not be archived in Profile Admin DB: status={}", status);
            throw new ArchiveRejectedException("User could not be archived in DB. Status: " + status);
        }
    }

}

