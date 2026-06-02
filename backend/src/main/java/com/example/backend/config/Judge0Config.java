package com.example.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
@ConfigurationProperties(prefix = "judge0")
public class Judge0Config {
    private List<String> baseUrls = new ArrayList<>(List.of("http://localhost:2358"));
    private String submitPath = "/submissions?base64_encoded=true&wait=false";
    private String resultPath = "/submissions/{token}?base64_encoded=true&fields=stdout,stderr,status_id,time,memory,compile_output";
    private String apiToken = "";

    @Deprecated
    public String getBaseUrl() {
        return baseUrls.isEmpty() ? "http://localhost:2358" : baseUrls.get(0);
    }

    @Deprecated
    public void setBaseUrl(String baseUrl) {
        if (baseUrl != null && !baseUrl.isBlank()) {
            if (this.baseUrls.isEmpty()) {
                this.baseUrls = new ArrayList<>();
            }
            this.baseUrls.add(0, baseUrl.trim());
        }
    }

    public List<String> getBaseUrls() {
        return baseUrls;
    }

    public void setBaseUrls(List<String> baseUrls) {
        if (baseUrls != null) {
            this.baseUrls = new ArrayList<>(baseUrls);
        }
    }

    public String getSubmitPath() {
        return submitPath;
    }

    public void setSubmitPath(String submitPath) {
        this.submitPath = submitPath;
    }

    public String getResultPath() {
        return resultPath;
    }

    public void setResultPath(String resultPath) {
        this.resultPath = resultPath;
    }

    public String getApiToken() {
        return apiToken;
    }

    public void setApiToken(String apiToken) {
        this.apiToken = apiToken;
    }
}
