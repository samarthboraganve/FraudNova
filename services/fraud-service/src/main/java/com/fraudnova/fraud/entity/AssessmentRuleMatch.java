package com.fraudnova.fraud.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "assessment_rule_matches")
public class AssessmentRuleMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private FraudAssessment assessment;

    @Column(name = "rule_id", nullable = false)
    private Long ruleId;

    /** Snapshot of the rule key, so history stays readable if the rule is renamed. */
    @Column(name = "rule_code", nullable = false, length = 60)
    private String ruleCode;

    @Column(name = "points_added", nullable = false)
    private int pointsAdded;

    @Column(nullable = false, length = 255)
    private String detail;
}
