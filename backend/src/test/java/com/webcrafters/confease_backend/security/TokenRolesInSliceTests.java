package com.webcrafters.confease_backend.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import java.util.Optional;

/**
 * The controller slice tests (@WebMvcTest) mock their repositories, so there are no role rows to
 * read: there the token's role stands. Registered for the slices only, in
 * META-INF/spring/...AutoConfigureWebMvc.imports. The real lookup is tested in AuthControllerTest
 * and ConfEaseBackendApplicationTests.
 */
@AutoConfiguration
public class TokenRolesInSliceTests {

    @Bean
    @ConditionalOnMissingBean(CurrentRoles.class)
    CurrentRoles tokenRoles() {
        return Optional::of;
    }
}
