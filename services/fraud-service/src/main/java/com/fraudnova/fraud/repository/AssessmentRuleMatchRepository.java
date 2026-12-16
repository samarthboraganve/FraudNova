package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.AssessmentRuleMatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AssessmentRuleMatchRepository extends JpaRepository<AssessmentRuleMatch, Long> {

    @Query("select m.ruleCode, count(m) from AssessmentRuleMatch m group by m.ruleCode order by count(m) desc")
    List<Object[]> ruleHitCounts();
}
