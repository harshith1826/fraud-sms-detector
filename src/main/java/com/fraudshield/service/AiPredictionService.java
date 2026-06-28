package com.fraudshield.service;

import com.fraudshield.exception.AiServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class AiPredictionService {

    private final RestTemplate restTemplate;
    private final String fastApiBaseUrl;

    public AiPredictionService(RestTemplate restTemplate,
                                @Value("${fastapi.base-url}") String fastApiBaseUrl) {
        this.restTemplate = restTemplate;
        this.fastApiBaseUrl = fastApiBaseUrl;
    }

    public AiPredictionResult predict(String message) {
        String endpoint = fastApiBaseUrl + "/predict";
        log.info("Calling FastAPI AI service at: {}", endpoint);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, String> requestBody = new HashMap<>();
        requestBody.put("message", message);

        HttpEntity<Map<String, String>> requestEntity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<Map<String, Object>> responseEntity = restTemplate.postForEntity(
                    endpoint, requestEntity, (Class<Map<String, Object>>) (Class<?>) Map.class
            );

            Map<String, Object> responseBody = responseEntity.getBody();
            if (responseBody == null) {
                throw new AiServiceException("Empty response received from AI service");
            }

            String prediction = String.valueOf(responseBody.getOrDefault("prediction", "UNKNOWN"));
            double confidence = parseDouble(responseBody.getOrDefault("confidence", 0.0));
            String reason = String.valueOf(responseBody.getOrDefault("reason", "No reason provided"));

            log.info("AI prediction: {}, confidence: {}", prediction, confidence);
            return new AiPredictionResult(prediction, confidence, reason);

        } catch (RestClientException ex) {
            log.error("Failed to call AI service: {}", ex.getMessage());
            throw new AiServiceException("AI service is unavailable: " + ex.getMessage());
        }
    }

    private double parseDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0.0;
        }
    }

    public record AiPredictionResult(String prediction, double confidence, String reason) {}
}