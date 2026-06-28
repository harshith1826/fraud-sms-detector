package com.fraudshield.model;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
@Document(collection = "sms_analysis")
public class SmsAnalysis {

    @Id
    private String id;

    @Field("message")
    private String message;

    @Field("sender")
    private String sender;

    @Field("prediction")
    private String prediction;

    @Field("confidence")
    private double confidence;

    @Field("riskScore")
    private int riskScore;

    @Field("threatLevel")
    private String threatLevel;

    @Field("reason")
    private String reason;

    @Field("containsUrl")
    private boolean containsUrl;

    @Field("extractedUrls")
    private List<String> extractedUrls;

    @Field("analyzedAt")
    private LocalDateTime analyzedAt;
}