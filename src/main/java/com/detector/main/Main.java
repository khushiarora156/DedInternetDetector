package com.detector.main;

import com.detector.analysis.DetectionRule;
import com.detector.analysis.RuleExecutionAudit;
import com.detector.analytics.RiskDistributionSummary;
import com.detector.analytics.RiskStatisticsCalculator;
import com.detector.input.CSVReader;
import com.detector.input.ManualInput;
import com.detector.model.AccountActivity;
import com.detector.model.AnalysisResult;
import com.detector.model.SocialMediaAccount;
import com.detector.report.ReportGenerator;
import com.detector.service.AnalysisService;
import com.detector.validation.ValidationResult;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Entry point and interactive console interface for the Dead Internet & Fake Engagement Detector.
 * Keeps business logic decoupled by delegating to AnalysisService, CSVReader, ManualInput, and ReportGenerator.
 */
public class Main {
    private static final String DEFAULT_CSV_PATH = "data/accounts.csv";

    private final AnalysisService analysisService;
    private final CSVReader csvReader;
    private final ManualInput manualInput;
    private final ReportGenerator reportGenerator;
    private final Scanner scanner;

    public Main() {
        this(true);
    }

    public Main(boolean databaseEnabled) {
        this.analysisService = new AnalysisService(databaseEnabled);
        this.csvReader = new CSVReader();
        this.scanner = new Scanner(System.in);
        this.manualInput = new ManualInput(scanner);
        this.reportGenerator = new ReportGenerator();
    }

    public static void main(String[] args) {
        Main app = new Main();
        app.run();
    }

    /**
     * Main application loop with automatic startup loading and safe resource cleanup.
     */
    public void run() {
        printBanner();
        loadSavedAccountsAtStartup();
        boolean running = true;

        try {
            while (running) {
                printMenu();
                System.out.print("Enter your choice (1-15): ");
                String input = readLineSafe();
                if (input == null) {
                    System.out.println("\n[*] Input stream closed. Exiting application.");
                    break;
                }

                System.out.println();
                switch (input) {
                    case "1":
                        handleAddAccountManually();
                        break;
                    case "2":
                        handleImportCsv();
                        break;
                    case "3":
                        handleViewAllAccounts();
                        break;
                    case "4":
                        handleSearchAccountById();
                        break;
                    case "5":
                        handleUpdateAccount();
                        break;
                    case "6":
                        handleDeleteAccount();
                        break;
                    case "7":
                        handleAnalyzeSequential();
                        break;
                    case "8":
                        handleAnalyzeParallel();
                        break;
                    case "9":
                        handleViewAnalysisStatistics();
                        break;
                    case "10":
                        handleViewRankedAccounts();
                        break;
                    case "11":
                        handleViewHighRiskAccounts();
                        break;
                    case "12":
                        handleGenerateCsvReport();
                        break;
                    case "13":
                        handleGenerateTxtReport();
                        break;
                    case "14":
                        handleViewDetectionRules();
                        break;
                    case "15":
                        running = false;
                        System.out.println("=================================================");
                        System.out.println("  Thank you for using Dead Internet Detector.   ");
                        System.out.println("  Stay vigilant against automated manipulation!  ");
                        System.out.println("=================================================");
                        break;
                    default:
                        System.out.println("[!] Invalid choice. Please enter a number between 1 and 15.");
                }

                if (running) {
                    System.out.println("\nPress [ENTER] to return to the menu...");
                    if (readLineSafe() == null) {
                        break;
                    }
                }
            }
        } finally {
            scanner.close();
        }
    }

    private String readLineSafe() {
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine().trim();
    }

    private void loadSavedAccountsAtStartup() {
        if (!analysisService.getAccountManager().isDatabaseEnabled()) {
            System.out.println("[*] Running in in-memory mode (database disabled).");
            return;
        }

        try {
            int loaded = analysisService.loadAccountsFromDatabase();
            System.out.printf("[✓] Connected to MySQL. Loaded %d account(s) into memory collections.%n", loaded);
            if (loaded == 0) {
                System.out.println("[*] Database table is currently empty. Use Option 2 to import CSV data or Option 1 to add an account.");
            }
        } catch (SQLException e) {
            System.out.printf("[!] Could not connect to MySQL database: %s%n", e.getMessage());
            System.out.println("[*] Make sure MySQL 8.0 is running, database_setup.sql was executed, and db.properties (or DB_USER/DB_PASSWORD) is configured.");
        }
    }

    private void printBanner() {
        System.out.println("============================================================");
        System.out.println("        DEAD INTERNET & FAKE ENGAGEMENT DETECTOR            ");
        System.out.println("   Auditing Social Media Accounts for Bot Activity Patterns ");
        System.out.println("============================================================");
    }

    private void printMenu() {
        System.out.println("\n========================================");
        System.out.println(" DEAD INTERNET & FAKE ENGAGEMENT DETECTOR");
        System.out.println("========================================");
        System.out.println(" 1. Add Account Manually");
        System.out.println(" 2. Import Accounts from CSV");
        System.out.println(" 3. View All Accounts");
        System.out.println(" 4. Search Account by ID");
        System.out.println(" 5. Update Account");
        System.out.println(" 6. Delete Account");
        System.out.println(" 7. Analyze All Accounts (Sequential)");
        System.out.println(" 8. Analyze Accounts in Parallel");
        System.out.println(" 9. View Analysis Statistics");
        System.out.println("10. View Ranked Accounts");
        System.out.println("11. View High-Risk Accounts");
        System.out.println("12. Generate CSV Report");
        System.out.println("13. Generate TXT Report");
        System.out.println("14. View Detection Rules");
        System.out.println("15. Exit");
        System.out.println("========================================");
    }

    // --- Menu Action Handlers ---

    private void handleAddAccountManually() {
        SocialMediaAccount account = manualInput.promptForAccount();
        if (account == null) {
            return;
        }

        ValidationResult result = analysisService.registerAccount(account);
        if (result.isValid()) {
            System.out.printf("[✓] Account '@%s' (ID: %s) successfully registered and saved!%n",
                    account.getUsername(), account.getAccountId());
        } else {
            System.out.printf("[!] Could not register account: %s%n", result.getFormattedErrors());
        }
    }

    private void handleImportCsv() {
        System.out.printf("Enter CSV file path [default: %s]: ", DEFAULT_CSV_PATH);
        String inputPath = readLineSafe();
        if (inputPath == null) {
            return;
        }
        if (inputPath.isEmpty()) {
            inputPath = DEFAULT_CSV_PATH;
        }

        File file = new File(inputPath);
        if (!file.exists() || file.isDirectory()) {
            System.out.printf("[!] Valid CSV file not found: %s%n", file.getAbsolutePath());
            return;
        }

        try {
            System.out.printf("[*] Reading accounts from '%s'...%n", file.getName());
            CSVReader.CSVImportResult importResult = csvReader.readAccountsFromCSV(file);

            int parsedCount = importResult.getSuccessCount();
            int registeredCount = analysisService.importAccounts(importResult.getAccounts());
            int skippedCount = parsedCount - registeredCount;

            System.out.println("\n---------------- CSV IMPORT SUMMARY ----------------");
            System.out.printf("  Lines Processed      : %d%n", importResult.getTotalLinesProcessed());
            System.out.printf("  Parsed Successfully  : %d%n", parsedCount);
            System.out.printf("  Registered (New)     : %d%n", registeredCount);
            System.out.printf("  Duplicates / Skipped : %d%n", skippedCount);
            System.out.printf("  Malformed / Failed   : %d%n", importResult.getFailureCount());

            String dbError = analysisService.getAccountManager().getLastDatabaseError();
            if (dbError != null && !dbError.isEmpty()) {
                System.out.printf("%n[!] Database Error During Import: %s%n", dbError);
            }

            if (importResult.hasErrors()) {
                System.out.println("\n[!] Parsing Issues Encountered:");
                for (String err : importResult.getErrorMessages()) {
                    System.out.println("    - " + err);
                }
            }
            System.out.println("----------------------------------------------------");

        } catch (IOException e) {
            System.out.printf("[!] Error importing CSV file: %s%n", e.getMessage());
        }
    }

    private void handleViewAllAccounts() {
        List<SocialMediaAccount> accounts = analysisService.getAccountManager().getAllAccounts();
        if (accounts.isEmpty()) {
            System.out.println("[*] No accounts are currently loaded. Import a CSV or add an account manually.");
            return;
        }

        System.out.println("==========================================================================================");
        System.out.printf("%-10s | %-16s | %-10s | %-10s | %-6s | %-6s | %s%n",
                "ACCOUNT ID", "USERNAME", "FOLLOWERS", "FOLLOWING", "POSTS", "AGE(d)", "ACTIVITY METRICS");
        System.out.println("==========================================================================================");

        for (SocialMediaAccount acc : accounts) {
            AccountActivity act = acc.getActivity();
            String actSummary = String.format("Likes:%.1f, Cmts:%.1f, Rep:%d/%d, Burst:%d",
                    act.getAverageLikes(), act.getAverageComments(),
                    act.getRepeatedComments(), act.getTotalCommentsObserved(),
                    act.getCommentsInTenMinutes());

            System.out.printf("%-10s | @%-15s | %,10d | %,10d | %,6d | %,6d | %s%n",
                    acc.getAccountId(), acc.getUsername(), acc.getFollowers(),
                    acc.getFollowing(), acc.getTotalPosts(), acc.getAccountAgeDays(), actSummary);
        }
        System.out.println("==========================================================================================");
        System.out.printf("Total registered accounts: %d%n", accounts.size());
    }

    private void handleSearchAccountById() {
        System.out.print("Enter Account ID to search: ");
        String searchId = readLineSafe();
        if (searchId == null || searchId.isEmpty()) {
            System.out.println("[!] Account ID cannot be blank.");
            return;
        }

        Optional<SocialMediaAccount> found = analysisService.getAccountManager().findAccountById(searchId);
        if (found.isEmpty()) {
            System.out.printf("[!] No account found with ID '%s'.%n", searchId);
            return;
        }

        SocialMediaAccount acc = found.get();
        System.out.println("\n================ ACCOUNT DETAILS ================");
        System.out.printf("  Account ID       : %s%n", acc.getAccountId());
        System.out.printf("  Username         : @%s%n", acc.getUsername());
        System.out.printf("  Followers        : %,d%n", acc.getFollowers());
        System.out.printf("  Following        : %,d%n", acc.getFollowing());
        System.out.printf("  Follow Ratio     : %.2fx%n", acc.getFollowRatio());
        System.out.printf("  Total Posts      : %,d%n", acc.getTotalPosts());
        System.out.printf("  Account Age      : %d days%n", acc.getAccountAgeDays());
        System.out.printf("  Engagement Rate  : %.2f%%%n", acc.getEngagementRate());
        System.out.println("---------------- Activity Data -----------------");
        AccountActivity act = acc.getActivity();
        System.out.printf("  Avg Likes/Post   : %.1f%n", act.getAverageLikes());
        System.out.printf("  Avg Comments/Post: %.1f%n", act.getAverageComments());
        System.out.printf("  Repeated Comments: %d / %d (%.1f%%)%n",
                act.getRepeatedComments(), act.getTotalCommentsObserved(), act.getRepetitiveCommentRatio() * 100.0);
        System.out.printf("  Burst 10m Comments: %d%n", act.getCommentsInTenMinutes());

        // Check if analysis result exists
        Optional<AnalysisResult> resultOpt = analysisService.getResultForAccount(acc.getAccountId());
        if (resultOpt.isPresent()) {
            AnalysisResult res = resultOpt.get();
            System.out.println("---------------- Analysis Status ---------------");
            System.out.printf("  Risk Score       : %d / 100%n", res.getRiskScore());
            System.out.printf("  Risk Level       : %s%n", res.getRiskLevel().getDescription());
            System.out.printf("  Triggered Rules  : %s%n", res.getTriggeredRules().isEmpty() ? "None" : String.join(", ", res.getTriggeredRules()));
            for (String expl : res.getExplanations()) {
                System.out.println("    * " + expl);
            }
        } else {
            System.out.println("---------------- Analysis Status ---------------");
            System.out.println("  (Account has not been analyzed yet. Run option 7 or 8).");
        }
        System.out.println("=================================================");
    }

    private void handleUpdateAccount() {
        if (analysisService.getAccountCount() == 0) {
            System.out.println("[!] No accounts available to update.");
            return;
        }

        System.out.print("Enter Account ID to update: ");
        String accountId = readLineSafe();
        if (accountId == null || accountId.isEmpty()) {
            System.out.println("[!] Account ID cannot be blank.");
            return;
        }

        Optional<SocialMediaAccount> found = analysisService.getAccountManager().findAccountById(accountId);
        if (found.isEmpty()) {
            System.out.printf("[!] No account found with ID '%s'.%n", accountId);
            return;
        }

        SocialMediaAccount updated = manualInput.promptForUpdatedAccount(found.get());
        if (updated == null) {
            return;
        }

        ValidationResult result = analysisService.updateAccount(updated);
        if (result.isValid()) {
            System.out.printf("[✓] Account '@%s' (ID: %s) successfully updated and saved!%n",
                    updated.getUsername(), updated.getAccountId());
        } else {
            System.out.printf("[!] Could not update account: %s%n", result.getFormattedErrors());
        }
    }

    private void handleDeleteAccount() {
        if (analysisService.getAccountCount() == 0) {
            System.out.println("[!] No accounts available to delete.");
            return;
        }

        System.out.print("Enter Account ID to delete: ");
        String accountId = readLineSafe();
        if (accountId == null || accountId.isEmpty()) {
            System.out.println("[!] Account ID cannot be blank.");
            return;
        }

        Optional<SocialMediaAccount> found = analysisService.getAccountManager().findAccountById(accountId);
        if (found.isEmpty()) {
            System.out.printf("[!] No account found with ID '%s'.%n", accountId);
            return;
        }

        SocialMediaAccount target = found.get();
        System.out.printf("Confirm deletion of '@%s' (ID: %s)? (y/n): ",
                target.getUsername(), target.getAccountId());
        String confirm = readLineSafe();
        if (confirm == null || (!confirm.equalsIgnoreCase("y") && !confirm.equalsIgnoreCase("yes"))) {
            System.out.println("[*] Deletion cancelled.");
            return;
        }

        boolean deleted = analysisService.deleteAccount(target.getAccountId());
        if (deleted) {
            System.out.printf("[✓] Account '@%s' (ID: %s) deleted from MySQL and memory.%n",
                    target.getUsername(), target.getAccountId());
        } else {
            String dbErr = analysisService.getAccountManager().getLastDatabaseError();
            if (dbErr != null && !dbErr.isEmpty()) {
                System.out.printf("[!] Could not delete account '%s' from MySQL: %s%n", target.getAccountId(), dbErr);
            } else {
                System.out.printf("[!] Could not delete account '%s'.%n", target.getAccountId());
            }
        }
    }

    private void handleAnalyzeSequential() {
        if (analysisService.getAccountCount() == 0) {
            System.out.println("[!] No accounts to analyze. Import CSV or add an account first.");
            return;
        }

        System.out.printf("[*] Running sequential (single-threaded) analysis on %d accounts...%n",
                analysisService.getAccountCount());
        List<AnalysisResult> results = analysisService.analyzeAllSequential();

        System.out.printf("[✓] Sequential analysis completed in %d ms!%n",
                analysisService.getLastAnalysisDurationMs());
        displayAnalysisSummary(results);
    }

    private void handleAnalyzeParallel() {
        if (analysisService.getAccountCount() == 0) {
            System.out.println("[!] No accounts to analyze. Import CSV or add an account first.");
            return;
        }

        int defaultThreads = Math.min(Runtime.getRuntime().availableProcessors(), analysisService.getAccountCount());
        System.out.printf("Enter number of worker threads [default: %d, available CPUs: %d]: ",
                defaultThreads, Runtime.getRuntime().availableProcessors());
        String threadInput = readLineSafe();
        if (threadInput == null) {
            return;
        }

        int threads = defaultThreads;
        if (!threadInput.isEmpty()) {
            try {
                threads = Integer.parseInt(threadInput);
                if (threads <= 0) threads = defaultThreads;
            } catch (NumberFormatException e) {
                System.out.println("[!] Invalid number; using default thread count.");
                threads = defaultThreads;
            }
        }

        System.out.printf("[*] Running parallel analysis with %d worker thread(s) on %d accounts...%n",
                threads, analysisService.getAccountCount());
        List<AnalysisResult> results = analysisService.analyzeAllParallel(threads);

        System.out.printf("[✓] Parallel analysis completed in %d ms using ExecutorService!%n",
                analysisService.getLastAnalysisDurationMs());
        displayAnalysisSummary(results);
    }

    private void displayAnalysisSummary(List<AnalysisResult> results) {
        RiskDistributionSummary summary = RiskStatisticsCalculator.calculateSummary(results);

        System.out.println("\n---------------- QUICK SUMMARY ----------------");
        System.out.printf("  Accounts Analyzed          : %d%n", summary.getTotalAccounts());
        System.out.printf("  HIGH RISK   (Score 60-100) : %d (%.1f%%)%n",
                summary.getHighRiskCount(), summary.getHighRiskPercentage());
        System.out.printf("  MEDIUM RISK (Score 30-59)  : %d (%.1f%%)%n",
                summary.getMediumRiskCount(), summary.getMediumRiskPercentage());
        System.out.printf("  LOW RISK    (Score 00-29)  : %d (%.1f%%)%n",
                summary.getLowRiskCount(), summary.getLowRiskPercentage());
        System.out.printf("  Average / Min / Max Score  : %.2f / %d / %d%n",
                summary.getAverageScore(), summary.getMinScore(), summary.getMaxScore());
        System.out.println("  (Use Option 9 for full statistics, Option 10 for ranked list, Option 11 for high-risk)");
        System.out.println("-----------------------------------------------");
    }

    private void handleViewAnalysisStatistics() {
        List<AnalysisResult> results = ensureAnalysisDone();
        if (results == null || results.isEmpty()) {
            return;
        }

        RiskDistributionSummary summary = RiskStatisticsCalculator.calculateSummary(results);
        List<RuleExecutionAudit> audits = RiskStatisticsCalculator.calculateRuleAudits(
                results, analysisService.getActiveRules());
        double avgRulesTriggered = RiskStatisticsCalculator.calculateAverageTriggeredRules(results);
        String topRule = RiskStatisticsCalculator.findMostTriggeredRule(audits);
        String mode = analysisService.wasLastAnalysisParallel() ? "Parallel (ExecutorService)" : "Sequential";

        System.out.println("================================================================================");
        System.out.println("                        ANALYSIS STATISTICS & AUDIT SUMMARY                     ");
        System.out.println("================================================================================");
        System.out.printf("  Execution Mode            : %s (%d ms)%n",
                mode, analysisService.getLastAnalysisDurationMs());
        System.out.printf("  Total Accounts Analyzed   : %d%n", summary.getTotalAccounts());
        System.out.printf("  High Risk   (60 - 100)    : %d (%.1f%%)%n",
                summary.getHighRiskCount(), summary.getHighRiskPercentage());
        System.out.printf("  Medium Risk (30 - 59)     : %d (%.1f%%)%n",
                summary.getMediumRiskCount(), summary.getMediumRiskPercentage());
        System.out.printf("  Low Risk    (00 - 29)     : %d (%.1f%%)%n",
                summary.getLowRiskCount(), summary.getLowRiskPercentage());
        System.out.printf("  Suspicious (Med + High)   : %d (%.1f%%)%n",
                summary.getSuspiciousCount(), summary.getSuspiciousPercentage());
        System.out.printf("  Average Risk Score        : %.2f / 100%n", summary.getAverageScore());
        System.out.printf("  Score Range (Min - Max)   : %d - %d%n", summary.getMinScore(), summary.getMaxScore());
        System.out.printf("  Avg Rules Triggered/Acct  : %.2f%n", avgRulesTriggered);
        System.out.printf("  Most Triggered Rule       : %s%n", topRule);
        System.out.println("--------------------------------------------------------------------------------");
        System.out.printf("%-26s | %-8s | %-10s | %-12s%n",
                "RULE NAME", "TRIGGERS", "RATE (%)", "TOTAL POINTS");
        System.out.println("--------------------------------------------------------------------------------");
        for (RuleExecutionAudit audit : audits) {
            System.out.printf("%-26s | %8d | %9.1f%% | %12d%n",
                    audit.getRuleName(),
                    audit.getTriggerCount(),
                    audit.getTriggerRate(),
                    audit.getTotalRiskPointsContributed());
        }
        System.out.println("================================================================================");
    }

    private void handleViewRankedAccounts() {
        List<AnalysisResult> results = ensureAnalysisDone();
        if (results == null || results.isEmpty()) return;

        System.out.println("==========================================================================================");
        System.out.printf("%-4s | %-12s | %-18s | %-6s | %-8s | %s%n",
                "RANK", "ACCOUNT ID", "USERNAME", "SCORE", "LEVEL", "RULES TRIGGERED");
        System.out.println("==========================================================================================");

        int rank = 1;
        for (AnalysisResult r : results) {
            String rules = r.getTriggeredRules().isEmpty() ? "None" : String.join(", ", r.getTriggeredRules());
            System.out.printf("%-4d | %-12s | @%-17s | %3d/100 | %-8s | %s%n",
                    rank++, r.getAccountId(), r.getUsername(), r.getRiskScore(), r.getRiskLevel().name(), rules);
        }
        System.out.println("==========================================================================================");
    }

    private void handleViewHighRiskAccounts() {
        List<AnalysisResult> results = ensureAnalysisDone();
        if (results == null || results.isEmpty()) return;

        List<AnalysisResult> highRisk = analysisService.getHighRiskAccounts();
        if (highRisk.isEmpty()) {
            System.out.println("[*] No accounts are currently flagged as HIGH RISK (score >= 60).");
            return;
        }

        System.out.println("================================================================================");
        System.out.printf("          HIGH-RISK ACCOUNTS DETECTED (%d ACCOUNT(S))%n", highRisk.size());
        System.out.println("================================================================================");

        for (AnalysisResult r : highRisk) {
            System.out.printf("Account: @%s (ID: %s)%n", r.getUsername(), r.getAccountId());
            System.out.printf("Risk Score: %d/100  |  Classification: %s%n", r.getRiskScore(), r.getRiskLevel().getDescription());
            System.out.println("Triggered Rules & Evidence:");
            for (int i = 0; i < r.getTriggeredRules().size(); i++) {
                String ruleName = r.getTriggeredRules().get(i);
                String explanation = (i < r.getExplanations().size()) ? r.getExplanations().get(i) : "";
                System.out.printf("  * [%s]: %s%n", ruleName, explanation);
            }
            System.out.println("--------------------------------------------------------------------------------");
        }
    }

    private void handleGenerateCsvReport() {
        List<AnalysisResult> results = ensureAnalysisDone();
        if (results == null || results.isEmpty()) return;

        try {
            File report = reportGenerator.generateCsvReport(results);
            System.out.printf("[✓] CSV Audit Report successfully generated at:%n    %s%n", report.getAbsolutePath());
        } catch (IOException e) {
            System.out.printf("[!] Error writing CSV report: %s%n", e.getMessage());
        }
    }

    private void handleGenerateTxtReport() {
        List<AnalysisResult> results = ensureAnalysisDone();
        if (results == null || results.isEmpty()) return;

        try {
            File report = reportGenerator.generateTxtReport(results);
            System.out.printf("[✓] TXT Audit Summary successfully generated at:%n    %s%n", report.getAbsolutePath());
        } catch (IOException e) {
            System.out.printf("[!] Error writing TXT report: %s%n", e.getMessage());
        }
    }

    private void handleViewDetectionRules() {
        List<DetectionRule> rules = analysisService.getActiveRules();
        System.out.println("================================================================================");
        System.out.println("               CONFIGURED DETECTION RULES & HEURISTICS                 ");
        System.out.println("================================================================================");
        System.out.printf("%-26s | %-7s | %s%n", "RULE NAME", "WEIGHT", "DESCRIPTION & LOGIC");
        System.out.println("--------------------------------------------------------------------------------");

        for (DetectionRule r : rules) {
            System.out.printf("%-26s | +%-5d | %s%n",
                    r.getRuleName(), r.getRiskPoints(), r.getGeneralDescription());
        }

        System.out.println("================================================================================");
        System.out.println("Scoring Bounds: 0 - 100 points maximum.");
        System.out.println("Risk Thresholds: 0-29: LOW  |  30-59: MEDIUM  |  60-100: HIGH");
        System.out.println("Ethical Principle: Scores are indicators to assist moderation, not absolute verdicts.");
        System.out.println("================================================================================");
    }

    private List<AnalysisResult> ensureAnalysisDone() {
        if (analysisService.getAccountCount() == 0) {
            System.out.println("[!] No accounts loaded. Please import CSV or add an account first.");
            return null;
        }

        List<AnalysisResult> results = analysisService.getLastAnalysisResults();
        if (results.isEmpty() || results.size() != analysisService.getAccountCount()) {
            System.out.println("[*] Running sequential analysis to refresh results...");
            return analysisService.analyzeAllSequential();
        }
        return results;
    }
}
