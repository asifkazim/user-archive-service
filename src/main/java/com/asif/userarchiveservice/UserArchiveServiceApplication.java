package com.asif.userarchiveservice;

import com.asif.userarchiveservice.config.LdapProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(LdapProperties.class)
public class UserArchiveServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserArchiveServiceApplication.class, args);
    }

}
