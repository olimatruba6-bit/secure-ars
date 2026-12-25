package jo.edu.aabu.ars;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Functional tests against the REAL Oracle database (no mocks). Prerequisites:
 *   1. db/01..03 scripts executed, 2. environment variable APP_USER_PASSWORD set.
 * The tests assume a freshly seeded database: re-run db/03_seed.sql before running them.
 * Lab passwords come from README.md (they are lab-only values, not production secrets).
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ArsFunctionalTest {
    static final String STUDENT_PW = "Stud#Lab2026";
    static final String LECTURER_PW = "Lect#Lab2026";
    static final String REGISTRAR_PW = "Regi#Lab2026";
    static final String AUDITOR_PW = "Audi#Lab2026";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    // ------------------------------------------------------------------ helpers
    private MockHttpSession login(String user, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    private int loginStatus(String user, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private String json(MockHttpSession s, String path) throws Exception {
        return mvc.perform(get(path).session(s)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private int getStatus(MockHttpSession s, String path) throws Exception {
        return mvc.perform(get(path).session(s)).andReturn().getResponse().getStatus();
    }

    private int postStatus(MockHttpSession s, String path, String body) throws Exception {
        return mvc.perform(post(path).session(s).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getStatus();
    }

    private long offeringWithStatus(MockHttpSession lecturer, String wanted) throws Exception {
        List<Map<String, Object>> offerings = JsonPath.read(json(lecturer, "/api/lecturer/offerings"), "$");
        return offerings.stream().filter(o -> wanted.equals(o.get("status")))
                .map(o -> ((Number) o.get("offeringId")).longValue()).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ FR01 login / logout / sessions
    @Test @Order(1)
    void F01_allFourRolesCanLogIn() throws Exception {
        for (String[] u : new String[][]{{"stu001", STUDENT_PW, "STUDENT"}, {"lec01", LECTURER_PW, "LECTURER"},
                {"reg01", REGISTRAR_PW, "REGISTRAR"}, {"aud01", AUDITOR_PW, "AUDITOR"}}) {
            MockHttpSession s = login(u[0], u[1]);
            String role = JsonPath.read(json(s, "/api/me"), "$.role");
            assertEquals(u[2], role);
        }
    }

    @Test @Order(2)
    void F02_wrongPasswordAndDisabledAccountAreRefusedWithTheSameAnswer() throws Exception {
        assertEquals(401, loginStatus("stu002", "wrong-password"));
        assertEquals(401, loginStatus("stu200", STUDENT_PW));      // stu200 is the seeded disabled account
        assertEquals(401, loginStatus("no.such.user", "whatever"));
    }

    @Test @Order(3)
    void F03_meRequiresLoginAndLogoutEndsTheSession() throws Exception {
        assertEquals(401, mvc.perform(get("/api/me")).andReturn().getResponse().getStatus());
        MockHttpSession s = login("stu003", STUDENT_PW);
        assertEquals(200, getStatus(s, "/api/me"));
        assertEquals(204, postStatus(s, "/api/auth/logout", "{}"));
        assertEquals(401, getStatus(s, "/api/me"));
    }

    @Test @Order(4)
    void F04_postWithoutCsrfTokenIsRefused() throws Exception {
        assertEquals(403, mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"stu001\",\"password\":\"" + STUDENT_PW + "\"}"))
                .andReturn().getResponse().getStatus());
    }

    // ------------------------------------------------------------------ FR02 student
    @Test @Order(5)
    void F05_studentSeesOnlyOwnPublishedGrades_andIdorIsRefused() throws Exception {
        MockHttpSession s = login("stu031", STUDENT_PW);      // stu031 is enrolled in section 31 (PUBLISHED)
        long myId = ((Number) JsonPath.read(json(s, "/api/me"), "$.studentId")).longValue();
        String grades = json(s, "/api/students/me/grades");
        List<String> statuses = JsonPath.read(grades, "$[*].status");
        assertTrue(!statuses.isEmpty(), "stu031 has at least one published grade");
        assertTrue(statuses.stream().allMatch("PUBLISHED"::equals), "only PUBLISHED grades are returned");
        assertEquals(200, getStatus(s, "/api/students/" + myId + "/grades"));
        assertEquals(403, getStatus(s, "/api/students/" + (myId + 1) + "/grades"));   // T2 (IDOR)
    }

    @Test @Order(6)
    void F06_studentCannotReachOtherRolesEndpoints() throws Exception {
        MockHttpSession s = login("stu001", STUDENT_PW);
        assertEquals(403, getStatus(s, "/api/registrar/students"));
        assertEquals(403, getStatus(s, "/api/auditor/events"));
        assertEquals(403, getStatus(s, "/api/lecturer/offerings"));
    }

    // ------------------------------------------------------------------ FR03 / FR04 lecturer
    @Test @Order(7)
    void F07_lecturerSeesOwnSectionsAndIsRefusedOtherLecturersSections() throws Exception {
        MockHttpSession lec06 = login("lec06", LECTURER_PW);
        MockHttpSession lec01 = login("lec01", LECTURER_PW);
        long mine = offeringWithStatus(lec06, "OPEN");
        assertEquals(200, getStatus(lec06, "/api/lecturer/offerings/" + mine + "/students"));
        assertEquals(403, getStatus(lec01, "/api/lecturer/offerings/" + mine + "/students"));      // T4 (read side)
        assertEquals(403, postStatus(lec01, "/api/lecturer/offerings/" + mine + "/grades",
                "{\"enrollmentId\":1,\"grade\":90}"));                                             // T4 (write side)
    }

    @Test @Order(8)
    void F08_lecturerEntersGradeOnlyWhileOpen() throws Exception {
        MockHttpSession lec06 = login("lec06", LECTURER_PW);
        long open = offeringWithStatus(lec06, "OPEN");
        long enrollmentId = ((Number) JsonPath.read(json(lec06, "/api/lecturer/offerings/" + open + "/students"),
                "$[0].enrollmentId")).longValue();
        assertEquals(204, postStatus(lec06, "/api/lecturer/offerings/" + open + "/grades",
                "{\"enrollmentId\":" + enrollmentId + ",\"grade\":88.5}"));
        assertEquals(400, postStatus(lec06, "/api/lecturer/offerings/" + open + "/grades",
                "{\"enrollmentId\":" + enrollmentId + ",\"grade\":101}"));                         // out of range

        long submitted = offeringWithStatus(lec06, "SUBMITTED");
        long closedEnrollment = ((Number) JsonPath.read(
                json(lec06, "/api/lecturer/offerings/" + submitted + "/students"), "$[0].enrollmentId")).longValue();
        assertEquals(409, postStatus(lec06, "/api/lecturer/offerings/" + submitted + "/grades",
                "{\"enrollmentId\":" + closedEnrollment + ",\"grade\":50}"));
    }

    // ------------------------------------------------------------------ FR05 / FR06 registrar workflow
    @Test @Order(9)
    void F09_registrarSearchSortAndInputProtection() throws Exception {
        MockHttpSession reg = login("reg01", REGISTRAR_PW);
        assertEquals(200, getStatus(reg, "/api/registrar/students?q=a&sort=name&dir=desc&size=5"));
        assertEquals(400, mvc.perform(get("/api/registrar/students").session(reg)
                .param("sort", "full_name; DROP TABLE students")).andReturn().getResponse().getStatus());
        assertEquals(400, getStatus(reg, "/api/registrar/students?dir=sideways"));
    }

    @Test @Order(10)
    void F10_gradeChangeNeedsASecondRegistrar_andIsLogged() throws Exception {
        MockHttpSession reg1 = login("reg01", REGISTRAR_PW);
        MockHttpSession reg2 = login("reg02", REGISTRAR_PW);
        MockHttpSession lec06 = login("lec06", LECTURER_PW);
        long submitted = offeringWithStatus(lec06, "SUBMITTED");
        long enrollmentId = ((Number) JsonPath.read(
                json(lec06, "/api/lecturer/offerings/" + submitted + "/students"), "$[0].enrollmentId")).longValue();
        double current = ((Number) JsonPath.read(
                json(lec06, "/api/lecturer/offerings/" + submitted + "/students"), "$[0].grade")).doubleValue();
        double proposed = current >= 99 ? current - 1 : current + 1;

        assertEquals(201, postStatus(reg1, "/api/registrar/grade-changes",
                "{\"enrollmentId\":" + enrollmentId + ",\"proposedGrade\":" + proposed
                        + ",\"reason\":\"Re-marked exam paper\"}"));
        int requestId = ((Number) JsonPath.read(json(reg1, "/api/registrar/grade-changes?status=PENDING"),
                "$[0].requestId")).intValue();

        assertEquals(403, postStatus(reg1, "/api/registrar/grade-changes/" + requestId + "/approve", "{}")); // self-approval
        assertEquals(204, postStatus(reg2, "/api/registrar/grade-changes/" + requestId + "/approve", "{}"));

        MockHttpSession aud = login("aud01", AUDITOR_PW);
        String audit = json(aud, "/api/auditor/grade-audit?size=5");
        assertEquals("reg02", JsonPath.read(audit, "$.items[0].actor"));                                     // T9: real actor
        assertEquals((double) proposed, ((Number) JsonPath.read(audit, "$.items[0].newGrade")).doubleValue());
    }

    // ------------------------------------------------------------------ FR07 auditor
    @Test @Order(11)
    void F11_auditorReadsLogsButCannotWriteOrReadAcademicData() throws Exception {
        MockHttpSession aud = login("aud01", AUDITOR_PW);
        assertEquals(200, getStatus(aud, "/api/auditor/events"));
        assertEquals(403, postStatus(aud, "/api/lecturer/offerings/1/grades", "{\"enrollmentId\":1,\"grade\":100}")); // T6
        assertEquals(403, getStatus(aud, "/api/registrar/students"));
        MockHttpSession reg = login("reg01", REGISTRAR_PW);
        assertEquals(403, getStatus(reg, "/api/auditor/events"));                                            // T5
    }

    @Test @Order(12)
    void F12_registrarCanDisableAnAccount_andTheOpenSessionEnds() throws Exception {
        MockHttpSession student = login("stu010", STUDENT_PW);
        MockHttpSession reg = login("reg01", REGISTRAR_PW);
        List<Map<String, Object>> found = JsonPath.read(json(reg, "/api/registrar/users?q=stu010"), "$.items");
        long userId = ((Number) found.get(0).get("userId")).longValue();
        assertEquals(204, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/registrar/users/" + userId + "/active").session(reg).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andReturn().getResponse().getStatus());
        assertEquals(401, getStatus(student, "/api/me"));
        assertEquals(401, loginStatus("stu010", STUDENT_PW));
        // restore so the test can be re-run
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .patch("/api/registrar/users/" + userId + "/active").session(reg).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\":true}")).andExpect(status().isNoContent());
    }

    // ------------------------------------------------------------------ M3: database-level checks (T2, T3)
    @Test @Order(13)
    void T3_appUserCannotReadBaseTables() {
        DataAccessException e = assertThrows(DataAccessException.class,
                () -> jdbc.queryForObject("SELECT COUNT(*) FROM ars_owner.students", Integer.class));
        String m = String.valueOf(e.getMostSpecificCause().getMessage());
        assertTrue(m.contains("ORA-00942") || m.contains("ORA-01031"), "expected ORA-00942 or ORA-01031 but got: " + m);
    }

    @Test @Order(14)
    void T2_vpdReturnsNoRowsWithoutIdentity() {
        // no logged-in user in this thread => no identity in the Oracle session => VPD returns nothing
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM v_enrollments", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM v_students", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM v_security_events", Integer.class));
    }
}
