package com.fraudshield.service;

import com.fraudshield.dto.SmsRequest;
import com.fraudshield.dto.SmsResponse;
import com.fraudshield.exception.ResourceNotFoundException;
import com.fraudshield.model.SmsAnalysis;
import com.fraudshield.repository.SmsAnalysisRepository;
import com.fraudshield.util.RiskCalculator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
public class SmsDetectionService {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SmsAnalysisRepository smsAnalysisRepository;
    private final AiPredictionService aiPredictionService;
    private final UrlScannerService urlScannerService;
    private final RiskCalculator riskCalculator;

    public SmsDetectionService(SmsAnalysisRepository smsAnalysisRepository,
                                AiPredictionService aiPredictionService,
                                UrlScannerService urlScannerService,
                                RiskCalculator riskCalculator) {
        this.smsAnalysisRepository = smsAnalysisRepository;
        this.aiPredictionService = aiPredictionService;
        this.urlScannerService = urlScannerService;
        this.riskCalculator = riskCalculator;
    }

    public SmsResponse analyze(SmsRequest request) {
        log.info("Starting SMS analysis for sender: {}", request.getSender());

        List<String> extractedUrls = urlScannerService.extractAndScan(request.getMessage());
        boolean containsUrl = !extractedUrls.isEmpty();

        int riskScore = riskCalculator.calculate(request.getMessage(), extractedUrls);
        String threatLevel = riskCalculator.determineThreatLevel(riskScore);
        log.info("Rule-based risk score: {}, Threat level: {}", riskScore, threatLevel);

        AiPredictionService.AiPredictionResult aiResult =
                aiPredictionService.predict(request.getMessage());
        log.info("AI result — prediction: {}, confidence: {}",
                aiResult.prediction(), aiResult.confidence());

        int combinedRiskScore = combineRiskScore(riskScore, aiResult);
        String finalThreatLevel = riskCalculator.determineThreatLevel(combinedRiskScore);

        LocalDateTime analyzedAt = LocalDateTime.now();

        SmsAnalysis smsAnalysis = SmsAnalysis.builder()
                .message(request.getMessage())
                .sender(request.getSender())
                .prediction(aiResult.prediction())
                .confidence(aiResult.confidence())
                .riskScore(combinedRiskScore)
                .threatLevel(finalThreatLevel)
                .reason(aiResult.reason())
                .containsUrl(containsUrl)
                .extractedUrls(extractedUrls)
                .analyzedAt(analyzedAt)
                .build();

        SmsAnalysis savedAnalysis = smsAnalysisRepository.save(smsAnalysis);
        log.info("SMS analysis saved with id: {}", savedAnalysis.getId());

        return SmsResponse.builder()
                .prediction(aiResult.prediction())
                .confidence(aiResult.confidence())
                .riskScore(combinedRiskScore)
                .threatLevel(finalThreatLevel)
                .reason(aiResult.reason())
                .analyzedAt(analyzedAt.format(FORMATTER))
                .build();
    }

    public List<SmsAnalysis> getHistory() {
        log.info("Fetching all SMS analysis records");
        return smsAnalysisRepository.findAllByOrderByAnalyzedAtDesc();
    }

    public SmsAnalysis getById(String id) {
        log.info("Fetching SMS analysis record with id: {}", id);
        return smsAnalysisRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SMS analysis record not found with id: " + id));
    }

    public void deleteById(String id) {
        log.info("Deleting SMS analysis record with id: {}", id);
        if (!smsAnalysisRepository.existsById(id)) {
            throw new ResourceNotFoundException(
                    "SMS analysis record not found with id: " + id);
        }
        smsAnalysisRepository.deleteById(id);
    }

    private int combineRiskScore(int ruleBasedScore, AiPredictionService.AiPredictionResult aiResult) {
        double aiWeightedScore = "SPAM".equalsIgnoreCase(aiResult.prediction())
                ? (aiResult.confidence() / 100.0) * 100
                : (1.0 - aiResult.confidence() / 100.0) * 100;

        int combined = (int) Math.round((ruleBasedScore * 0.4) + (aiWeightedScore * 0.6));
        return Math.min(combined, 100);
    }
}