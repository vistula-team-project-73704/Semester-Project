package pl.vistula.taskmanager.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TaskManagerApiIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void registerStoragePath(DynamicPropertyRegistry registry) {
        registry.add("app.storage.file-path", () -> tempDir.resolve("integration-test.json").toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthAndInfoEndpointsRespondWithMetadata() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")))
                .andExpect(jsonPath("$.storage", is("in-memory-cache + json-file")));

        mockMvc.perform(get("/info.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId", is("73704")))
                .andExpect(jsonPath("$.partnerStudentId", is("73206")));
    }

    @Test
    void fullCategoryAndTaskCrudLifecycleWithValidation() throws Exception {
        // 1. Validation error on blank category name -> 400
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Validation Failed")))
                .andExpect(jsonPath("$.fieldErrors.name").exists());

        // 2. Create category -> 201
        MvcResult catResult = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Health\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Health")))
                .andReturn();
        long categoryId = objectMapper.readTree(catResult.getResponse().getContentAsString()).get("id").asLong();

        // 3. Duplicate category -> 409 Conflict
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"health\"}"))
                .andExpect(status().isConflict());

        // 4. Create task in new category -> 201
        String createTaskBody = """
                {
                  "title": "Morning 5km Run",
                  "description": "Park loop before lectures",
                  "categoryId": %d,
                  "priority": "HIGH",
                  "dueDate": "2027-01-05"
                }
                """.formatted(categoryId);

        MvcResult taskResult = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createTaskBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title", is("Morning 5km Run")))
                .andExpect(jsonPath("$.categoryName", is("Health")))
                .andExpect(jsonPath("$.priority", is("HIGH")))
                .andExpect(jsonPath("$.completed", is(false)))
                .andReturn();
        long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();

        // 5. Filter by categoryId & priority
        mockMvc.perform(get("/api/tasks")
                        .param("categoryId", String.valueOf(categoryId))
                        .param("priority", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) taskId)));

        // 6. Toggle status via PATCH
        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed", is(true)));

        // 7. Full update via PUT
        String updateBody = """
                {
                  "title": "Evening 5km Run",
                  "description": "Updated schedule",
                  "categoryId": %d,
                  "completed": true,
                  "priority": "MEDIUM",
                  "dueDate": "2027-01-06"
                }
                """.formatted(categoryId);

        mockMvc.perform(put("/api/tasks/{id}", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Evening 5km Run")))
                .andExpect(jsonPath("$.priority", is("MEDIUM")));

        // 8. Deleting category while task is assigned -> 409 Conflict
        mockMvc.perform(delete("/api/categories/{id}", categoryId))
                .andExpect(status().isConflict());

        // 9. Statistics endpoint reflects current counts
        mockMvc.perform(get("/api/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks", greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.tasksPerCategory").isArray());

        // 10. Delete task -> 204, then delete now-empty category -> 204
        mockMvc.perform(delete("/api/tasks/{id}", taskId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/{id}", taskId))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/categories/{id}", categoryId))
                .andExpect(status().isNoContent());
    }

    @Test
    void searchFilterMatchesTitleAndDescriptionCaseInsensitively() throws Exception {
        MvcResult catResult = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"SearchTest\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long categoryId = objectMapper.readTree(catResult.getResponse().getContentAsString()).get("id").asLong();

        String createTaskBody = """
                {
                  "title": "Prepare Cryptography Slides",
                  "description": "Include RSA and AES examples",
                  "categoryId": %d,
                  "priority": "HIGH",
                  "dueDate": "2027-02-01"
                }
                """.formatted(categoryId);

        MvcResult taskResult = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createTaskBody))
                .andExpect(status().isCreated())
                .andReturn();
        long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();

        // Match by lowercase title keyword
        mockMvc.perform(get("/api/tasks").param("search", "  cryptography  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) taskId)));

        // Match by lowercase description keyword
        mockMvc.perform(get("/api/tasks").param("search", "rsa and aes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) taskId)));

        // Non-matching keyword returns empty array
        mockMvc.perform(get("/api/tasks").param("search", "xyznonexistent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Clean up
        mockMvc.perform(delete("/api/tasks/{id}", taskId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/categories/{id}", categoryId)).andExpect(status().isNoContent());
    }

    @Test
    void exportTasksAsCsvReturnsValidCsvWithHeadersAndEscaping() throws Exception {
        MvcResult catResult = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"ExportTest\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long categoryId = objectMapper.readTree(catResult.getResponse().getContentAsString()).get("id").asLong();

        String createTaskBody = """
                {
                  "title": "Review \\"Alpha\\", Beta",
                  "description": "CSV export check, line 1",
                  "categoryId": %d,
                  "priority": "LOW",
                  "dueDate": "2027-03-10"
                }
                """.formatted(categoryId);

        MvcResult taskResult = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createTaskBody))
                .andExpect(status().isCreated())
                .andReturn();
        long taskId = objectMapper.readTree(taskResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/export/csv").param("categoryId", String.valueOf(categoryId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, is("attachment; filename=\"tasks-export.csv\"")))
                .andExpect(content().string(containsString("id,title,description,category,priority,completed,dueDate")))
                .andExpect(content().string(containsString("\"Review \"\"Alpha\"\", Beta\"")))
                .andExpect(content().string(containsString("\"CSV export check, line 1\"")));

        // Clean up
        mockMvc.perform(delete("/api/tasks/{id}", taskId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/categories/{id}", categoryId)).andExpect(status().isNoContent());
    }


    @Test
    void statisticsTracksOverdueTasksAndPriorityBreakdown() throws Exception {
        MvcResult catResult = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"OverdueTest\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long categoryId = objectMapper.readTree(catResult.getResponse().getContentAsString()).get("id").asLong();

        // Incomplete past-due HIGH priority task (should count as overdue)
        String overdueTaskBody = """
                {
                  "title": "Overdue High Task",
                  "description": "Missed deadline",
                  "categoryId": %d,
                  "priority": "HIGH",
                  "dueDate": "2025-01-01"
                }
                """.formatted(categoryId);

        MvcResult overdueResult = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overdueTaskBody))
                .andExpect(status().isCreated())
                .andReturn();
        long overdueTaskId = objectMapper.readTree(overdueResult.getResponse().getContentAsString()).get("id").asLong();

        // Completed past-due task (should NOT count as overdue)
        String completedPastBody = """
                {
                  "title": "Finished Past Task",
                  "description": "Done already",
                  "categoryId": %d,
                  "priority": "LOW",
                  "dueDate": "2025-01-01"
                }
                """.formatted(categoryId);

        MvcResult completedResult = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(completedPastBody))
                .andExpect(status().isCreated())
                .andReturn();
        long completedTaskId = objectMapper.readTree(completedResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/api/tasks/{id}/status", completedTaskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueTasks", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.tasksByPriority.HIGH", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.tasksByPriority.MEDIUM").exists())
                .andExpect(jsonPath("$.tasksByPriority.LOW", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.overdueTaskList").isArray());

        // Clean up
        mockMvc.perform(delete("/api/tasks/{id}", overdueTaskId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/tasks/{id}", completedTaskId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/categories/{id}", categoryId)).andExpect(status().isNoContent());
    }
}