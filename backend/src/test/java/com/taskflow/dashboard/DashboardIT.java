package com.taskflow.dashboard;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.taskflow.support.ApiClient;
import com.taskflow.support.ApiClient.TestUser;
import com.taskflow.support.IntegrationTest;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Builds a small project whose numbers are known by hand, then checks that every statistic
 * matches. Real PostgreSQL, so the grouped and CASE queries run exactly as in production.
 *
 * <pre>
 *  Task  Priority  Assignee  Status       Due
 *  A1    HIGH      Alice     To Do        today + 2
 *  A2    CRITICAL  Alice     In Progress  yesterday  (overdue)
 *  B1    LOW       Bob       Done         -
 *  U1    MEDIUM    nobody    To Do        today + 20
 * </pre>
 */
@IntegrationTest
class DashboardIT {

    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired
    private MockMvc mockMvc;

    private ApiClient api;
    private TestUser owner;
    private TestUser alice;
    private TestUser outsider;
    private long projectId;

    @BeforeEach
    void setUp() throws Exception {
        api = new ApiClient(mockMvc);
        owner = api.userWithRole("MANAGER", "Olivia");
        alice = api.userWithRole("EMPLOYEE", "Alice");
        TestUser bob = api.userWithRole("EMPLOYEE", "Bob");
        outsider = api.userWithRole("EMPLOYEE", "Otto");
        projectId = api.createProject(owner, "Stats project");
        api.addMember(owner, projectId, alice.email());
        api.addMember(owner, projectId, bob.email());

        createTask("A1", "HIGH", alice.id(), TODAY.plusDays(2));
        long a2 = createTask("A2", "CRITICAL", alice.id(), TODAY.plusDays(1));
        editDueDate(a2, "A2", "CRITICAL", TODAY.minusDays(1));
        moveTo(a2, "IN_PROGRESS", 1);
        long b1 = createTask("B1", "LOW", bob.id(), null);
        moveTo(b1, "DONE", 0);
        createTask("U1", "MEDIUM", null, TODAY.plusDays(20));
    }

    @Test
    void projectStatsMatchTheHandCountedNumbers() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/stats").header("Authorization", alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.totalTasks").value(4))
                .andExpect(jsonPath("$.byStatus.TODO").value(2))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.byStatus.DONE").value(1))
                .andExpect(jsonPath("$.byPriority.LOW").value(1))
                .andExpect(jsonPath("$.byPriority.MEDIUM").value(1))
                .andExpect(jsonPath("$.byPriority.HIGH").value(1))
                .andExpect(jsonPath("$.byPriority.CRITICAL").value(1))
                .andExpect(jsonPath("$.overdue").value(1))
                .andExpect(jsonPath("$.unassignedOpen").value(1))
                .andExpect(jsonPath("$.completionRate").value(25))
                .andExpect(jsonPath("$.completedLast7Days").value(1))
                .andExpect(jsonPath("$.workload[*].user.firstName").value(contains("Alice", "Bob", "Olivia")))
                .andExpect(jsonPath("$.workload[0].todo").value(1))
                .andExpect(jsonPath("$.workload[0].inProgress").value(1))
                .andExpect(jsonPath("$.workload[0].open").value(2))
                .andExpect(jsonPath("$.workload[0].overdue").value(1))
                .andExpect(jsonPath("$.workload[1].open").value(0));
    }

    @Test
    void emptyProjectHasZeroesEverywhere() throws Exception {
        long empty = api.createProject(owner, "Empty project");

        mockMvc.perform(get("/api/v1/projects/" + empty + "/stats").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(0))
                .andExpect(jsonPath("$.byStatus.TODO").value(0))
                .andExpect(jsonPath("$.byPriority.CRITICAL").value(0))
                .andExpect(jsonPath("$.completionRate").value(0))
                .andExpect(jsonPath("$.workload.length()").value(1));
    }

    @Test
    void outsidersGet404AndAdminsCanSeeAnyProject() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/stats").header("Authorization", outsider.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/stats")
                        .header("Authorization", ApiClient.bearer(api.adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(4));
    }

    @Test
    void myDashboardCountsOnlyMyTasks() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myOpenTasks").value(2))
                .andExpect(jsonPath("$.myInProgress").value(1))
                .andExpect(jsonPath("$.myOverdue").value(1))
                .andExpect(jsonPath("$.dueThisWeek").value(1))
                .andExpect(jsonPath("$.myProjects").value(1))
                .andExpect(jsonPath("$.platform").value(nullValue()));

        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", outsider.bearer()))
                .andExpect(jsonPath("$.myOpenTasks").value(0))
                .andExpect(jsonPath("$.myProjects").value(0));
    }

    @Test
    void adminDashboardIncludesPlatformTotals() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard").header("Authorization", ApiClient.bearer(api.adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platform.users").value(greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.platform.projects").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.platform.tasks").value(greaterThanOrEqualTo(4)));
    }

    @Test
    void dashboardRequiresAToken() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard")).andExpect(status().isUnauthorized());
    }

    private long createTask(String title, String priority, Long assigneeId, LocalDate dueDate) throws Exception {
        String due = dueDate == null ? "null" : "\"" + dueDate + "\"";
        String body = mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks")
                        .header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"%s\", \"priority\": \"%s\", \"assigneeId\": %s, \"dueDate\": %s}"
                                .formatted(title, priority, assigneeId, due)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void editDueDate(long taskId, String title, String priority, LocalDate dueDate) throws Exception {
        mockMvc.perform(put("/api/v1/tasks/" + taskId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"%s\", \"priority\": \"%s\", \"dueDate\": \"%s\", \"version\": 0}"
                                .formatted(title, priority, dueDate)))
                .andExpect(status().isOk());
    }

    private void moveTo(long taskId, String status, int version) throws Exception {
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"%s\", \"version\": %d}".formatted(status, version)))
                .andExpect(status().isOk());
    }
}
