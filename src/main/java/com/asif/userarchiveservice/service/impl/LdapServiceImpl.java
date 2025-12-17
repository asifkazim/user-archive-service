package com.asif.userarchiveservice.service.impl;


import com.asif.userarchiveservice.config.LdapProperties;
import com.asif.userarchiveservice.exception.ConflictException;
import com.asif.userarchiveservice.exception.LdapException;
import com.asif.userarchiveservice.exception.UserNotFoundException;
import com.asif.userarchiveservice.service.LdapService;
import com.asif.userarchiveservice.util.ArchiveUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ldap.NameNotFoundException;
import org.springframework.ldap.UncategorizedLdapException;
import org.springframework.ldap.core.ContextMapper;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.query.LdapQuery;
import org.springframework.ldap.query.LdapQueryBuilder;
import org.springframework.ldap.query.SearchScope;
import org.springframework.stereotype.Service;

import javax.naming.Name;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class LdapServiceImpl implements LdapService {

    private final LdapTemplate ldapTemplate;
    private final LdapProperties properties; // simple @ConfigurationProperties

    @Override
    public boolean isArchived(String userId) {
        log.debug("Searching LDAP DN for already archived in DB userId: '{}'", userId);
        Name sourceDn = findUserDn(userId)
                .orElseThrow(() -> new UserNotFoundException("User could not be found"));

        log.debug("Found LDAP entry userId='{}', DN='{}'", userId, sourceDn);

        if (ArchiveUtils.containsOu(sourceDn, properties.getArchivedOu())) {
            log.info("User already archived in LDAP userId={}", userId);
            return true;
        }
        return false;

    }

    @Override
    public void archiveUsersByUserId(String userId) {
        try {
            log.debug("Searching LDAP DN for userId: '{}'", userId);
            Name sourceDn = findUserDn(userId)
                    .orElseThrow(() -> new UserNotFoundException("User could not be found"));

            log.debug("Found LDAP entry userId='{}', DN='{}'", userId, sourceDn);

            if (ArchiveUtils.containsOu(sourceDn, properties.getArchivedOu())) {
                log.info("User already archived in LDAP userId={}", userId);
                return;
            }

            Name targetDn = ArchiveUtils.swapOu(sourceDn, properties.getUsersOu(), properties.getArchivedOu());

            if (targetDn == null) {
                log.error("LDAP DN lacks required OU segment. userId={}, expectedOU={}, sourceDN={}", 
                        userId, properties.getUsersOu(), sourceDn);
                throw new ConflictException("LDAP DN lacks required OU segment: " + properties.getUsersOu() + 
                        " for userId: " + userId);
            }

            Name parent = targetDn.getPrefix(targetDn.size() - 2);
            try {
                ldapTemplate.lookup(parent);
            } catch (NameNotFoundException e) {
                log.error("LDAP target parent not found. userId={}, parentDn={}", userId, parent);
                throw new ConflictException("LDAP target parent missing: " + parent + " for userId: " + userId);
            }

            ldapTemplate.rename(sourceDn, targetDn);
            log.info("LDAP User OU renamed userId={} from={} to={}",
                    userId, properties.getUsersOu(), properties.getArchivedOu());

        } catch (UncategorizedLdapException ldapException) {
            log.error("UncategorizedLdapException LDAP exception userId = {}: {}", userId, ldapException.getMessage(), ldapException);
            throw new LdapException("Uncategorized LDAP error" + ldapException.getMessage(), ldapException);
        } catch (RuntimeException runtimeException) {
            log.error("Unexpected LDAP runtime error userId = {}: {}", userId, runtimeException.getMessage(), runtimeException);
            throw new LdapException("Unexpected LDAP runtime error" + runtimeException.getMessage(), runtimeException);
        }
    }

    @Override
    public void rollBackArchive(String userId) {
        try {
            log.debug("Searching LDAP DN for userId: '{}'", userId);
            Name sourceDn = findUserDn(userId)
                    .orElseThrow(() -> new UserNotFoundException("User could not be found"));

            log.debug("Found LDAP entry userId='{}', DN='{}'", userId, sourceDn);

            if (ArchiveUtils.containsOu(sourceDn, properties.getUsersOu())) {
                log.info("User already archived in LDAP userId={}", userId);
                return;
            }

            Name targetDn = ArchiveUtils.swapOu(sourceDn, properties.getArchivedOu(), properties.getUsersOu());

            if (targetDn == null) {
                log.error("LDAP DN lacks required OU segment for rollback. userId={}, expectedOU={}, sourceDN={}", 
                        userId, properties.getArchivedOu(), sourceDn);
                throw new ConflictException("LDAP DN lacks required OU segment: " + properties.getArchivedOu() + 
                        " for rollback, userId: " + userId);
            }

            Name parent = targetDn.getPrefix(targetDn.size() - 2);
            try {
                ldapTemplate.lookup(parent);
            } catch (NameNotFoundException e) {
                log.error("LDAP target parent not found during rollback. userId={}, parentDn={}", userId, parent);
                throw new ConflictException("LDAP target parent missing: " + parent + " for rollback, userId: " + userId);
            }

            ldapTemplate.rename(sourceDn, targetDn);
            log.info("LDAP User OU renamed userId={} from={} to={}",
                    userId, properties.getArchivedOu(), properties.getUsersOu());

        } catch (UncategorizedLdapException ldapException) {
            log.error("UncategorizedLdapException LDAP exception userId = {}: {}", userId, ldapException.getMessage(), ldapException);
            throw new LdapException("Uncategorized LDAP error" + ldapException.getMessage(), ldapException);
        } catch (RuntimeException runtimeException) {
            log.error("Unexpected LDAP runtime error userId = {}: {}", userId, runtimeException.getMessage(), runtimeException);
            throw new LdapException("Unexpected LDAP runtime error" + runtimeException.getMessage(), runtimeException);
        }
    }

    private Optional<Name> findUserDn(String userId) {
        LdapQuery query = LdapQueryBuilder.query().searchScope(SearchScope.SUBTREE)
                .timeLimit(properties.getTimeLimit())
                .attributes(properties.getUidAttr())
                .where(properties.getBbhLanId()).is(userId);

        return ldapTemplate.search(query, (ContextMapper<Name>) ctx -> ((DirContextAdapter) ctx).getDn())
                .stream().findFirst();
    }
}
