package com.asif.userarchiveservice.dto;

import java.util.List;

public record ArchiveRequest(List<String> userIds, String auditUserId) {
}
