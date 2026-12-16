package com.detector.service;

import com.detector.analysis.RuleExecutionAudit;
import com.detector.analytics.RiskDistributionSummary;
import com.detector.analytics.RiskStatisticsCalculator;
import com.detector.model.AccountActivity;
import com.detector.model.AnalysisResult;
import com.detector.model.SocialMediaAccount;
import com.detector.validation.ValidationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Multithreading Concurrency & Consistency Tests")
public class MultithreadingConsistencyTest {

    @Test
    @DisplayName("Parallel and sequential analysis must yield identical results for all accounts")
    void testSequentialVsParallelConsistency() {
        AnalysisService service = new AnalysisService();

        // Populate service with varied accounts
        service.registerAccount(new SocialMediaAccount("ACC_01", "normal1", 1000, 200, 50, 400,
                new AccountActivity(20, 2, 1, 20, 2)));
        service.registerAccount(new SocialMediaAccount("ACC_02", "bot_new", 50, 2500, 10, 12,
                new AccountActivity(2, 0.5, 18, 20, 28)));
        service.registerAccount(new SocialMediaAccount("ACC_03", "booster", 100, 300, 25, 200,
                new AccountActivity(80, 40, 2, 20, 3)));
        service.registerAccount(new SocialMediaAccount("ACC_04", "spammer", 300, 200, 40, 150,
                new AccountActivity(5, 1, 0, 30, 35)));
        service.registerAccount(new SocialMediaAccount("ACC_05", "normal2", 5000, 300, 120, 800,
                new AccountActivity(150, 20, 2, 40, 4)));

        // Run sequential
        List<AnalysisResult> seqResults = service.analyzeAllSequential();

        // Run parallel with 4 threads
        List<AnalysisResult> parResults = service.analyzeAllParallel(4);

        assertEquals(seqResults.size(), parResults.size(), "Both runs should analyze same number of accounts");

        // Map by account ID for direct item-by-item verification
        Map<String, AnalysisResult> seqMap = seqResults.stream()
                .collect(Collectors.toMap(AnalysisResult::getAccountId, r -> r));

        for (AnalysisResult par : parResults) {
            AnalysisResult seq = seqMap.get(par.getAccountId());
            assertNotNull(seq, "Account " + par.getAccountId() + " must exist in sequential results");

            assertEquals(seq.getRiskScore(), par.getRiskScore(),
                    "Risk score must match for " + par.getAccountId());
            assertEquals(seq.getRiskLevel(), par.getRiskLevel(),
                    "Risk level must match for " + par.getAccountId());
            assertEquals(seq.getTriggeredRules(), par.getTriggeredRules(),
                    "Triggered rules must match for " + par.getAccountId());
            assertEquals(seq.getExplanations(), par.getExplanations(),
                    "Explanations must match for " + par.getAccountId());
        }
    }

    @Test
    @DisplayName("Should clear stale cached analysis results when accounts are updated or deleted")
    void testAccountCrudClearsStaleResults() {
        AnalysisService service = new AnalysisService();
        SocialMediaAccount acc1 = new SocialMediaAccount("ACC_101", "user_one", 500, 100, 20, 200,
                new AccountActivity(10.0, 2.0, 1, 10, 2));
        SocialMediaAccount acc2 = new SocialMediaAccount("ACC_102", "bot_two", 10, 2000, 5, 5,
                new AccountActivity(20.0, 5.0, 18, 20, 30));

        assertTrue(service.registerAccount(acc1).isValid());
        assertTrue(service.registerAccount(acc2).isValid());
        service.analyzeAllSequential();
        assertTrue(service.getResultForAccount("ACC_101").isPresent());

        // Update ACC_101 and verify stale analysis cache is cleared
        SocialMediaAccount updatedAcc1 = new SocialMediaAccount("ACC_101", "user_one_edited", 900, 120, 40, 220,
                new AccountActivity(15.0, 3.0, 1, 10, 2));
        ValidationResult updateRes = service.updateAccount(updatedAcc1);
        assertTrue(updateRes.isValid());
        assertTrue(service.getResultForAccount("ACC_101").isEmpty());

        // Delete ACC_102
        assertTrue(service.deleteAccount("ACC_102"));
        assertFalse(service.deleteAccount("ACC_999"));
        assertEquals(1, service.getAccountCount());
    }

    @Test
    @DisplayName("Should calculate analysis statistics and per-rule execution audits")
    void testAnalysisStatisticsAndRuleAudits() {
        AnalysisService service = new AnalysisService();
        service.registerAccount(new SocialMediaAccount("ACC_01", "organic", 5000, 300, 100, 400,
                new AccountActivity(50.0, 5.0, 1, 20, 2)));
        service.registerAccount(new SocialMediaAccount("ACC_02", "bot_net", 20, 2000, 30, 10,
                new AccountActivity(20.0, 10.0, 19, 20, 35)));

        List<AnalysisResult> results = service.analyzeAllSequential();
        RiskDistributionSummary summary = RiskStatisticsCalculator.calculateSummary(results);
        List<RuleExecutionAudit> audits = RiskStatisticsCalculator.calculateRuleAudits(results, service.getActiveRules());

        assertEquals(2, summary.getTotalAccounts());
        assertEquals(1, summary.getHighRiskCount());
        assertEquals(1, summary.getLowRiskCount());
        assertEquals(50.0, summary.getSuspiciousPercentage(), 0.01);
        assertEquals(0, summary.getMinScore());
        assertEquals(80, summary.getMaxScore());
        assertEquals(40.0, summary.getAverageScore(), 0.01);

        assertEquals(5, audits.size());
        assertTrue(RiskStatisticsCalculator.calculateAverageTriggeredRules(results) > 0.0);
        assertNotEquals("None", RiskStatisticsCalculator.findMostTriggeredRule(audits));
    }
}
