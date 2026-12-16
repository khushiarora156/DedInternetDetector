package com.detector.input;

import com.detector.model.AccountActivity;
import com.detector.model.SocialMediaAccount;
import com.detector.validation.DataValidator;
import com.detector.validation.ValidationResult;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Reads, parses, validates, and writes social media account datasets using CSV files.
 * Robustly handles missing lines, invalid formats, and skips header rows without crashing.
 */
public class CSVReader {
    public static final int EXPECTED_COLUMN_COUNT = 11;
    public static final String ACCOUNT_CSV_HEADER =
            "accountId,username,followers,following,totalPosts,accountAgeDays,"
            + "averageLikes,averageComments,repeatedComments,totalCommentsObserved,commentsInTenMinutes";

    private final CsvLineParser lineParser;
    private final AccountDataMapper dataMapper;

    public CSVReader() {
        this(new CsvLineParser(), new AccountDataMapper());
    }

    public CSVReader(CsvLineParser lineParser, AccountDataMapper dataMapper) {
        this.lineParser = (lineParser != null) ? lineParser : new CsvLineParser();
        this.dataMapper = (dataMapper != null) ? dataMapper : new AccountDataMapper();
    }

    /**
     * Data transfer object reporting the outcome of a CSV import operation.
     */
    public static class CSVImportResult {
        private final List<SocialMediaAccount> accounts;
        private final List<String> errorMessages;
        private final int totalLinesProcessed;

        public CSVImportResult(List<SocialMediaAccount> accounts, List<String> errorMessages, int totalLinesProcessed) {
            this.accounts = accounts;
            this.errorMessages = errorMessages;
            this.totalLinesProcessed = totalLinesProcessed;
        }

        public List<SocialMediaAccount> getAccounts() {
            return Collections.unmodifiableList(accounts);
        }

        public List<String> getErrorMessages() {
            return Collections.unmodifiableList(errorMessages);
        }

        public int getTotalLinesProcessed() {
            return totalLinesProcessed;
        }

        public int getSuccessCount() {
            return accounts.size();
        }

        public int getFailureCount() {
            return errorMessages.size();
        }

        public boolean hasErrors() {
            return !errorMessages.isEmpty();
        }
    }

    /**
     * Reads a CSV file and converts valid rows into SocialMediaAccount objects.
     *
     * @param csvFile file to read
     * @return CSVImportResult containing loaded accounts and line error reports
     * @throws IOException if file cannot be found or read
     */
    public CSVImportResult readAccountsFromCSV(File csvFile) throws IOException {
        if (csvFile == null || !csvFile.exists()) {
            throw new IOException("CSV file not found: " + (csvFile != null ? csvFile.getPath() : "null"));
        }
        if (csvFile.isDirectory()) {
            throw new IOException("Expected a CSV file, but found a directory: " + csvFile.getPath());
        }

        List<SocialMediaAccount> validAccounts = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int lineNumber = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(csvFile), StandardCharsets.UTF_8))) {
            String line;
            boolean isHeader = true;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();

                // Skip empty lines or comment lines starting with #
                if (lineParser.isIgnorable(trimmed)) {
                    continue;
                }

                // Skip header row
                if (isHeader) {
                    isHeader = false;
                    // If first row looks like header, skip it
                    if (lineParser.isHeader(trimmed)) {
                        continue;
                    }
                }

                try {
                    SocialMediaAccount account = parseCsvRow(trimmed, lineNumber);
                    ValidationResult validation = DataValidator.validateAccount(account);

                    if (validation.isValid()) {
                        validAccounts.add(account);
                    } else {
                        errors.add(String.format("Line %d: Validation failed - %s",
                                lineNumber, validation.getFormattedErrors()));
                    }
                } catch (IllegalArgumentException e) {
                    errors.add(String.format("Line %d: Parse error - %s", lineNumber, e.getMessage()));
                }
            }
        }

        return new CSVImportResult(validAccounts, errors, lineNumber);
    }

    /**
     * Writes a list of SocialMediaAccount objects to a CSV file using UTF-8 encoding.
     * Creates parent directories automatically if they do not exist.
     *
     * @param accounts list of accounts to persist
     * @param csvFile  destination CSV file
     * @throws IOException if the file cannot be written
     */
    public void writeAccountsToCSV(List<SocialMediaAccount> accounts, File csvFile) throws IOException {
        if (csvFile == null) {
            throw new IOException("Target CSV file cannot be null.");
        }
        if (csvFile.isDirectory()) {
            throw new IOException("Target CSV path is a directory: " + csvFile.getPath());
        }

        File parentDir = csvFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            if (!parentDir.mkdirs() && !parentDir.exists()) {
                throw new IOException("Could not create parent directory: " + parentDir.getPath());
            }
        }

        try (PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(csvFile), StandardCharsets.UTF_8))) {
            writer.println(ACCOUNT_CSV_HEADER);

            if (accounts != null) {
                for (SocialMediaAccount acc : accounts) {
                    if (acc == null) {
                        continue;
                    }
                    AccountActivity act = acc.getActivity() != null ? acc.getActivity() : new AccountActivity();
                    writer.printf(Locale.US, "%s,%s,%d,%d,%d,%d,%s,%s,%d,%d,%d%n",
                            acc.getAccountId(),
                            acc.getUsername(),
                            acc.getFollowers(),
                            acc.getFollowing(),
                            acc.getTotalPosts(),
                            acc.getAccountAgeDays(),
                            Double.toString(act.getAverageLikes()),
                            Double.toString(act.getAverageComments()),
                            act.getRepeatedComments(),
                            act.getTotalCommentsObserved(),
                            act.getCommentsInTenMinutes());
                }
            }
            writer.flush();
        }
    }

    /**
     * Parses a single CSV line into a SocialMediaAccount object.
     */
    private SocialMediaAccount parseCsvRow(String line, int lineNumber) {
        String[] tokens = lineParser.parseLine(line, lineNumber);
        return dataMapper.mapTokens(tokens);
    }
}
