package rsatu.com.storehouse7248;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BatchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void batchLifecycleAndApiRulesWorkCorrectly() throws Exception {
        // 1. Create batch -> 201 Created, status ACTIVE
        MvcResult createResult = mockMvc.perform(post("/batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productName\":\"Самокат\",\"quantity\":10}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.productName").value("Самокат"))
                .andExpect(jsonPath("$.quantity").value(10))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        long id = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        // 2. Get batch by id -> 200 OK; unknown id -> 404 Not Found
        mockMvc.perform(get("/batches/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/batches/{id}", 999999))
                .andExpect(status().isNotFound());

        // 3. Sell partial quantity -> 200 OK
        mockMvc.perform(post("/batches/{id}/sell", id).param("quantity", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(6))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 4. Sell more than remaining -> 409 Conflict
        mockMvc.perform(post("/batches/{id}/sell", id).param("quantity", "7"))
                .andExpect(status().isConflict());

        // 5. Filter active batches by productName
        mockMvc.perform(get("/batches").param("productName", "Самокат"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));

        // 6. Sell remaining quantity -> SOLD_OUT and excluded from GET /batches
        mockMvc.perform(post("/batches/{id}/sell", id).param("quantity", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(0))
                .andExpect(jsonPath("$.status").value("SOLD_OUT"));

        mockMvc.perform(get("/batches").param("productName", "Самокат"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) id))));

        // 7. Selling from SOLD_OUT -> 409 Conflict
        mockMvc.perform(post("/batches/{id}/sell", id).param("quantity", "1"))
                .andExpect(status().isConflict());
    }

    @Test
    void expiredBatchCannotBeSoldAndIsZeroedByExpireCheck() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productName\":\"Кефир\",\"quantity\":5,\"ttlSeconds\":0}"))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long id = created.get("id").asLong();

        // Already expired (ttlSeconds = 0 -> now >= expiresAt) -> 409 Conflict
        mockMvc.perform(post("/batches/{id}/sell", id).param("quantity", "1"))
                .andExpect(status().isConflict());

        // Manual expire-check writes it off
        mockMvc.perform(post("/batches/expire-check"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        mockMvc.perform(get("/batches/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.quantity").value(0));
    }
}
