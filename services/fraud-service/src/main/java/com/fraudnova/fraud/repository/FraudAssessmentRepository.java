package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.FraudAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface FraudAssessmentRepository extends JpaRepository<FraudAssessment, Long> {

    Optional<FraudAssessment> findByTransactionId(String transactionId);

    long countByRiskCategory(RiskCategory category);

    long countByDecision(Decision decision);

    @Query("select avg(a.finalScore) from FraudAssessment a")
    Double averageFinalScore();

    /** Rows: [date, total, highRisk]. Native SQL because DATE() grouping is simplest in plain MySQL. */
    @Query(value = "select date(detected_at) as d, count(*) as total, "
            + "sum(case when risk_category in ('HIGH','CRITICAL') then 1 else 0 end) as high "
            + "from fraud_assessments where detected_at >= :from group by date(detected_at) order by d", nativeQuery = true)
    List<Object[]> dailyCounts(@Param("from") Instant from);
}
