package com.taskflow.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskflow.common.config.ClockConfig;
import com.taskflow.common.config.PropertiesConfig;
import com.taskflow.common.security.JwtConfig;
import com.taskflow.common.security.SecurityConfig;
import com.taskflow.common.web.PageResponse;
import com.taskflow.user.dto.UserResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtConfig.class, PropertiesConfig.class, ClockConfig.class})
@ActiveProfiles("test")
class UserControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void employeeCannotListUsers() throws Exception {
        mockMvc.perform(get("/api/v1/users").with(as(5L, "EMPLOYEE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://taskflow.dev/errors/forbidden"));

        verifyNoInteractions(userService);
    }

    @Test
    void managerCannotChangeRoles() throws Exception {
        mockMvc.perform(patch("/api/v1/users/2/role").with(as(5L, "MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\": \"ADMIN\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminListPassesFiltersAndReturnsPageShape() throws Exception {
        when(userService.search(any(), any())).thenReturn(new PageResponse<>(List.of(user()), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/users?search=ana&role=EMPLOYEE&enabled=true").with(as(1L, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("ana@example.com"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0));

        verify(userService).search(eq(new UserSearchCriteria("ana", Role.EMPLOYEE, true)), any(Pageable.class));
    }

    @Test
    void unknownRoleFilterIsA400NotA500() throws Exception {
        mockMvc.perform(get("/api/v1/users?role=SUPERUSER").with(as(1L, "ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("'SUPERUSER' is not a valid value for 'role'"));
    }

    @Test
    void roleChangeUsesTheCallerIdFromTheToken() throws Exception {
        when(userService.changeRole(2L, Role.MANAGER, 1L)).thenReturn(user());

        mockMvc.perform(patch("/api/v1/users/2/role").with(as(1L, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\": \"MANAGER\"}"))
                .andExpect(status().isOk());

        verify(userService).changeRole(2L, Role.MANAGER, 1L);
    }

    @Test
    void roleChangeWithoutRoleIsRejected() throws Exception {
        mockMvc.perform(patch("/api/v1/users/2/role").with(as(1L, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("role"));
    }

    @Test
    void weakNewPasswordIsRejectedBeforeReachingTheService() throws Exception {
        mockMvc.perform(put("/api/v1/users/me/password").with(as(5L, "EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"Secret123\", \"newPassword\": \"password\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));

        verifyNoInteractions(userService);
    }

    @Test
    void anyUserCanUpdateTheirOwnProfile() throws Exception {
        when(userService.updateProfile(eq(5L), any())).thenReturn(user());

        mockMvc.perform(put("/api/v1/users/me").with(as(5L, "EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\": \"Ana\", \"lastName\": \"Silva\"}"))
                .andExpect(status().isOk());
    }

    private static JwtRequestPostProcessor as(Long userId, String role) {
        return jwt().jwt(token -> token.subject(String.valueOf(userId)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static UserResponse user() {
        return new UserResponse(2L, "ana@example.com", "Ana", "Silva", Role.EMPLOYEE, true,
                Instant.parse("2026-12-01T10:00:00Z"));
    }
}
