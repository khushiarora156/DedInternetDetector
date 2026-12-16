# Team Contribution & GitHub Collaboration Plan

This guide outlines a balanced division of responsibilities for a **team of four college students** collaborating on the **Dead Internet & Fake Engagement Detector** project.

---

## 1. Team Role Allocation

```
                              ┌────────────────────────────────────────┐
                              │  Dead Internet & Engagement Detector   │
                              └──────────────────┬─────────────────────┘
                                                 │
          ┌──────────────────────┬───────────────┴───────────────┬──────────────────────┐
          │                      │                               │                      │
┌─────────▼───────────┐ ┌────────▼────────────┐ ┌────────────────▼────────┐ ┌───────────▼───────────┐
│ Member 1: Model &   │ │ Member 2: Detection │ │ Member 3: Concurrency   │ │ Member 4: I/O, Reports│
│ In-Memory Storage   │ │ Engine & Heuristics │ │ & Application Service   │ │ & Interactive Console │
└─────────────────────┘ └─────────────────────┘ └─────────────────────────┘ └───────────────────────┘
```

---

### Member 1: Data Modeling & Account Management
- **Role**: Software Architect / Data Engineer
- **Assigned Files**:
  - `src/main/java/com/detector/model/SocialMediaAccount.java`
  - `src/main/java/com/detector/model/AccountActivity.java`
  - `src/main/java/com/detector/model/AnalysisResult.java`
  - `src/main/java/com/detector/model/RiskLevel.java`
  - `src/main/java/com/detector/manager/AccountManager.java`
  - `src/main/java/com/detector/validation/DataValidator.java`
  - `src/main/java/com/detector/validation/ValidationResult.java`
  - Unit tests: `AccountTest.java`, `AccountManagerTest.java`, `DataValidatorTest.java`
- **Key Concepts to Defend in Viva**:
  - Encapsulation, defensive copying, immutability of identifiers.
  - Why `AccountManager` combines `ArrayList` (ordered traversal), `HashMap` (O(1) search by ID), and `HashSet` (instant duplicate check).

---

### Member 2: Detection Rules & Heuristics Engine
- **Role**: Algorithm & Heuristics Engineer
- **Assigned Files**:
  - `src/main/java/com/detector/analysis/DetectionRule.java`
  - `src/main/java/com/detector/analysis/NewAccountRule.java`
  - `src/main/java/com/detector/analysis/RepetitiveCommentRule.java`
  - `src/main/java/com/detector/analysis/UnusualEngagementRule.java`
  - `src/main/java/com/detector/analysis/RapidActivityRule.java`
  - `src/main/java/com/detector/analysis/SuspiciousFollowRatioRule.java`
  - `src/main/java/com/detector/analysis/RiskScoreCalculator.java`
  - `src/main/java/com/detector/analysis/RiskAnalyzer.java`
  - Unit tests: `DetectionRulesTest.java`, `RiskScoreCalculatorTest.java`
- **Key Concepts to Defend in Viva**:
  - Implementation of the **Strategy Pattern** via the `DetectionRule` interface.
  - Polymorphism in `RiskAnalyzer.analyze()`.
  - Guardrails preventing false positives (e.g. minimum sample size for repetitive comments, newcomer protection for follow ratio).

---

### Member 3: Concurrency & Service Orchestration
- **Role**: Backend & Systems Engineer
- **Assigned Files**:
  - `src/main/java/com/detector/service/AnalysisService.java`
  - Maven configuration: `pom.xml`
  - Standalone verification: `src/test/java/com/detector/TestHarness.java`
  - Unit tests: `MultithreadingConsistencyTest.java`
- **Key Concepts to Defend in Viva**:
  - Java Concurrency framework (`ExecutorService`, `Callable`, `Future`, `Executors.newFixedThreadPool`).
  - Thread safety: why workers do not corrupt data (no shared mutable state).
  - Graceful thread pool termination (`shutdown()`, `awaitTermination()`, `shutdownNow()`).
  - Proving parallel and sequential execution produce 100% identical results.

---

### Member 4: File I/O, Reports & Console User Interface
- **Role**: Integration & UI/UX Engineer
- **Assigned Files**:
  - `src/main/java/com/detector/main/Main.java`
  - `src/main/java/com/detector/input/CSVReader.java`
  - `src/main/java/com/detector/input/ManualInput.java`
  - `src/main/java/com/detector/report/ReportGenerator.java`
  - Sample dataset: `data/accounts.csv`, `data/README.md`
  - Unit tests: `CSVReaderTest.java`, `ReportGeneratorTest.java`
- **Key Concepts to Defend in Viva**:
  - File handling via `BufferedReader`, `FileReader`, `PrintWriter`, and `FileWriter`.
  - Try-with-resources idiom ensuring streams close automatically.
  - Fault tolerance in CSV parsing (skipping malformed lines without crashing).
  - Clean separation of UI loops in `Main.java` from backend services.

---

## 2. Recommended Git Branching Strategy

To avoid merge conflicts on GitHub, use feature branching:

```
main (Production-ready / tagged releases)
  └── dev (Integration branch)
        ├── feature/model-and-manager (Member 1)
        ├── feature/detection-engine (Member 2)
        ├── feature/concurrency-service (Member 3)
        └── feature/io-and-console-ui (Member 4)
```

### GitHub Workflow Rules:
1. **Never commit directly to `main`**.
2. Branch off `dev`:
   ```bash
   git checkout -b feature/your-feature-name
   ```
3. Commit with semantic commit messages:
   ```bash
   git commit -m "feat(analysis): implement RepetitiveCommentRule with min sample guardrail"
   ```
4. Push and open a Pull Request (PR) against `dev`.
5. Require at least one peer code review before merging into `dev`.
6. Once all features are integrated on `dev` and tests pass, merge `dev` into `main`.
