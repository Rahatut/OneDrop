package com.LesMiserables.OneDrop;

import com.LesMiserables.OneDrop.request.RequestExpiryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RequestExpiryService expiry;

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
    void closingAndExpiringRequests() throws Exception {
        String recipient = register("r3@example.com", "01700000011", "RECIPIENT", null);
        String donor = register("d2@example.com", "01700000012", "DONOR", "AB+");

        // The same phone number written differently is still taken.
        mvc.perform(send(post("/api/auth/register"), null, Map.of("email", "r4@example.com",
                        "password", "password123", "fullName", "r4", "phone", "017-0000 0011", "role", "RECIPIENT")))
                .andExpect(status().isConflict());

        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Dhaka")).withNano(0);
        Map<String, Object> body = new HashMap<>(Map.of(
                "patientName", "Patient", "bloodType", "AB+", "hospital", "DMCH", "city", "Dhaka",
                "contactNumber", "01700000019", "urgency", "HIGH", "latitude", 23.72, "longitude", 90.39,
                "requiredBy", now.plusDays(10).toString()));

        // Ten days away is not "high" urgency.
        mvc.perform(send(post("/api/requests"), recipient, body)).andExpect(status().isBadRequest());
        body.put("requiredBy", now.plusDays(2).toString());

        long first = create(recipient, body);
        mvc.perform(send(put("/api/requests/" + first + "/accept"), donor, null)).andExpect(status().isOk());
        mvc.perform(send(delete("/api/requests/" + first), recipient, null)).andExpect(status().isBadRequest());

        // A cancelled match stays visible to the donor, without the phone number.
        mvc.perform(send(put("/api/requests/" + first + "/cancel"), recipient, null)).andExpect(status().isOk());
        mvc.perform(send(get("/api/matches"), donor, null))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"))
                .andExpect(jsonPath("$[0].contactNumber").isEmpty());

        // Once the needed day has passed, an unconfirmed match expires and both sides are told.
        long matched = create(recipient, body);
        long open = create(recipient, body);
        mvc.perform(send(put("/api/requests/" + matched + "/accept"), donor, null)).andExpect(status().isOk());
        mvc.perform(send(get("/api/notifications"), recipient, null))
                .andExpect(jsonPath("$.items[0].message").value(containsString("accepted your")));
        jdbc.update("update requests set required_by = ? where id in (?, ?)", now.minusDays(1), matched, open);
        expiry.expireOverdueRequests();
        mvc.perform(send(get("/api/requests/mine"), recipient, null))
                .andExpect(jsonPath("$[?(@.id == " + matched + ")].status").value("EXPIRED"))
                .andExpect(jsonPath("$[?(@.id == " + open + ")].status").value("EXPIRED"));
        mvc.perform(send(put("/api/requests/" + matched + "/complete"), recipient, null))
                .andExpect(status().isBadRequest());
        mvc.perform(send(get("/api/notifications"), donor, null))
                .andExpect(jsonPath("$.items[0].message").value(containsString("expired")));
    }

    @Test
    void hospitalStaffPostNeedsAndConfirmDonations() throws Exception {
        String admin = login("admin@example.com", "admin-password", "ADMIN");
        String created = mvc.perform(send(post("/api/admin/organizations"), admin, Map.of(
                        "type", "HOSPITAL", "name", "Test Hospital", "city", "Dhaka", "phone", "01800000001",
                        "latitude", 23.72, "longitude", 90.39)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String code = json.readTree(created).get("joinCode").asText();

        Map<String, Object> signUp = new HashMap<>(Map.of("email", "staff@example.com", "password", "password123",
                "fullName", "Staff", "phone", "01800000002", "role", "STAFF", "joinCode", "WRONG"));
        mvc.perform(send(post("/api/auth/register"), null, signUp)).andExpect(status().isBadRequest());
        signUp.put("joinCode", code);
        String token = mvc.perform(send(post("/api/auth/register"), null, signUp))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String staff = json.readTree(token).get("token").asText();
        String donor = register("d3@example.com", "01800000003", "DONOR", "O-");

        // Only the administrator manages organizations, and the public list has no codes.
        mvc.perform(send(get("/api/admin/organizations"), staff, null)).andExpect(status().isForbidden());
        mvc.perform(send(get("/api/organizations"), donor, null))
                .andExpect(jsonPath("$[0].name").value("Test Hospital"))
                .andExpect(jsonPath("$[0].joinCode").doesNotExist());

        // Medical data: the owner can read it back, staff cannot use that endpoint at all.
        mvc.perform(send(put("/api/health-profile"), donor, Map.of("weightKg", 70, "allergies", "None known")))
                .andExpect(status().isOk());
        mvc.perform(send(get("/api/health-profile"), staff, null)).andExpect(status().isForbidden());
        String files = mvc.perform(multipart("/api/health-profile/files")
                        .file(new MockMultipartFile("file", "cbc.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                        .header("Authorization", "Bearer " + donor))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long fileId = json.readTree(files).get(0).get("id").asLong();
        mvc.perform(send(get("/api/health-profile/files/" + fileId), donor, null)).andExpect(status().isOk());
        String other = register("d4@example.com", "01800000004", "DONOR", "O-");
        mvc.perform(send(get("/api/health-profile/files/" + fileId), other, null))
                .andExpect(status().isNotFound());

        String needs = mvc.perform(send(post("/api/staff/requests"), staff, Map.of(
                        "bloodType", "B+", "urgency", "HIGH", "donorsNeeded", 2,
                        "requiredBy", LocalDateTime.now(ZoneId.of("Asia/Dhaka")).plusDays(2).withNano(0).toString())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long first = json.readTree(needs).get(0).get("id").asLong();
        long second = json.readTree(needs).get(1).get("id").asLong();

        mvc.perform(send(put("/api/requests/" + first + "/accept"), donor, null)).andExpect(status().isOk());
        mvc.perform(send(get("/api/staff/requests"), staff, null))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].donorPhone").value("01800000003"))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].donorHealth.weightKg").value(70.0));
        mvc.perform(send(put("/api/staff/requests/" + first + "/complete"), staff, null))
                .andExpect(jsonPath("$.status").value("FULFILLED"))
                // The medical summary goes away once the match is no longer active.
                .andExpect(jsonPath("$.donorHealth").isEmpty())
                .andExpect(jsonPath("$.donorTrust.donations").value(1));
        mvc.perform(send(put("/api/staff/requests/" + second + "/cancel"), staff, null)).andExpect(status().isOk());
    }

    private String login(String email, String password, String role) throws Exception {
        String response = mvc.perform(send(post("/api/auth/login"), null,
                        Map.of("email", email, "password", password, "role", role)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("token").asText();
    }

    private long create(String token, Map<String, Object> body) throws Exception {
        String response = mvc.perform(send(post("/api/requests"), token, body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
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
