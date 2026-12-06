package com.taskflow.task;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskflow.common.config.ClockConfig;
import com.taskflow.common.config.PropertiesConfig;
import com.taskflow.common.security.JwtConfig;
import com.taskflow.common.security.SecurityConfig;
import com.taskflow.common.web.PageResponse;
import java.time.LocalDate;
import java.util.List;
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

@WebMvcTest(TaskController.class)
@Import({SecurityConfig.class, JwtConfig.class, PropertiesConfig.class, ClockConfig.class})
@ActiveProfiles("test")
class TaskControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void createRejectsBlankTitleAndPastDueDate() throws Exception {
        mockMvc.perform(post("/api/v1/projects/10/tasks").with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\", \"dueDate\": \"2000-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dueDate"))
                .andExpect(jsonPath("$.errors[1].field").value("title"));

        verifyNoInteractions(taskService);
    }

    @Test
    void unknownPriorityInTheBodyIsA400() throws Exception {
        mockMvc.perform(post("/api/v1/projects/10/tasks").with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Ship\", \"priority\": \"URGENT\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void statusChangeRequiresAVersion() throws Exception {
        mockMvc.perform(patch("/api/v1/tasks/100/status").with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DONE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));
    }

    @Test
    void searchPassesEveryFilterToTheService() throws Exception {
        when(taskService.search(eq(10L), any(), any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/projects/10/tasks").with(member())
                        .param("search", "login")
                        .param("status", "IN_PROGRESS")
                        .param("priority", "HIGH")
                        .param("assigneeId", "3")
                        .param("dueFrom", "2026-12-01")
                        .param("dueTo", "2026-12-31")
                        .param("overdue", "true"))
                .andExpect(status().isOk());

        verify(taskService).search(eq(10L), eq(new TaskFilter("login", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, 3L,
                LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"), true)), any(), any());
    }

    @Test
    void badDateFilterIsA400() throws Exception {
        mockMvc.perform(get("/api/v1/projects/10/tasks").with(member()).param("dueFrom", "next week"))
                .andExpect(status().isBadRequest());
    }

    private static JwtRequestPostProcessor member() {
        return jwt().jwt(token -> token.subject("2").claim("role", "EMPLOYEE"))
                .authorities(new SimpleGrantedAuthority("ROLE_EMPLOYEE"));
    }
}
