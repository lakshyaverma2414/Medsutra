package com.medsutra.routeproxy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/route-proxy")
public class RouteProxyController {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();
    private final ObjectMapper mapper;

    public RouteProxyController(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping({"", "/route"})
    public ResponseEntity<Map<String, Object>> route(
            @RequestParam double fromLat,
            @RequestParam double fromLng,
            @RequestParam double toLat,
            @RequestParam double toLng) {
        if (fromLat < -90 || fromLat > 90 || toLat < -90 || toLat > 90
                || fromLng < -180 || fromLng > 180 || toLng < -180 || toLng > 180) {
            throw new IllegalArgumentException("Invalid coordinates");
        }

        String url = "https://router.project-osrm.org/route/v1/driving/"
                + fromLng + "," + fromLat + ";" + toLng + "," + toLat
                + "?overview=full&geometries=geojson";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                JsonNode parsed = mapper.readTree(res.body());
                if (parsed.has("routes") && parsed.get("routes").isArray() && !parsed.get("routes").isEmpty()) {
                    return ResponseEntity.ok()
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(Map.of("source", "osrm", "data", parsed));
                }
            }
        } catch (Exception ignored) {
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(buildFallbackRoute(fromLat, fromLng, toLat, toLng));
    }

    private Map<String, Object> buildFallbackRoute(double fromLat, double fromLng, double toLat, double toLng) {
        int steps = 20;
        List<List<Double>> coords = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            coords.add(List.of(
                    fromLng + (toLng - fromLng) * t,
                    fromLat + (toLat - fromLat) * t
            ));
        }
        double distanceMeters = haversineMeters(fromLat, fromLng, toLat, toLng);
        double durationSeconds = Math.max(60.0, distanceMeters / 11.1);

        Map<String, Object> route = new LinkedHashMap<>();
        route.put("distance", distanceMeters);
        route.put("duration", durationSeconds);
        route.put("geometry", Map.of("type", "LineString", "coordinates", coords));

        return Map.of(
                "source", "fallback",
                "data", Map.of("code", "Ok", "routes", List.of(route))
        );
    }

    private double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
