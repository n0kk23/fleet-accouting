package ru.x5.practice.fleet.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public final class HealthTest {

    @Autowired
    private TestRestTemplate client;

    @Test
    public void healthAnswersAndSeesTheDatabase() {
        var response = client.getForEntity("/health", HealthController.Health.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());

        var body = response.getBody();
        assertNotNull(body);
        assertEquals("ok", body.status());
        assertEquals(
                Set.of("vehicles", "drivers", "fuel_norms", "waybills", "fuel_records", "maintenance"),
                body.records().keySet()
        );
    }
}
