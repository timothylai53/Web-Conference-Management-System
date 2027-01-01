package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.repository.RegistrationRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.ReviewerRepository;
import com.webcrafters.confease_backend.security.TokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Login tokens and the repositories Ownership needs, for controller tests that don't care about ownership. */
abstract class ApiTestSupport {

    static final long ADMIN_USER = 1L;
    static final long CHAIR_USER = 5L;
    static final long AUTHOR_USER = 8L;

    @Autowired
    MockMvc mvc;
    @Autowired
    TokenService tokens;

    @MockitoBean
    RegistrationRepository registrationRepository;
    @MockitoBean
    ReviewerRepository reviewerRepository;
    @MockitoBean
    ReviewAssignmentRepository reviewAssignmentRepository;

    String admin() {
        return "Bearer " + tokens.issue(ADMIN_USER, "Admin");
    }

    String chair() {
        return "Bearer " + tokens.issue(CHAIR_USER, "Chair");
    }

    String author() {
        return "Bearer " + tokens.issue(AUTHOR_USER, "Author");
    }
}
