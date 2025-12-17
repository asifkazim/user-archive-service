package com.asif.userarchiveservice.controller;


import com.asif.userarchiveservice.auth.AccessTokenValidator;
import com.asif.userarchiveservice.dto.ArchiveRequest;
import com.asif.userarchiveservice.dto.ArchiveResponse;
import com.asif.userarchiveservice.service.ArchiveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.asif.userarchiveservice.util.Constants.Headers.ACCESS_TOKEN;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Slf4j
public class ArchiveController {

    private final ArchiveService archiveService;
    private final AccessTokenValidator accessTokenValidator;

    @PostMapping("/archive")
    public ResponseEntity<ArchiveResponse> archive(@RequestHeader(value = ACCESS_TOKEN) final String accessToken,
                                                   @RequestBody ArchiveRequest archiveRequest) {

        accessTokenValidator.validateApigeeToken(accessToken);

        var result = archiveService.archive(archiveRequest);
        return ResponseEntity.ok(result);
    }
}
