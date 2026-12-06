package com.taskflow.project;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskflow.support.ApiClient;
import com.taskflow.support.ApiClient.TestUser;
import com.taskflow.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** The permission matrix end to end: owner, member, outsider and Admin against a real database. */
@IntegrationTest
class ProjectIT {

    @Autowired
    private MockMvc mockMvc;

    private ApiClient api;
    private TestUser manager;
    private TestUser employee;
    private TestUser outsider;
    private long projectId;

    @BeforeEach
    void setUp() throws Exception {
        api = new ApiClient(mockMvc);
        manager = api.userWithRole("MANAGER", "Olivia");
        employee = api.userWithRole("EMPLOYEE", "Eve");
        outsider = api.userWithRole("MANAGER", "Otto");
        projectId = api.createProject(manager, "Apollo " + UUID.randomUUID());
        api.addMember(manager, projectId, employee.email());
    }

    @Test
    void memberSeesTheProjectInTheirListAndOutsiderDoesNot() throws Exception {
        mockMvc.perform(get("/api/v1/projects").header("Authorization", employee.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem((int) projectId)));

        mockMvc.perform(get("/api/v1/projects").header("Authorization", outsider.bearer()))
                .andExpect(jsonPath("$.content[*].id", not(hasItem((int) projectId))));
    }

    @Test
    void outsiderGets404SoTheProjectStaysHidden() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId).header("Authorization", outsider.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/members").header("Authorization", outsider.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void memberCanViewButNotEditOrInvite() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId).header("Authorization", employee.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(2))
                .andExpect(jsonPath("$.owner.id").value(manager.id()));

        mockMvc.perform(put("/api/v1/projects/" + projectId).header("Authorization", employee.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Hijacked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members").header("Authorization", employee.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"" + outsider.email() + "\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void membersListFlagsTheOwner() throws Exception {
        mockMvc.perform(get("/api/v1/projects/" + projectId + "/members").header("Authorization", employee.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].userId", containsInAnyOrder((int) manager.id(), (int) employee.id())))
                .andExpect(jsonPath("$[?(@.userId == " + manager.id() + ")].owner").value(true))
                .andExpect(jsonPath("$[?(@.userId == " + employee.id() + ")].owner").value(false));
    }

    @Test
    void ownerManagesMembersWithClearErrors() throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members").header("Authorization", manager.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"" + employee.email() + "\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members").header("Authorization", manager.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"nobody-" + UUID.randomUUID() + "@example.com\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/projects/" + projectId + "/members/" + manager.id()).header("Authorization", manager.bearer()))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/projects/" + projectId + "/members/" + employee.id()).header("Authorization", manager.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/projects/" + projectId).header("Authorization", employee.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminSeesAndManagesEveryProject() throws Exception {
        String admin = ApiClient.bearer(api.adminToken());

        mockMvc.perform(put("/api/v1/projects/" + projectId).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Renamed by admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed by admin"))
                .andExpect(jsonPath("$.description").doesNotExist());
    }

    @Test
    void searchFindsProjectsByNameAndPages() throws Exception {
        String tag = "Zeta" + UUID.randomUUID().toString().substring(0, 6);
        api.createProject(manager, tag + " One");
        api.createProject(manager, tag + " Two");
        api.createProject(manager, tag + " Three");

        mockMvc.perform(get("/api/v1/projects").header("Authorization", manager.bearer())
                        .param("search", tag.toUpperCase()).param("size", "2").param("sort", "name,asc"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value(tag + " One"))
                .andExpect(jsonPath("$.content[0].memberCount").value(1));
    }

    @Test
    void ownerDeletesTheProjectAndItsMemberships() throws Exception {
        mockMvc.perform(delete("/api/v1/projects/" + projectId).header("Authorization", employee.bearer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/projects/" + projectId).header("Authorization", manager.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/projects/" + projectId).header("Authorization", manager.bearer()))
                .andExpect(status().isNotFound());
    }
}
