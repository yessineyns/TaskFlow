package com.taskflow.task;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** Tasks end to end: permissions, filters, paging, board, optimistic locking and cleanup rules. */
@IntegrationTest
class TaskIT {

    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired
    private MockMvc mockMvc;

    private TestUser owner;
    private TestUser alice;
    private TestUser bob;
    private TestUser outsider;
    private long projectId;

    @BeforeEach
    void setUp() throws Exception {
        ApiClient api = new ApiClient(mockMvc);
        owner = api.userWithRole("MANAGER", "Olivia");
        alice = api.userWithRole("EMPLOYEE", "Alice");
        bob = api.userWithRole("EMPLOYEE", "Bob");
        outsider = api.userWithRole("EMPLOYEE", "Otto");
        projectId = api.createProject(owner, "Tasks project");
        api.addMember(owner, projectId, alice.email());
        api.addMember(owner, projectId, bob.email());
    }

    @Test
    void memberCreatesTaskAndBecomesReporter() throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks").header("Authorization", alice.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Design login page", "priority": "HIGH", "dueDate": "%s", "assigneeId": %d}
                                """.formatted(TODAY.plusDays(3), bob.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.reporter.id").value(alice.id()))
                .andExpect(jsonPath("$.assignee.id").value(bob.id()))
                .andExpect(jsonPath("$.overdue").value(false))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void outsiderCannotSeeOrCreateTasks() throws Exception {
        long taskId = createTask(alice, "Secret", "LOW", null);

        mockMvc.perform(get("/api/v1/tasks/" + taskId).header("Authorization", outsider.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/tasks").header("Authorization", outsider.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"Sneaky\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void assigneeCanMoveButNotEditAndOtherMembersCanDoNeither() throws Exception {
        long taskId = createTask(alice, "Fix bug", "MEDIUM", null);
        assign(taskId, bob.id());

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status").header("Authorization", bob.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"IN_PROGRESS\", \"version\": 1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(put("/api/v1/tasks/" + taskId).header("Authorization", bob.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Renamed\", \"priority\": \"LOW\", \"version\": 2}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/assignee").header("Authorization", alice.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeId\": " + alice.id() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void staleVersionGets409SoNobodyOverwritesAnotherPersonsMove() throws Exception {
        long taskId = createTask(owner, "Shared card", "MEDIUM", null);

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"IN_PROGRESS\", \"version\": 0}"))
                .andExpect(status().isOk());

        // A second client still holding version 0 tries to move the same card.
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\", \"version\": 0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This task was changed by someone else. Reload it and try again."));
    }

    @Test
    void doneSetsCompletedAtAndReopeningClearsIt() throws Exception {
        long taskId = createTask(owner, "Release", "CRITICAL", null);

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\", \"version\": 0}"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"TODO\", \"version\": 1}"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());
    }

    @Test
    void filtersCombineAndPagingWorks() throws Exception {
        long login = createTask(owner, "Login form", "HIGH", TODAY.plusDays(2));
        createTask(owner, "Logout button", "LOW", TODAY.plusDays(10));
        long reports = createTask(owner, "Reports page", "HIGH", TODAY.plusDays(20));
        assign(login, alice.id());
        assign(reports, alice.id());

        // Text search is case-insensitive.
        mockMvc.perform(get(tasksUrl()).header("Authorization", bob.bearer()).param("search", "LOG"))
                .andExpect(jsonPath("$.totalElements").value(2));

        // Priority + assignee + due range together.
        mockMvc.perform(get(tasksUrl()).header("Authorization", bob.bearer())
                        .param("priority", "HIGH")
                        .param("assigneeId", String.valueOf(alice.id()))
                        .param("dueTo", TODAY.plusDays(5).toString()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Login form"));

        // Paging and sorting by priority use the real order (High before Low), not the alphabet.
        mockMvc.perform(get(tasksUrl()).header("Authorization", bob.bearer())
                        .param("sort", "priority,desc").param("sort", "title,asc").param("size", "2"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[*].title", contains("Login form", "Reports page")));
    }

    @Test
    void overdueFilterFindsPastDueTasksThatAreNotDone() throws Exception {
        long late = createTask(owner, "Late task", "MEDIUM", TODAY.plusDays(1));
        long lateButDone = createTask(owner, "Late but done", "MEDIUM", TODAY.plusDays(1));
        createTask(owner, "On time", "MEDIUM", TODAY.plusDays(5));
        moveDueDateToYesterday(late, "Late task");
        moveDueDateToYesterday(lateButDone, "Late but done");
        mockMvc.perform(patch("/api/v1/tasks/" + lateButDone + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\", \"version\": 1}"))
                .andExpect(status().isOk());

        mockMvc.perform(get(tasksUrl()).header("Authorization", owner.bearer()).param("overdue", "true"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Late task"))
                .andExpect(jsonPath("$.content[0].overdue").value(true));
    }

    @Test
    void boardGroupsTasksIntoThreeOrderedColumns() throws Exception {
        long low = createTask(owner, "Low card", "LOW", null);
        createTask(owner, "Critical card", "CRITICAL", null);
        long done = createTask(owner, "Done card", "MEDIUM", null);
        mockMvc.perform(patch("/api/v1/tasks/" + done + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\", \"version\": 0}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/tasks/" + low + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"IN_PROGRESS\", \"version\": 0}"))
                .andExpect(status().isOk());
        createTask(owner, "Another todo", "LOW", null);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/board").header("Authorization", alice.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns[*].status", contains("TODO", "IN_PROGRESS", "DONE")))
                .andExpect(jsonPath("$.columns[0].tasks[*].title", contains("Critical card", "Another todo")))
                .andExpect(jsonPath("$.columns[1].tasks[*].title", contains("Low card")))
                .andExpect(jsonPath("$.columns[2].tasks[*].title", contains("Done card")));
    }

    @Test
    void myTasksListsWhatIsAssignedToMeAcrossProjects() throws Exception {
        ApiClient api = new ApiClient(mockMvc);
        long otherProject = api.createProject(owner, "Second project");
        api.addMember(owner, otherProject, alice.email());

        long first = createTask(owner, "Mine in project one", "MEDIUM", null);
        long second = createTaskIn(otherProject, owner, "Mine in project two");
        createTask(owner, "Not mine", "MEDIUM", null);
        assign(first, alice.id());
        assign(second, alice.id());

        mockMvc.perform(get("/api/v1/tasks/mine").header("Authorization", alice.bearer()))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].title", containsInAnyOrder("Mine in project one", "Mine in project two")));
    }

    @Test
    void assigningSomeoneOutsideTheProjectIsRefused() throws Exception {
        long taskId = createTask(owner, "Task", "MEDIUM", null);

        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/assignee").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeId\": " + outsider.id() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The assignee must be a member of this project"));
    }

    @Test
    void removingAMemberUnassignsOnlyTheirUnfinishedTasks() throws Exception {
        long open = createTask(owner, "Open", "MEDIUM", null);
        long finished = createTask(owner, "Finished", "MEDIUM", null);
        assign(open, bob.id());
        assign(finished, bob.id());
        mockMvc.perform(patch("/api/v1/tasks/" + finished + "/status").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\", \"version\": 1}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/projects/" + projectId + "/members/" + bob.id()).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/tasks/" + open).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.assignee").doesNotExist());
        mockMvc.perform(get("/api/v1/tasks/" + finished).header("Authorization", owner.bearer()))
                .andExpect(jsonPath("$.assignee.id").value(bob.id()));
    }

    @Test
    void reporterCanDeleteAndDeletingTheProjectRemovesItsTasks() throws Exception {
        long mine = createTask(alice, "Alice's task", "LOW", null);
        long other = createTask(owner, "Owner's task", "LOW", null);

        mockMvc.perform(delete("/api/v1/tasks/" + other).header("Authorization", alice.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/tasks/" + mine).header("Authorization", alice.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/projects/" + projectId).header("Authorization", owner.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/tasks/" + other).header("Authorization", ApiClient.bearer(new ApiClient(mockMvc).adminToken())))
                .andExpect(status().isNotFound());
    }

    private String tasksUrl() {
        return "/api/v1/projects/" + projectId + "/tasks";
    }

    private long createTask(TestUser user, String title, String priority, LocalDate dueDate) throws Exception {
        String due = dueDate == null ? "null" : "\"" + dueDate + "\"";
        String body = mockMvc.perform(post(tasksUrl()).header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"%s\", \"priority\": \"%s\", \"dueDate\": %s}".formatted(title, priority, due)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long createTaskIn(long otherProjectId, TestUser user, String title) throws Exception {
        String body = mockMvc.perform(post("/api/v1/projects/" + otherProjectId + "/tasks").header("Authorization", user.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"" + title + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void assign(long taskId, long userId) throws Exception {
        mockMvc.perform(patch("/api/v1/tasks/" + taskId + "/assignee").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeId\": " + userId + "}"))
                .andExpect(status().isOk());
    }

    /** New tasks cannot have a past due date, but an edit can move it into the past (version 0 to 1). */
    private void moveDueDateToYesterday(long taskId, String title) throws Exception {
        mockMvc.perform(put("/api/v1/tasks/" + taskId).header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"%s\", \"priority\": \"MEDIUM\", \"dueDate\": \"%s\", \"version\": 0}"
                                .formatted(title, TODAY.minusDays(1))))
                .andExpect(status().isOk());
    }
}
