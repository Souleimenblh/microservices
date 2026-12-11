package com.awd.monolith;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the job service only (categories + jobs).
 * Runs against in-memory H2 (see src/test/resources/application.yaml), no MySQL needed.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class JobApiIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper mapper;

    // ---------- helpers ----------

    private ResponseEntity<String> call(HttpMethod method, String url, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return rest.exchange(url, method, new HttpEntity<>(body, headers), String.class);
    }

    private JsonNode json(ResponseEntity<String> response) throws Exception {
        return mapper.readTree(response.getBody());
    }

    private int status(ResponseEntity<String> response) {
        return response.getStatusCode().value();
    }

    private long create(String url, String body) throws Exception {
        ResponseEntity<String> response = call(HttpMethod.POST, url, body);
        assertThat(status(response)).isEqualTo(201);
        return json(response).get("id").asLong();
    }

    private long job(String name, boolean available) throws Exception {
        long cat = create("/api/categories", "{\"name\":\"Cat " + name + "\"}");
        return create("/api/jobs", """
                {"name":"%s","description":"d","available":%s,"date":"2026-09-01","categoryId":%d}
                """.formatted(name, available, cat));
    }

    // ---------- tests ----------

    @Test
    void createAndReadJob() throws Exception {
        long j = job("Java Dev", true);

        ResponseEntity<String> response = call(HttpMethod.GET, "/api/jobs/" + j, null);
        assertThat(status(response)).isEqualTo(200);
        assertThat(json(response).get("name").asText()).isEqualTo("Java Dev");
        assertThat(json(response).at("/category/name").asText()).isEqualTo("Cat Java Dev");
    }

    @Test
    void listJobs() throws Exception {
        job("Java Dev", true);
        job("Angular Dev", true);

        ResponseEntity<String> response = call(HttpMethod.GET, "/api/jobs", null);
        assertThat(status(response)).isEqualTo(200);
        assertThat(json(response).size()).isEqualTo(2);
    }

    @Test
    void unknownJobReturns404() {
        assertThat(status(call(HttpMethod.GET, "/api/jobs/999", null))).isEqualTo(404);
    }

    @Test
    void deleteJob() throws Exception {
        long j = job("Java Dev", true);

        assertThat(status(call(HttpMethod.DELETE, "/api/jobs/" + j, null))).isEqualTo(204);
        assertThat(status(call(HttpMethod.GET, "/api/jobs/" + j, null))).isEqualTo(404);
    }
}