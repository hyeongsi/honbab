package sihyeong.johbab.web;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:web_access;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop"})
class WebAccessHttpTest {
    @LocalServerPort int port;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    sihyeong.johbab.idempotency.IdempotencyAuditGuard guard;

    @Test void servesSpaWithoutOpeningApiOrMissingAssets() throws Exception {
        var client = HttpClient.newHttpClient();
        for (String path : new String[]{"/", "/matching", "/meal/123"}) {
            var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), path);
            assertTrue(response.body().contains("spa-test"));
        }
        var api = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1/me/appointments")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(api.statusCode() == 401 || api.statusCode() == 403);
        var missing = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/_expo/missing.js")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertNotEquals(200, missing.statusCode());
        var post = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/matching")).POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        assertNotEquals(200, post.statusCode());
    }
}
