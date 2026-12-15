package com.detector.manager;

import com.detector.model.AccountActivity;
import com.detector.model.SocialMediaAccount;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * Manages social media accounts in Java Collections (ArrayList, HashMap, HashSet)
 * and synchronizes CRUD operations with a MySQL 8.0 database via standard JDBC.
 *
 * Collections roles:
 * - ArrayList: Ordered storage and sequential iteration.
 * - HashMap: Fast O(1) lookup by accountId.
 * - HashSet: Duplicate accountId prevention.
 */
public class AccountManager {
    private static final String DEFAULT_DB_URL =
            "jdbc:mysql://localhost:3306/dead_internet_detector?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_DB_USER = "root";
    private static final String DEFAULT_DB_PASSWORD = "";
    private static final String DB_PROPERTIES_FILE = "db.properties";

    // Ordered storage for sequential listing and stable indexing
    private final List<SocialMediaAccount> accountList;

    // Fast O(1) key-value lookup by accountId
    private final Map<String, SocialMediaAccount> accountMap;

    // Set for uniqueness tracking and fast duplicate detection
    private final Set<String> registeredIds;

    // Optional MySQL JDBC configuration
    private boolean databaseEnabled;
    private String dbUrl;
    private String dbUser;
    private String dbPassword;
    private String lastDatabaseError;

    /**
     * Default constructor running in pure in-memory mode (no database required).
     */
    public AccountManager() {
        this.accountList = new ArrayList<>();
        this.accountMap = new HashMap<>();
        this.registeredIds = new HashSet<>();
        this.databaseEnabled = false;
        this.dbUrl = DEFAULT_DB_URL;
        this.dbUser = DEFAULT_DB_USER;
        this.dbPassword = DEFAULT_DB_PASSWORD;
        this.lastDatabaseError = null;
    }

    /**
     * Constructor allowing MySQL JDBC persistence to be enabled using configured credentials.
     *
     * @param databaseEnabled true to enable MySQL JDBC synchronization
     */
    public AccountManager(boolean databaseEnabled) {
        this();
        this.databaseEnabled = databaseEnabled;
        if (databaseEnabled) {
            loadDatabaseConfig();
        }
    }

    /**
     * Constructor with explicit MySQL JDBC connection details.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     database username
     * @param dbPassword database password
     */
    public AccountManager(String dbUrl, String dbUser, String dbPassword) {
        this();
        configureDatabase(dbUrl, dbUser, dbPassword);
    }

    /**
     * Loads MySQL connection settings from db.properties, environment variables,
     * or Java system properties without hardcoding real credentials in source code.
     */
    public synchronized void loadDatabaseConfig() {
        String url = DEFAULT_DB_URL;
        String user = DEFAULT_DB_USER;
        String password = DEFAULT_DB_PASSWORD;

        File propsFile = new File(DB_PROPERTIES_FILE);
        if (propsFile.exists() && propsFile.isFile()) {
            Properties props = new Properties();
            try (FileInputStream fis = new FileInputStream(propsFile)) {
                props.load(fis);
                url = props.getProperty("db.url", url).trim();
                user = props.getProperty("db.user", user).trim();
                password = props.getProperty("db.password", password);
            } catch (IOException e) {
                System.err.println("Warning: Could not read db.properties: " + e.getMessage());
            }
        }

        // Environment variables override file settings if set
        String envUrl = System.getenv("DB_URL");
        String envUser = System.getenv("DB_USER");
        String envPass = System.getenv("DB_PASSWORD");
        if (envUrl != null && !envUrl.trim().isEmpty()) {
            url = envUrl.trim();
        }
        if (envUser != null && !envUser.trim().isEmpty()) {
            user = envUser.trim();
        }
        if (envPass != null) {
            password = envPass;
        }

        // System properties (-Ddb.url=...) take highest priority
        String sysUrl = System.getProperty("db.url");
        String sysUser = System.getProperty("db.user");
        String sysPass = System.getProperty("db.password");
        if (sysUrl != null && !sysUrl.trim().isEmpty()) {
            url = sysUrl.trim();
        }
        if (sysUser != null && !sysUser.trim().isEmpty()) {
            user = sysUser.trim();
        }
        if (sysPass != null) {
            password = sysPass;
        }

        this.dbUrl = url;
        this.dbUser = user;
        this.dbPassword = password;
    }

    /**
     * Enables MySQL database synchronization with the provided JDBC settings.
     */
    public synchronized void configureDatabase(String dbUrl, String dbUser, String dbPassword) {
        this.dbUrl = (dbUrl != null && !dbUrl.trim().isEmpty()) ? dbUrl.trim() : DEFAULT_DB_URL;
        this.dbUser = (dbUser != null) ? dbUser.trim() : DEFAULT_DB_USER;
        this.dbPassword = (dbPassword != null) ? dbPassword : DEFAULT_DB_PASSWORD;
        this.databaseEnabled = true;
        this.lastDatabaseError = null;
    }

    public synchronized boolean isDatabaseEnabled() {
        return databaseEnabled;
    }

    public synchronized String getDbUrl() {
        return dbUrl;
    }

    public synchronized String getLastDatabaseError() {
        return lastDatabaseError;
    }

    /**
     * Opens a standard JDBC Connection to MySQL using DriverManager.
     *
     * @return active JDBC Connection
     * @throws SQLException if connecting to MySQL fails
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    /**
     * Tests whether the configured MySQL database can be reached.
     *
     * @return true if connection succeeds, false otherwise
     */
    public synchronized boolean testConnection() {
        if (!databaseEnabled) {
            return false;
        }
        try (Connection conn = getConnection()) {
            this.lastDatabaseError = null;
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            this.lastDatabaseError = e.getMessage();
            return false;
        }
    }

    /**
     * Loads all rows from MySQL into ArrayList, HashMap, and HashSet.
     * Existing collections are only replaced after the database query succeeds.
     *
     * @return number of accounts loaded into collections
     * @throws SQLException if reading from MySQL fails
     */
    public synchronized int loadAccountsFromDatabase() throws SQLException {
        if (!databaseEnabled) {
            return 0;
        }

        List<SocialMediaAccount> dbAccounts = fetchAllAccountsFromDatabase();
        accountList.clear();
        accountMap.clear();
        registeredIds.clear();

        int loadedCount = 0;
        for (SocialMediaAccount acc : dbAccounts) {
            String id = acc.getAccountId().trim();
            if (!registeredIds.contains(id)) {
                accountList.add(acc);
                accountMap.put(id, acc);
                registeredIds.add(id);
                loadedCount++;
            }
        }
        this.lastDatabaseError = null;
        return loadedCount;
    }

    /**
     * Fetches all account records directly from MySQL using PreparedStatement and ResultSet.
     *
     * @return list of accounts stored in the database
     * @throws SQLException if a database access error occurs
     */
    public synchronized List<SocialMediaAccount> fetchAllAccountsFromDatabase() throws SQLException {
        String sql = "SELECT account_id, username, followers, following, total_posts, account_age_days, "
                + "average_likes, average_comments, repeated_comments, total_comments_observed, comments_in_ten_minutes "
                + "FROM social_media_accounts ORDER BY account_id";

        List<SocialMediaAccount> results = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                results.add(mapResultSetToAccount(rs));
            }
        }
        return results;
    }

    /**
     * Searches for a single account directly in MySQL using account_id.
     *
     * @param accountId account ID to search
     * @return Optional containing the account if found in MySQL
     * @throws SQLException if a database error occurs
     */
    public synchronized Optional<SocialMediaAccount> searchAccountInDatabase(String accountId) throws SQLException {
        if (accountId == null || accountId.trim().isEmpty()) {
            return Optional.empty();
        }
        String sql = "SELECT account_id, username, followers, following, total_posts, account_age_days, "
                + "average_likes, average_comments, repeated_comments, total_comments_observed, comments_in_ten_minutes "
                + "FROM social_media_accounts WHERE account_id = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, accountId.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapResultSetToAccount(rs));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Adds an account to MySQL (if enabled) and to Java Collections.
     * Prevents duplicate account IDs and keeps collections unchanged if DB insert fails.
     *
     * @param account account to register
     * @return true if added successfully, false if null, duplicate, or DB insert failed
     */
    public synchronized boolean addAccount(SocialMediaAccount account) {
        if (account == null) {
            return false;
        }
        String rawId = account.getAccountId();
        if (rawId == null || rawId.trim().isEmpty()) {
            return false;
        }
        String id = rawId.trim();
        if (registeredIds.contains(id)) {
            return false; // Reject duplicate ID
        }

        if (databaseEnabled) {
            String sql = "INSERT INTO social_media_accounts "
                    + "(account_id, username, followers, following, total_posts, account_age_days, "
                    + "average_likes, average_comments, repeated_comments, total_comments_observed, comments_in_ten_minutes) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            AccountActivity act = (account.getActivity() != null) ? account.getActivity() : new AccountActivity();

            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, id);
                stmt.setString(2, account.getUsername());
                stmt.setInt(3, account.getFollowers());
                stmt.setInt(4, account.getFollowing());
                stmt.setInt(5, account.getTotalPosts());
                stmt.setInt(6, account.getAccountAgeDays());
                stmt.setDouble(7, act.getAverageLikes());
                stmt.setDouble(8, act.getAverageComments());
                stmt.setInt(9, act.getRepeatedComments());
                stmt.setInt(10, act.getTotalCommentsObserved());
                stmt.setInt(11, act.getCommentsInTenMinutes());

                int rowsInserted = stmt.executeUpdate();
                if (rowsInserted <= 0) {
                    this.lastDatabaseError = "Insert affected 0 rows.";
                    return false;
                }
                this.lastDatabaseError = null;
            } catch (SQLException e) {
                this.lastDatabaseError = e.getMessage();
                System.err.println("Database INSERT failed for '" + id + "': " + e.getMessage());
                return false; // Keep collections untouched on failure
            }
        }

        SocialMediaAccount stored = copyAccount(account);
        accountList.add(stored);
        accountMap.put(id, stored);
        registeredIds.add(id);
        return true;
    }

    /**
     * Updates an existing account in MySQL (if enabled) and in Java Collections.
     * Preserves list order and leaves collections unchanged if DB update fails.
     *
     * @param updatedAccount account object carrying an existing accountId and new details
     * @return true if updated, false if account is null, not found, or DB update failed
     */
    public synchronized boolean updateAccount(SocialMediaAccount updatedAccount) {
        if (updatedAccount == null || updatedAccount.getAccountId() == null) {
            return false;
        }
        String id = updatedAccount.getAccountId().trim();
        if (!registeredIds.contains(id)) {
            return false;
        }

        if (databaseEnabled) {
            String sql = "UPDATE social_media_accounts SET "
                    + "username = ?, followers = ?, following = ?, total_posts = ?, account_age_days = ?, "
                    + "average_likes = ?, average_comments = ?, repeated_comments = ?, "
                    + "total_comments_observed = ?, comments_in_ten_minutes = ? "
                    + "WHERE account_id = ?";
            AccountActivity act = (updatedAccount.getActivity() != null)
                    ? updatedAccount.getActivity()
                    : new AccountActivity();

            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, updatedAccount.getUsername());
                stmt.setInt(2, updatedAccount.getFollowers());
                stmt.setInt(3, updatedAccount.getFollowing());
                stmt.setInt(4, updatedAccount.getTotalPosts());
                stmt.setInt(5, updatedAccount.getAccountAgeDays());
                stmt.setDouble(6, act.getAverageLikes());
                stmt.setDouble(7, act.getAverageComments());
                stmt.setInt(8, act.getRepeatedComments());
                stmt.setInt(9, act.getTotalCommentsObserved());
                stmt.setInt(10, act.getCommentsInTenMinutes());
                stmt.setString(11, id);

                int rowsUpdated = stmt.executeUpdate();
                if (rowsUpdated <= 0) {
                    this.lastDatabaseError = "Account '" + id + "' not found in database.";
                    return false;
                }
                this.lastDatabaseError = null;
            } catch (SQLException e) {
                this.lastDatabaseError = e.getMessage();
                System.err.println("Database UPDATE failed for '" + id + "': " + e.getMessage());
                return false; // Keep collections untouched on failure
            }
        }

        // Replace entry in HashMap for O(1) lookup
        SocialMediaAccount stored = copyAccount(updatedAccount);
        accountMap.put(id, stored);

        // Replace entry at the same position in ArrayList
        for (int i = 0; i < accountList.size(); i++) {
            if (accountList.get(i).getAccountId().equals(id)) {
                accountList.set(i, stored);
                break;
            }
        }
        return true;
    }

    /**
     * Retrieves an unmodifiable view of all registered accounts from the ArrayList.
     *
     * @return List of all accounts
     */
    public synchronized List<SocialMediaAccount> getAllAccounts() {
        List<SocialMediaAccount> snapshot = new ArrayList<>();
        for (SocialMediaAccount account : accountList) {
            snapshot.add(copyAccount(account));
        }
        return Collections.unmodifiableList(snapshot);
    }

    /**
     * Finds an account by its unique identifier in O(1) time via HashMap.
     * If not in memory and database mode is active, falls back to querying MySQL.
     *
     * @param accountId unique account ID to locate
     * @return Optional containing the account if found, or empty Optional
     */
    public synchronized Optional<SocialMediaAccount> findAccountById(String accountId) {
        if (accountId == null || accountId.trim().isEmpty()) {
            return Optional.empty();
        }
        String trimmedId = accountId.trim();
        SocialMediaAccount inMemory = accountMap.get(trimmedId);
        if (inMemory != null) {
            return Optional.of(copyAccount(inMemory));
        }

        if (databaseEnabled) {
            try {
                Optional<SocialMediaAccount> fromDb = searchAccountInDatabase(trimmedId);
                if (fromDb.isPresent()) {
                    SocialMediaAccount found = fromDb.get();
                    if (!registeredIds.contains(trimmedId)) {
                        accountList.add(found);
                        accountMap.put(trimmedId, found);
                        registeredIds.add(trimmedId);
                    }
                    return Optional.of(copyAccount(found));
                }
            } catch (SQLException e) {
                this.lastDatabaseError = e.getMessage();
                System.err.println("Database SEARCH failed for '" + trimmedId + "': " + e.getMessage());
            }
        }
        return Optional.empty();
    }

    /**
     * Deletes an account from MySQL (if enabled) and from Java Collections.
     * Leaves collections unchanged if DB deletion fails.
     *
     * @param accountId ID of account to remove
     * @return true if removed, false if not found or DB delete failed
     */
    public synchronized boolean removeAccount(String accountId) {
        if (accountId == null || !registeredIds.contains(accountId.trim())) {
            return false;
        }
        String trimmedId = accountId.trim();

        if (databaseEnabled) {
            String sql = "DELETE FROM social_media_accounts WHERE account_id = ?";
            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, trimmedId);
                int rowsDeleted = stmt.executeUpdate();
                if (rowsDeleted <= 0) {
                    this.lastDatabaseError = "Account '" + trimmedId + "' not found in database.";
                    return false;
                }
                this.lastDatabaseError = null;
            } catch (SQLException e) {
                this.lastDatabaseError = e.getMessage();
                System.err.println("Database DELETE failed for '" + trimmedId + "': " + e.getMessage());
                return false; // Keep collections untouched on failure
            }
        }

        SocialMediaAccount removed = accountMap.remove(trimmedId);
        registeredIds.remove(trimmedId);
        accountList.remove(removed);
        return true;
    }

    /**
     * Checks if an account ID is already registered.
     *
     * @param accountId account ID to check
     * @return true if ID exists, false otherwise
     */
    public synchronized boolean accountExists(String accountId) {
        if (accountId == null) {
            return false;
        }
        return registeredIds.contains(accountId.trim());
    }

    /**
     * Returns the total count of registered accounts.
     *
     * @return count of accounts
     */
    public synchronized int getAccountCount() {
        return accountList.size();
    }

    /**
     * Clears all in-memory registered accounts (does not delete MySQL rows).
     */
    public synchronized void clear() {
        accountList.clear();
        accountMap.clear();
        registeredIds.clear();
    }

    private static SocialMediaAccount copyAccount(SocialMediaAccount account) {
        AccountActivity activity = account.getActivity();
        AccountActivity copy = new AccountActivity(activity.getAverageLikes(), activity.getAverageComments(),
                activity.getRepeatedComments(), activity.getTotalCommentsObserved(), activity.getCommentsInTenMinutes());
        return new SocialMediaAccount(account.getAccountId(), account.getUsername(), account.getFollowers(),
                account.getFollowing(), account.getTotalPosts(), account.getAccountAgeDays(), copy);
    }

    private SocialMediaAccount mapResultSetToAccount(ResultSet rs) throws SQLException {
        AccountActivity activity = new AccountActivity(
                rs.getDouble("average_likes"),
                rs.getDouble("average_comments"),
                rs.getInt("repeated_comments"),
                rs.getInt("total_comments_observed"),
                rs.getInt("comments_in_ten_minutes")
        );

        return new SocialMediaAccount(
                rs.getString("account_id"),
                rs.getString("username"),
                rs.getInt("followers"),
                rs.getInt("following"),
                rs.getInt("total_posts"),
                rs.getInt("account_age_days"),
                activity
        );
    }
}
