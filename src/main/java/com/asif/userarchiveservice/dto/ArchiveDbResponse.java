package com.asif.userarchiveservice.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Builder
@Getter
public class ArchiveDbResponse {

    private List<String> nonExistUsers;
    private List<String> alreadyArchivedUsers;
    private List<String> successfullyArchivedUsers;
    private int status;
}
