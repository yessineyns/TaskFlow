package com.taskflow.project;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskflow.common.config.ClockConfig;
import com.taskflow.common.config.PropertiesConfig;
import com.taskflow.common.security.Actor;
import com.taskflow.common.security.JwtConfig;
import com.taskflow.common.security.SecurityConfig;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.user.Role;
import com.taskflow.user.dto.UserSummary;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectController.class)
@Import({SecurityConfig.class, JwtConfig.class, PropertiesConfig.class, ClockConfig.class})
@ActiveProfiles("test")
class ProjectControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectService projectService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void employeeCannotCreateProjects() throws Exception {
        mockMvc.perform(post("/api/v1/projects").with(as(5L, "EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Apollo\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(projectService);
    }

    @Test
    void managerCreatesProjectAndGetsLocationHeader() throws Exception {
        when(projectService.create(any(), any())).thenReturn(response());

        mockMvc.perform(post("/api/v1/projects").with(as(1L, "MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Apollo\", \"description\": \"Moon\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/projects/10"))
                .andExpect(jsonPath("$.owner.email").value("owner@example.com"));

        verify(projectService).create(any(), org.mockito.ArgumentMatchers.eq(new Actor(1L, Role.MANAGER)));
    }

    @Test
    void blankNameIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/projects").with(as(1L, "MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void invalidMemberEmailIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/projects/10/members").with(as(1L, "MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("email"));
    }

    @Test
    void employeeCanListTheirProjects() throws Exception {
        when(projectService.search(any(), any(), any()))
                .thenReturn(new com.taskflow.common.web.PageResponse<>(java.util.List.of(response()), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/projects").with(as(5L, "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Apollo"));
    }

    private static JwtRequestPostProcessor as(Long userId, String role) {
        return jwt().jwt(token -> token.subject(String.valueOf(userId)).claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static ProjectResponse response() {
        Instant now = Instant.parse("2026-12-06T12:00:00Z");
        return new ProjectResponse(10L, "Apollo", "Moon",
                new UserSummary(1L, "owner@example.com", "Olivia", "Owner"), 1, now, now);
    }
}
