package com.paycore.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checks that the API behaves as a stateless service without Spring Security's browser login features.
 */
@WebMvcTest(controllers = SecurityConfigTest.OpenController.class)
@Import({SecurityConfig.class, ClockConfiguration.class, SecurityConfigTest.OpenController.class})
class SecurityConfigTest {

    private final MockMvc mockMvc;

    @Autowired
    SecurityConfigTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void postSucceedsWithoutLoginOrCsrfToken() throws Exception {
        mockMvc.perform(post("/test/open"))
                .andExpect(status().isOk());
    }

    @Test
    void requestCreatesNoSession() throws Exception {
        // When
        MvcResult result = mockMvc.perform(post("/test/open")).andReturn();

        // Then
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void loginAndLogoutPagesDoNotExist() throws Exception {
        for (String browserPage : new String[] {"/login", "/logout"}) {
            mockMvc.perform(get(browserPage))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(GlobalExceptionHandler.ROUTE_NOT_FOUND));
        }
    }

    /**
     * Gives the tests a route to call before any real endpoint exists.
     */
    @RestController
    static class OpenController {

        @PostMapping("/test/open")
        void acceptRequest() {
        }
    }
}
