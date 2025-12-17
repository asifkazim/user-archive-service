package com.asif.userarchiveservice.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;


@Slf4j
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.ldap")
public class LdapProperties {
    @NotBlank
    private String bbhLanId;
    @NotBlank
    private String usersOu;
    @NotBlank
    private String archivedOu;
    @NotBlank
    private String base;
    @NotBlank
    private String uidAttr;
    @NotNull
    private Integer timeLimit;
}
