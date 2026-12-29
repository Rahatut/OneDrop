package com.LesMiserables.OneDrop;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OneDropApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private String register(String email, String phone, String role, String bloodType) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of(
                "email", email, "password", "password123", "fullName", email, "phone", phone, "role", role));
        if (bloodType != null) {
            body.put("bloodType", bloodType);
        }
        String response = mvc.perform(send(post("/api/auth/register"), null, body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("token").asText();
    }

    private MockHttpServletRequestBuilder send(MockHttpServletRequestBuilder builder, String token, Object body)
            throws Exception {
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return builder;
    }

    @Test
    void donationFlowAndAccessRules() throws Exception {
        String recipient = register("r1@example.com", "01700000001", "RECIPIENT", null);
        String otherRecipient = register("r2@example.com", "01700000002", "RECIPIENT", null);
        String donor = register("d1@example.com", "01700000003", "DONOR", "O-");

        Map<String, Object> newRequest = Map.of(
                "patientName", "Patient", "bloodType", "A+", "hospital", "DMCH", "city", "Dhaka",
                "contactNumber", "01700000009", "urgency", "HIGH", "latitude", 23.72, "longitude", 90.39,
                "requiredBy", LocalDateTime.now().plusDays(2).withNano(0).toString());

        mvc.perform(send(post("/api/requests"), null, newRequest)).andExpect(status().isUnauthorized());
        mvc.perform(send(post("/api/requests"), donor, newRequest)).andExpect(status().isForbidden());

        String created = mvc.perform(send(post("/api/requests"), recipient, newRequest))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();

        // Browsing donors see the request but no phone number.
        mvc.perform(send(get("/api/requests/available"), donor, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].patientName").value("Patient"))
                .andExpect(jsonPath("$[0].contactNumber").isEmpty());

        // Someone else's request cannot be touched.
        mvc.perform(send(put("/api/requests/" + id + "/cancel"), otherRecipient, null))
                .andExpect(status().isNotFound());

        mvc.perform(send(put("/api/requests/" + id + "/accept"), donor, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactNumber").value("01700000009"));

        mvc.perform(send(get("/api/matches"), recipient, null))
                .andExpect(jsonPath("$[0].donorPhone").value("01700000003"));

        mvc.perform(send(put("/api/requests/" + id + "/complete"), recipient, null))
                .andExpect(jsonPath("$.status").value("FULFILLED"));

        mvc.perform(send(get("/api/requests/donor/history"), donor, null))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(send(get("/api/users/me"), donor, null))
                .andExpect(jsonPath("$.eligibleToDonate").value(false));
    }

    @Test
    void publicPagesAndValidation() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(send(post("/api/auth/register"), null, Map.of("email", "bad")))
                .andExpect(status().isBadRequest());
        mvc.perform(send(post("/api/auth/login"), null,
                        Map.of("email", "nobody@example.com", "password", "password123", "role", "DONOR")))
                .andExpect(status().isUnauthorized());
    }
}
