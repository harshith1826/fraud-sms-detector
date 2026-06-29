package com.fraudshield.service;

import com.fraudshield.dto.MlRequest;
import com.fraudshield.dto.MlResponse;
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

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
public class AiPredictionService {

    private final RestTemplate restTemplate;
    private final String mlAnalyseUrl;

    public AiPredictionService(RestTemplate restTemplate,
                                @Value("${fastapi.base-url}") String fastApiBaseUrl) {
        this.restTemplate = restTemplate;
        this.mlAnalyseUrl = fastApiBaseUrl + "/ml/analyse";
    }

    public MlResponse predict(String smsBody, String senderId, List<String> extractedUrls) {
        log.info("Calling FastAPI ML service at: {}", mlAnalyseUrl);

        String primaryUrl = (extractedUrls != null && !extractedUrls.isEmpty())
                ? extractedUrls.get(0)
                : "";

        MlRequest mlRequest = MlRequest.builder()
                .url(primaryUrl)
                .senderId(senderId)
                .smsBody(smsBody)
                .timestamp(Instant.now().getEpochSecond())
                .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<MlRequest> requestEntity = new HttpEntity<>(mlRequest, headers);

        try {
            ResponseEntity<MlResponse> responseEntity = restTemplate.postForEntity(
                    mlAnalyseUrl, requestEntity, MlResponse.class
            );

            MlResponse mlResponse = responseEntity.getBody();
            if (mlResponse == null) {
                throw new AiServiceException("Empty response received from ML service");
            }

            log.info("ML verdict: {}, confidence: {}, fraudScore: {}",
                    mlResponse.getVerdict(), mlResponse.getConfidence(), mlResponse.getFraudScore());

            return mlResponse;

        } catch (AiServiceException ex) {
            throw ex;
        } catch (RestClientException ex) {
            log.error("Failed to call ML service: {}", ex.getMessage());
            throw new AiServiceException("ML service is unavailable: " + ex.getMessage());
        }
    }
}