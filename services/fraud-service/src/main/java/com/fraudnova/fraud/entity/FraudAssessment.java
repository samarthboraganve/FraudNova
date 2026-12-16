package com.fraudnova.fraud.entity;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "fraud_assessments")
public class FraudAssessment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 40, unique = true)
    private String transactionId;

    @Column(name = "account_id", nullable = false, length = 40)
    private String accountId;

    @Column(name = "rule_score", nullable = false)
    private int ruleScore;

    /** null when the ML service was unavailable or disabled. */
    @Column(name = "ml_probability", precision = 5, scale = 4)
    private BigDecimal mlProbability;

    @Column(name = "ml_model_version", length = 30)
    private String mlModelVersion;

    @Column(name = "ml_available", nullable = false)
    private boolean mlAvailable;

    @Column(name = "final_score", nullable = false)
    private int finalScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", nullable = false, length = 10)
    private RiskCategory riskCategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Decision decision;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    /** The exact feature vector given to the ML model (JSON); lets explanations be reproduced later. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ml_features", columnDefinition = "json")
    private Map<String, Object> mlFeatures;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AssessmentRuleMatch> ruleMatches = new ArrayList<>();
}
