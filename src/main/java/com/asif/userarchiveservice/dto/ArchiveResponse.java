package com.asif.userarchiveservice.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record ArchiveResponse(List<String> archivedUsers,
                              List<String> alreadyArchivedUsers,
                              List<String> nonExistUsers) {
}
