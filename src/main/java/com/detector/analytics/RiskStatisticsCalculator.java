package com.detector.analytics;

import com.detector.analysis.DetectionRule;
import com.detector.analysis.RuleExecutionAudit;
import com.detector.model.AnalysisResult;
import com.detector.model.RiskLevel;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Calculates aggregate statistical metrics from a collection of AnalysisResult objects.
 * Adheres strictly to the Single Responsibility Principle.
 */
public class RiskStatisticsCalculator {

    /**
     * Calculates a RiskDistributionSummary from analysis results.
     *
     * @param results collection of analysis results
     * @return calculated RiskDistributionSummary
     */
    public static RiskDistributionSummary calculateSummary(Collection<AnalysisResult> results) {
        if (results == null || results.isEmpty()) {
            return new RiskDistributionSummary(0, 0, 0, 0, 0.0, 0, 0);
        }

        int validCount = 0;
        int lowCount = 0;
        int medCount = 0;
        int highCount = 0;
        int totalScore = 0;
        int minScore = Integer.MAX_VALUE;
        int maxScore = Integer.MIN_VALUE;

        for (AnalysisResult r : results) {
            if (r == null) {
                continue;
            }
            validCount++;
            int score = r.getRiskScore();
            totalScore += score;
            minScore = Math.min(minScore, score);
            maxScore = Math.max(maxScore, score);

            RiskLevel level = r.getRiskLevel();
            if (level == RiskLevel.HIGH) {
                highCount++;
            } else if (level == RiskLevel.MEDIUM) {
                medCount++;
            } else {
                lowCount++;
            }
        }

        if (validCount == 0) {
            return new RiskDistributionSummary(0, 0, 0, 0, 0.0, 0, 0);
        }

        double avgScore = (double) totalScore / validCount;
        return new RiskDistributionSummary(validCount, lowCount, medCount, highCount, avgScore, minScore, maxScore);
    }

    /**
     * Computes per-rule trigger statistics across a batch of analysis results.
     *
     * @param results collection of analysis results
     * @param rules   active detection rules to evaluate
     * @return list of RuleExecutionAudit objects preserving rule order
     */
    public static List<RuleExecutionAudit> calculateRuleAudits(Collection<AnalysisResult> results,
                                                                 List<DetectionRule> rules) {
        List<RuleExecutionAudit> audits = new ArrayList<>();
        if (rules == null || rules.isEmpty()) {
            return audits;
        }

        for (DetectionRule rule : rules) {
            if (rule == null) {
                continue;
            }
            RuleExecutionAudit audit = new RuleExecutionAudit(rule.getRuleName());

            if (results != null) {
                for (AnalysisResult result : results) {
                    if (result == null) {
                        continue;
                    }
                    boolean triggered = false;
                    for (String triggeredName : result.getTriggeredRules()) {
                        if (triggeredName.equalsIgnoreCase(rule.getRuleName())) {
                            triggered = true;
                            break;
                        }
                    }
                    audit.recordEvaluation(triggered, rule.getRiskPoints());
                }
            }
            audits.add(audit);
        }

        return audits;
    }

    /**
     * Calculates the average number of detection rules triggered per analyzed account.
     *
     * @param results collection of analysis results
     * @return average triggered rules count (0.0 if empty)
     */
    public static double calculateAverageTriggeredRules(Collection<AnalysisResult> results) {
        if (results == null || results.isEmpty()) {
            return 0.0;
        }

        int validCount = 0;
        int totalRulesTriggered = 0;
        for (AnalysisResult r : results) {
            if (r == null) {
                continue;
            }
            validCount++;
            totalRulesTriggered += r.getTriggeredRules().size();
        }

        return validCount > 0 ? (double) totalRulesTriggered / validCount : 0.0;
    }

    /**
     * Finds the rule name with the highest number of triggers across rule audits.
     *
     * @param audits list of RuleExecutionAudit entries
     * @return name of the most frequently triggered rule, or "None" if no rules fired
     */
    public static String findMostTriggeredRule(List<RuleExecutionAudit> audits) {
        if (audits == null || audits.isEmpty()) {
            return "None";
        }

        RuleExecutionAudit topAudit = null;
        for (RuleExecutionAudit audit : audits) {
            if (audit != null && audit.getTriggerCount() > 0) {
                if (topAudit == null || audit.getTriggerCount() > topAudit.getTriggerCount()) {
                    topAudit = audit;
                }
            }
        }

        if (topAudit == null) {
            return "None";
        }
        return String.format("%s (%d times)", topAudit.getRuleName(), topAudit.getTriggerCount());
    }
}
