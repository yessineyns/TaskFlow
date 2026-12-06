package com.taskflow.user;

import static com.taskflow.support.ApiClient.bearer;
import static com.taskflow.support.ApiClient.uniqueEmail;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.taskflow.support.ApiClient;
import com.taskflow.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class UserManagementIT {

    @Autowired
    private MockMvc mockMvc;

    private ApiClient api;

    @BeforeEach
    void setUp() {
        api = new ApiClient(mockMvc);
    }

    @Test
    void adminSearchFiltersSortsAndPagesAgainstTheDatabase() throws Exception {
        // A unique last name isolates this test's users from everything else in the database.
        String tag = "Tag" + UUID.randomUUID().toString().substring(0, 8);
        api.register(uniqueEmail(), "Carla", tag);
        api.register(uniqueEmail(), "Alice", tag);
        long bruno = api.register(uniqueEmail(), "Bruno", tag);
        String admin = api.adminToken();
        mockMvc.perform(patch("/api/v1/users/" + bruno + "/role").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"MANAGER\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users").header("Authorization", bearer(admin))
                        .param("search", tag.toLowerCase())
                        .param("sort", "firstName,asc")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[*].firstName", contains("Alice", "Bruno")));

        mockMvc.perform(get("/api/v1/users").header("Authorization", bearer(admin))
                        .param("search", tag)
                        .param("role", "MANAGER"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName").value("Bruno"));
    }

    @Test
    void sortingByAnUnlistedFieldIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/users").header("Authorization", bearer(api.adminToken()))
                        .param("sort", "passwordHash"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://taskflow.dev/errors/bad-request"));
    }

    @Test
    void employeeIsForbiddenFromUserAdministration() throws Exception {
        String email = uniqueEmail();
        api.register(email, "Eve", "Employee");
        String token = api.login(email, ApiClient.PASSWORD);

        mockMvc.perform(get("/api/v1/users").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleChangeAppearsInTheNextLoginToken() throws Exception {
        String email = uniqueEmail();
        long id = api.register(email, "Mia", "Manager");

        mockMvc.perform(patch("/api/v1/users/" + id + "/role").header("Authorization", bearer(api.adminToken()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"MANAGER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MANAGER"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, ApiClient.PASSWORD)))
                .andExpect(jsonPath("$.user.role").value("MANAGER"));
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        String email = uniqueEmail();
        long id = api.register(email, "Dan", "Disabled");

        mockMvc.perform(patch("/api/v1/users/" + id + "/status").header("Authorization", bearer(api.adminToken()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, ApiClient.PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("This account is disabled"));
    }

    @Test
    void adminCannotDemoteThemselves() throws Exception {
        String admin = api.adminToken();
        String me = mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(admin)))
                .andReturn().getResponse().getContentAsString();
        int adminId = JsonPath.read(me, "$.id");

        mockMvc.perform(patch("/api/v1/users/" + adminId + "/role").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\": \"EMPLOYEE\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownUserIs404() throws Exception {
        mockMvc.perform(get("/api/v1/users/999999").header("Authorization", bearer(api.adminToken())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("User 999999 was not found"));
    }

    @Test
    void userCanRenameThemselvesAndChangePassword() throws Exception {
        String email = uniqueEmail();
        api.register(email, "Old", "Name");
        String token = api.login(email, ApiClient.PASSWORD);

        mockMvc.perform(put("/api/v1/users/me").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\": \"New\", \"lastName\": \"Name\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("New"));

        mockMvc.perform(put("/api/v1/users/me/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"WrongPass1\", \"newPassword\": \"NewPass456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Current password is incorrect"));

        mockMvc.perform(put("/api/v1/users/me/password").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"%s\", \"newPassword\": \"NewPass456\"}".formatted(ApiClient.PASSWORD)))
                .andExpect(status().isNoContent());

        api.login(email, "NewPass456");
    }
}
