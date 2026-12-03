package com.lantransfer.lan_transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DashboardRoutesTests {
    @LocalServerPort int port;

    @Test
    void dashboardAndAssetsAreServed() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        var dashboard = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/dashboard")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        var stylesheet = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/css/dashboard.css")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertEquals(200, dashboard.statusCode());
        assertTrue(dashboard.body().contains("LAN Transfer"));
        assertEquals(200, stylesheet.statusCode());
    }
}
