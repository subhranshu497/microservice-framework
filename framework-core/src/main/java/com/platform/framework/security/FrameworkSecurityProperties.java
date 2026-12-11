package com.platform.framework.security;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "framework.security")
public class FrameworkSecurityProperties {

    /**
     * Enables OAuth2 JWT enforcement. Can be disabled in local dev profile when no IdP is running.
     */
    private boolean enabled = true;

    /**
     * Additional Ant-style request paths permitted without authentication.
     */
    private List<String> publicPaths = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }
}
