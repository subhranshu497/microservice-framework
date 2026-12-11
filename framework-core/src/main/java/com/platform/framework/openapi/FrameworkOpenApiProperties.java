package com.platform.framework.openapi;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "framework.openapi")
public class FrameworkOpenApiProperties {

    private String title = "Microservice API";
    private String version = "1.0.0";
    private String description = "Spring Boot Microservice built on framework-core";

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
