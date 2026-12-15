# Khushi: final contribution

The final allocation was updated after CA3. Khushi is responsible for these nine application files:

| File | Responsibility |
|---|---|
| AccountManager.java | Opt-in MySQL JDBC connection/configuration, CRUD, ResultSet mapping and database-first collection synchronization; defensive copies |
| BaseDetectionRule.java | Shared abstract rule state and getters |
| DataValidator.java | Account/metric validation, including finite numeric values |
| RapidActivityRule.java | More than 20 comments in ten minutes; 15 default points; inherits the shared base |
| TriggeredRuleFilter.java | Predicate selecting a triggered rule by name |
| RiskDistributionSummary.java | Counts, percentages and score statistics |
| TxtReportFormatter.java | Human-readable risk summary, rankings and evidence |
| RuleRegistry.java | Named rule registration and insertion-order catalog |
| RiskScoreFilter.java | Inclusive score-range predicates |

Assigned tests: AccountTest.java and DataValidatorTest.java. TestHarness is a shared responsibility. Files already present on main do not need duplicate changes merely to record allocation. Earlier GitHub commits record Khushi's detection-engine work; this final allocation is distinct from historical authorship.

## JDBC module setup

The commit includes database_setup.sql, a password-free db.properties.example, Connector/J in pom.xml and credential exclusions in .gitignore. Run the SQL script in Workbench, copy the example to ignored db.properties and enter credentials locally. Settings priority: -Ddb.* system properties, DB_* environment variables, file, defaults.

AccountManager() remains in-memory for compatibility. AccountManager(true) enables configured MySQL persistence; call loadAccountsFromDatabase() to load saved rows. The shared console/service's final JDBC wiring is a separate team integration change and is not included in this contribution commit. Existing main's UI therefore retains its earlier workflow.

JDBC SELECT uses executeQuery/ResultSet; INSERT/UPDATE/DELETE use executeUpdate and typed PreparedStatement placeholders. Successful SQL precedes collection changes. Each operation uses try-with-resources and a separate autocommit connection; no multi-statement transaction or connection pool is claimed.

## Validation

On 16 December 2026, the scoped branch passed **32 JUnit tests with zero failures, errors or skips**, and Maven package succeeded. AccountTest checks that non-finite metrics are rejected by the model/validator boundary, so it remains compatible with the team's model refinements. A separate live JDBC smoke check passed INSERT, SQL read, fresh-manager reload, UPDATE, DELETE, duplicate rejection and a defensive-copy boundary using a disposable test record. The complete local team version was tested separately (44 JUnit tests); that larger result is not presented as this scoped branch's test count.

These final reliability refinements were prepared with assistant help and should be understood before the viva. No password, compiled output, local cache or unrelated member's final source changes belongs in this commit.
