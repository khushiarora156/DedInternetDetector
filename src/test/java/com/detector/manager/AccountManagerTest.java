package com.detector.manager;

import com.detector.model.AccountActivity;
import com.detector.model.SocialMediaAccount;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AccountManager Collections & Indexing Unit Tests")
public class AccountManagerTest {

    private AccountManager manager;
    private SocialMediaAccount acc1;
    private SocialMediaAccount acc2;

    @BeforeEach
    void setUp() {
        manager = new AccountManager();
        AccountActivity act = new AccountActivity(10, 2, 0, 5, 1);
        acc1 = new SocialMediaAccount("ACC_001", "alice", 500, 100, 50, 200, act);
        acc2 = new SocialMediaAccount("ACC_002", "bob", 800, 200, 75, 300, act);
    }

    @Test
    @DisplayName("Should successfully add accounts and increment count")
    void testAddAccountSuccess() {
        assertTrue(manager.addAccount(acc1));
        assertTrue(manager.addAccount(acc2));
        assertEquals(2, manager.getAccountCount());
        assertTrue(manager.accountExists("ACC_001"));
        assertTrue(manager.accountExists("ACC_002"));
    }

    @Test
    @DisplayName("Should reject duplicate account IDs")
    void testPreventDuplicateAccountIds() {
        assertTrue(manager.addAccount(acc1));
        assertEquals(1, manager.getAccountCount());

        // Attempt to insert another account with the same ID
        SocialMediaAccount duplicate = new SocialMediaAccount("ACC_001", "imposter", 10, 20, 5, 2, new AccountActivity());
        assertFalse(manager.addAccount(duplicate));
        assertEquals(1, manager.getAccountCount());
        assertEquals("alice", manager.findAccountById("ACC_001").get().getUsername());
    }

    @Test
    @DisplayName("Should retrieve account by ID in O(1) via HashMap")
    void testFindAccountById() {
        manager.addAccount(acc1);
        manager.addAccount(acc2);

        Optional<SocialMediaAccount> found = manager.findAccountById("ACC_002");
        assertTrue(found.isPresent());
        assertEquals("bob", found.get().getUsername());

        Optional<SocialMediaAccount> missing = manager.findAccountById("ACC_999");
        assertTrue(missing.isEmpty());
    }

    @Test
    @DisplayName("Should remove account correctly and update all collections")
    void testRemoveAccount() {
        manager.addAccount(acc1);
        manager.addAccount(acc2);

        assertTrue(manager.removeAccount("ACC_001"));
        assertEquals(1, manager.getAccountCount());
        assertFalse(manager.accountExists("ACC_001"));
        assertTrue(manager.findAccountById("ACC_001").isEmpty());
        assertFalse(manager.removeAccount("ACC_001")); // Subsequent removal fails
    }

    @Test
    @DisplayName("Should return unmodifiable list from getAllAccounts")
    void testGetAllAccountsUnmodifiable() {
        manager.addAccount(acc1);
        assertThrows(UnsupportedOperationException.class, () -> manager.getAllAccounts().clear());
    }

    @Test
    @DisplayName("Should update existing account in place while preserving list order")
    void testUpdateAccountSuccess() {
        manager.addAccount(acc1);
        manager.addAccount(acc2);

        AccountActivity updatedActivity = new AccountActivity(120.0, 25.0, 1, 10, 2);
        SocialMediaAccount updatedAcc1 = new SocialMediaAccount("ACC_001", "alice_updated", 1500, 120, 80, 250, updatedActivity);

        assertTrue(manager.updateAccount(updatedAcc1));
        assertEquals(2, manager.getAccountCount());

        Optional<SocialMediaAccount> found = manager.findAccountById("ACC_001");
        assertTrue(found.isPresent());
        assertEquals("alice_updated", found.get().getUsername());
        assertEquals(1500, found.get().getFollowers());
        assertEquals("ACC_001", manager.getAllAccounts().get(0).getAccountId());
        assertEquals("alice_updated", manager.getAllAccounts().get(0).getUsername());
    }

    @Test
    @DisplayName("Should reject update for missing or null account")
    void testUpdateAccountMissingOrNull() {
        manager.addAccount(acc1);

        SocialMediaAccount unknown = new SocialMediaAccount("ACC_999", "ghost", 10, 10, 1, 5, new AccountActivity());
        assertFalse(manager.updateAccount(unknown));
        assertFalse(manager.updateAccount(null));
    }

    @Test
    @DisplayName("Should clear all collections when clear is called")
    void testClearAccounts() {
        manager.addAccount(acc1);
        manager.addAccount(acc2);
        manager.clear();

        assertEquals(0, manager.getAccountCount());
        assertFalse(manager.accountExists("ACC_001"));
        assertTrue(manager.getAllAccounts().isEmpty());
    }

    @Test
    @DisplayName("Should leave collections consistent when database operations fail")
    void testDatabaseFailureHandling() {
        // Add an account in memory first, then point to an unreachable MySQL port
        assertTrue(manager.addAccount(acc1));
        manager.configureDatabase(
                "jdbc:mysql://localhost:3399/dead_internet_detector?connectTimeout=500",
                "bad_user",
                "bad_pass"
        );

        assertFalse(manager.testConnection());
        assertNotNull(manager.getLastDatabaseError());
        assertThrows(SQLException.class, () -> manager.loadAccountsFromDatabase());

        // Failed insert must NOT add acc2 to collections
        assertFalse(manager.addAccount(acc2));
        assertEquals(1, manager.getAccountCount());
        assertFalse(manager.accountExists("ACC_002"));

        // Failed update must NOT overwrite acc1 in collections
        SocialMediaAccount editedAcc1 = new SocialMediaAccount("ACC_001", "should_not_apply", 9999, 10, 1, 5, new AccountActivity());
        assertFalse(manager.updateAccount(editedAcc1));
        assertEquals("alice", manager.findAccountById("ACC_001").get().getUsername());

        // Failed delete must NOT remove acc1 from collections
        assertFalse(manager.removeAccount("ACC_001"));
        assertTrue(manager.accountExists("ACC_001"));
        assertEquals(1, manager.getAccountCount());
    }

    @Test
    @DisplayName("MySQL JDBC Integration: connection, CRUD, duplicate prevention, and collection loading")
    void testMySqlJdbcCrudLifecycle() throws SQLException {
        AccountManager dbManager = new AccountManager(true);
        Assumptions.assumeTrue(dbManager.testConnection(),
                "Skipping live MySQL integration test because MySQL server or Connector/J is unavailable.");

        String testId = "TEST_JDBC_01";
        // Ensure clean state before test
        dbManager.loadAccountsFromDatabase();
        if (dbManager.accountExists(testId)) {
            dbManager.removeAccount(testId);
        }

        try {
            // 1. Insert account into MySQL + collections
            AccountActivity act = new AccountActivity(45.5, 8.5, 2, 15, 4);
            SocialMediaAccount newAccount = new SocialMediaAccount(testId, "jdbc_user", 1200, 300, 50, 180, act);
            assertTrue(dbManager.addAccount(newAccount));
            assertTrue(dbManager.accountExists(testId));

            // 2. Duplicate prevention
            SocialMediaAccount duplicate = new SocialMediaAccount(testId, "dup_user", 10, 10, 1, 1, act);
            assertFalse(dbManager.addAccount(duplicate));

            // 3. Direct SQL retrieval
            Optional<SocialMediaAccount> searched = dbManager.searchAccountInDatabase(testId);
            assertTrue(searched.isPresent());
            assertEquals("jdbc_user", searched.get().getUsername());

            // 4. Load database records into fresh collections
            AccountManager reloadedManager = new AccountManager(true);
            int loadedCount = reloadedManager.loadAccountsFromDatabase();
            assertTrue(loadedCount >= 1);
            assertTrue(reloadedManager.findAccountById(testId).isPresent());

            // 5. Update account in MySQL + collections
            SocialMediaAccount updated = new SocialMediaAccount(testId, "jdbc_updated", 2500, 350, 75, 200, act);
            assertTrue(reloadedManager.updateAccount(updated));
            Optional<SocialMediaAccount> afterUpdate = reloadedManager.searchAccountInDatabase(testId);
            assertTrue(afterUpdate.isPresent());
            assertEquals("jdbc_updated", afterUpdate.get().getUsername());
            assertEquals(2500, afterUpdate.get().getFollowers());

            // 6. Delete account from MySQL + collections
            assertTrue(reloadedManager.removeAccount(testId));
            assertFalse(reloadedManager.accountExists(testId));
            assertTrue(reloadedManager.searchAccountInDatabase(testId).isEmpty());
        } finally {
            // Clean up test record if still present
            dbManager.loadAccountsFromDatabase();
            if (dbManager.accountExists(testId)) {
                dbManager.removeAccount(testId);
            }
        }
    }
}
