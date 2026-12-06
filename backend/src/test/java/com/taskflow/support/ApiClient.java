package com.taskflow.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Small helper for integration tests: register users and log in through the real API.
 */
public final class ApiClient {

    public static final String PASSWORD = "Secret123";
    public static final String ADMIN_EMAIL = "admin@test.local";
    public static final String ADMIN_PASSWORD = "Admin12345";

    private final MockMvc mockMvc;

    public ApiClient(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    public static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    /** Registers an Employee and returns its id. */
    public long register(String email, String firstName, String lastName) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "firstName": "%s", "lastName": "%s"}
                                """.formatted(email, PASSWORD, firstName, lastName)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.user.id")).longValue();
    }

    public String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    public String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    /** A signed-in test user. */
    public record TestUser(long id, String email, String token) {
        public String bearer() {
            return ApiClient.bearer(token);
        }
    }

    /** Registers a user, gives it the role (via the Admin API) and logs it in. */
    public TestUser userWithRole(String role, String firstName) throws Exception {
        String email = uniqueEmail();
        long id = register(email, firstName, "Test");
        if (!"EMPLOYEE".equals(role)) {
            mockMvc.perform(patch("/api/v1/users/" + id + "/role")
                            .header("Authorization", bearer(adminToken()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"role\": \"" + role + "\"}"))
                    .andExpect(status().isOk());
        }
        return new TestUser(id, email, login(email, PASSWORD));
    }

    /** Creates a project as the given user and returns its id. */
    public long createProject(TestUser owner, String name) throws Exception {
        String body = mockMvc.perform(post("/api/v1/projects")
                        .header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + name + "\", \"description\": \"Created in a test\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    public void addMember(TestUser owner, long projectId, String email) throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members")
                        .header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"" + email + "\"}"))
                .andExpect(status().isCreated());
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }
}
