package com.awd.monolith;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the full application on a random port and calls it over real HTTP (no MockMvc).
 * Uses in-memory H2 (see src/test/resources/application.yaml), no MySQL needed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AwdMonolithApiIntegrationTest {

    @Autowired
    private TestRestTemplate rest;   // already pointed at http://localhost:<random port>

    // ---------- HTTP helpers ----------

    private ResponseEntity<JsonNode> send(HttpMethod method, String url, String body) {
        HttpEntity<String> entity;
        if (body == null) {
            entity = new HttpEntity<>((String) null);
        } else {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            entity = new HttpEntity<>(body, headers);
        }
        return rest.exchange(url, method, entity, JsonNode.class);
    }

    private ResponseEntity<JsonNode> get(String url)               { return send(HttpMethod.GET, url, null); }
    private ResponseEntity<JsonNode> post(String url, String body) { return send(HttpMethod.POST, url, body); }
    private ResponseEntity<JsonNode> put(String url, String body)  { return send(HttpMethod.PUT, url, body); }
    private ResponseEntity<JsonNode> delete(String url)            { return send(HttpMethod.DELETE, url, null); }

    /** Asserts the status and, on failure, prints the URL and the server's response body. */
    private void expect(HttpStatus expected, ResponseEntity<JsonNode> res, String what) {
        assertThat(res.getStatusCode().value())
                .as("%s -> response body: %s", what, res.getBody())
                .isEqualTo(expected.value());
    }

    /** POST, assert 201, return the new id. */
    private long create(String url, String body) {
        ResponseEntity<JsonNode> res = post(url, body);
        expect(HttpStatus.CREATED, res, "POST " + url);
        return res.getBody().get("id").asLong();
    }

    private long candidate(String email) {
        return create("/api/candidates", """
                {"firstname":"Badia","lastname":"Abouhdid","email":"%s",
                 "address":{"street":"Avenue Habib Bourguiba","houseNumber":"12","zipCode":"1001"}}
                """.formatted(email));
    }

    private long job(String name, boolean available) {
        long cat = create("/api/categories", "{\"name\":\"Cat " + name + "\"}");
        return create("/api/jobs", """
                {"name":"%s","description":"d","available":%s,"date":"2026-09-01","categoryId":%d}
                """.formatted(name, available, cat));
    }

    private String application(long candidateId, long jobId) {
        return """
                {"candidateId":%d,"jobId":%d,"motivation":"Motivated","applicationDate":"2026-09-20"}
                """.formatted(candidateId, jobId);
    }

    // ---------- diagnostic: lists every path the real server exposes ----------

    @Test
    void printMappedPaths() {
        ResponseEntity<JsonNode> res = get("/v3/api-docs/0-all");
        System.out.println("STATUS = " + res.getStatusCode());
        if (res.getBody() != null && res.getBody().has("paths")) {
            res.getBody().get("paths").fieldNames()
                    .forEachRemaining(p -> System.out.println("PATH = " + p));
        } else {
            System.out.println("BODY = " + res.getBody());
        }
    }

    // ---------- candidat & job modules ----------

    @Test
    void candidateAndJobCrudStillWork() {
        long c = candidate("a@example.com");
        ResponseEntity<JsonNode> res = get("/api/candidates/" + c);
        expect(HttpStatus.OK, res, "GET /api/candidates/" + c);
        assertThat(res.getBody().at("/address/zipCode").asText()).isEqualTo("1001");

        long j = job("Java Dev", true);
        res = get("/api/jobs/" + j);
        expect(HttpStatus.OK, res, "GET /api/jobs/" + j);
        assertThat(res.getBody().at("/category/name").asText()).isEqualTo("Cat Java Dev");
    }

    // ---------- candidature module ----------

    @Test
    void applyToJobAndReadIt() {
        long c = candidate("a@example.com");
        long j = job("Java Dev", true);
        long id = create("/api/applications", application(c, j));

        ResponseEntity<JsonNode> res = get("/api/applications/" + id);
        expect(HttpStatus.OK, res, "GET /api/applications/" + id);
        JsonNode body = res.getBody();
        assertThat(body.get("motivation").asText()).isEqualTo("Motivated");
        assertThat(body.get("applicationDate").asText()).isEqualTo("2026-09-20");
        assertThat(body.at("/candidate/id").asLong()).isEqualTo(c);
        assertThat(body.at("/candidate/email").asText()).isEqualTo("a@example.com");
        assertThat(body.at("/job/id").asLong()).isEqualTo(j);
        assertThat(body.at("/job/category").asText()).isEqualTo("Cat Java Dev");
    }

    @Test
    void applicationDateDefaultsToToday() {
        long c = candidate("a@example.com");
        long j = job("Java Dev", true);

        ResponseEntity<JsonNode> res = post("/api/applications",
                "{\"candidateId\":%d,\"jobId\":%d}".formatted(c, j));

        expect(HttpStatus.CREATED, res, "POST /api/applications (no date)");
        assertThat(res.getBody().get("applicationDate").asText()).isEqualTo(LocalDate.now().toString());
    }

    @Test
    void cannotApplyTwiceOrToClosedJob() {
        long c = candidate("a@example.com");
        long open = job("Open", true);
        long closed = job("Closed", false);

        create("/api/applications", application(c, open));
        expect(HttpStatus.CONFLICT, post("/api/applications", application(c, open)),
                "POST duplicate application");
        expect(HttpStatus.CONFLICT, post("/api/applications", application(c, closed)),
                "POST application to closed job");
    }

    @Test
    void validationAndUnknownIds() {
        ResponseEntity<JsonNode> res = post("/api/applications", "{}");
        expect(HttpStatus.BAD_REQUEST, res, "POST /api/applications {}");
        assertThat(res.getBody().at("/errors/candidateId").isMissingNode()).isFalse();
        assertThat(res.getBody().at("/errors/jobId").isMissingNode()).isFalse();

        long j = job("Java Dev", true);
        expect(HttpStatus.NOT_FOUND, post("/api/applications", application(999, j)),
                "POST application with unknown candidate");
        expect(HttpStatus.NOT_FOUND, get("/api/applications/999"),
                "GET /api/applications/999");
    }

    @Test
    void filterByCandidateAndJob() {
        long c1 = candidate("a@example.com");
        long c2 = candidate("b@example.com");
        long j1 = job("Java Dev", true);
        long j2 = job("Angular Dev", true);
        create("/api/applications", application(c1, j1));
        create("/api/applications", application(c1, j2));
        create("/api/applications", application(c2, j1));

        assertThat(get("/api/applications").getBody().size()).isEqualTo(3);
        assertThat(get("/api/applications?candidateId=" + c1).getBody().size()).isEqualTo(2);
        assertThat(get("/api/applications?jobId=" + j1).getBody().size()).isEqualTo(2);
        assertThat(get("/api/candidates/" + c2 + "/applications").getBody().size()).isEqualTo(1);
        assertThat(get("/api/jobs/" + j2 + "/applications").getBody().size()).isEqualTo(1);
    }

    @Test
    void updateAndDeleteApplication() {
        long c = candidate("a@example.com");
        long j = job("Java Dev", true);
        long id = create("/api/applications", application(c, j));

        ResponseEntity<JsonNode> res = put("/api/applications/" + id,
                "{\"motivation\":\"New text\",\"applicationDate\":\"2026-09-21\"}");
        expect(HttpStatus.OK, res, "PUT /api/applications/" + id);
        assertThat(res.getBody().get("motivation").asText()).isEqualTo("New text");
        assertThat(res.getBody().get("applicationDate").asText()).isEqualTo("2026-09-21");

        expect(HttpStatus.NO_CONTENT, delete("/api/applications/" + id), "DELETE application");
        expect(HttpStatus.NOT_FOUND, get("/api/applications/" + id), "GET deleted application");
    }

    @Test
    void candidateOrJobWithApplicationsCannotBeDeleted() {
        long c = candidate("a@example.com");
        long j = job("Java Dev", true);
        long id = create("/api/applications", application(c, j));

        expect(HttpStatus.CONFLICT, delete("/api/candidates/" + c), "DELETE candidate with application");
        expect(HttpStatus.CONFLICT, delete("/api/jobs/" + j), "DELETE job with application");

        expect(HttpStatus.NO_CONTENT, delete("/api/applications/" + id), "DELETE application");
        expect(HttpStatus.NO_CONTENT, delete("/api/candidates/" + c), "DELETE candidate");
        expect(HttpStatus.NO_CONTENT, delete("/api/jobs/" + j), "DELETE job");
    }

    @Test
    void swaggerDocsExposeAllModules() {
        ResponseEntity<JsonNode> res = get("/v3/api-docs/0-all");
        expect(HttpStatus.OK, res, "GET /v3/api-docs/0-all");
        assertThat(res.getBody().at("/info/title").asText()).isEqualTo("AWD Recruitment API (monolith)");

        JsonNode paths = res.getBody().get("paths");
        assertThat(paths.has("/api/candidates")).as("paths = %s", paths).isTrue();
        assertThat(paths.has("/api/jobs")).as("paths = %s", paths).isTrue();
        assertThat(paths.has("/api/applications")).as("paths = %s", paths).isTrue();

        res = get("/v3/api-docs/3-candidature");
        expect(HttpStatus.OK, res, "GET /v3/api-docs/3-candidature");
        assertThat(res.getBody().get("paths").has("/api/applications/{id}")).isTrue();
    }
}