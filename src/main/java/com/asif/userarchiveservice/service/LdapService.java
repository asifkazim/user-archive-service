package com.asif.userarchiveservice.service;

public interface LdapService {

    public void archiveUsersByUserId(String uid);
    public void rollBackArchive(String uid);
    public boolean isArchived(String uid);
}
