package com.example.demo.controller;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Basic service information. Also answers on "/" so platform probes and browsers get a response. */
@RestController
public class InfoController {

    public record InfoResponse(String name, String version, List<String> profiles, String status) {
    }

    private final String appName;
    private final String appVersion;
    private final Environment environment;

    public InfoController(
            @Value("${app.name}") String appName,
            @Value("${app.version}") String appVersion,
            Environment environment) {
        this.appName = appName;
        this.appVersion = appVersion;
        this.environment = environment;
    }

    @GetMapping({"/", "/api/info"})
    public InfoResponse info() {
        List<String> profiles = Arrays.asList(environment.getActiveProfiles());
        return new InfoResponse(appName, appVersion, profiles.isEmpty() ? List.of("default") : profiles, "UP");
    }
}
