package jo.edu.aabu.ars;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * T8 (limited injection test of the SECURE application): classic payloads sent to every search/filter parameter
 * must be treated as plain text: HTTP 200, no rows, no SQL error, and the data is still intact afterwards.
 * (This replaces a sqlmap scan, which is optional in the specification.)
 */
@SpringBootTest
@AutoConfigureMockMvc
class ArsInjectionTest {
    static final String[] PAYLOADS = {
        "' OR '1'='1",
        "'; DROP TABLE students; --",
        "' UNION SELECT user_id, username, password_hash, NULL, NULL FROM app_users --",
        "%' AND 1=1 --",
        "\" OR \"\"=\"",
        "x'||(SELECT 'a' FROM dual)||'",
    };

    @Autowired MockMvc mvc;

    private MockHttpSession login(String user, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    @Test
    void T8_injectionPayloadsAreTreatedAsPlainText() throws Exception {
        MockHttpSession reg = login("reg01", "Regi#Lab2026");
        MockHttpSession aud = login("aud01", "Audi#Lab2026");
        for (String p : PAYLOADS) {
            mvc.perform(get("/api/registrar/students").session(reg).param("q", p))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
            mvc.perform(get("/api/registrar/courses").session(reg).param("q", p))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
            mvc.perform(get("/api/registrar/users").session(reg).param("q", p))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
            mvc.perform(get("/api/auditor/events").session(aud).param("actor", p))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
            // dynamic ORDER BY: anything outside the allow-list is refused
            assertEquals(400, mvc.perform(get("/api/registrar/students").session(reg).param("sort", p))
                    .andReturn().getResponse().getStatus());
        }
        // the tables are still there and still full
        mvc.perform(get("/api/registrar/students").session(reg).param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total", greaterThanOrEqualTo(200)));
    }
}
