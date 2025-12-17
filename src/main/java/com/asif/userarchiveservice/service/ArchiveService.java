package com.asif.userarchiveservice.service;

import com.asif.userarchiveservice.dto.ArchiveRequest;
import com.asif.userarchiveservice.dto.ArchiveResponse;

public interface ArchiveService {

    public ArchiveResponse archive(ArchiveRequest archiveRequest);
}
