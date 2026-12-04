# WealthSei - AI collaboration log (Stage 2)

Working log for Section 5 of the Stage 2 report ("AI tools and collaboration log"). Kept as notes during development and condensed into the report at the end. No API keys or credentials belong in this file.

## 1. How the work is divided

This project is developed as a human-AI collaboration. I direct the work, make the design and scope decisions, run and check everything on my own machine, and own the repository. The AI assistant drafts code, tests and explanations in response to my instructions, and helps diagnose problems.

| What I do | What the AI assistant does |
|---|---|
| Chose the project, its features and its stack | Proposes designs and drafts the Stage 1 report text and diagrams from my requirements |
| Decides what to build next and how much (for example: finish one piece at a time, no week-by-week plan; defer buying the API key) | Drafts the classes and unit tests for the piece I ask for, following the Stage 1 design |
| Reads the output, asks for changes and questions design choices | Explains the code and the trade-offs when asked; revises on request |
| Installs the tools, runs `mvn test` with real JUnit, reports the results and errors | Diagnoses errors from the logs and output I paste, and proposes fixes |
| Reviews, commits and pushes to GitHub; keeps the key out of the repository | Checks drafts in its own sandbox (strict compile, a stand-in test runner) before handing them over |
| Reports the AI usage honestly in this log and the report | Keeps the entries in this log up to date |

## 2. Tools used

| Tool / platform | Model | Used for | Token / money cost |
|---|---|---|---|
| Claude (chat with code tools) | Claude Sonnet 5.5 (`claude-sonnet-5-5`) | AI-assisted development in Stage 2: project setup, domain classes, unit tests, build and editor debugging, report drafting. Earlier (Stage 1): design report, UML diagrams, use cases. | Whole of Stage 2 (Oct 20 to Nov 9, one session): **321,126,431 tokens** (49,951 plain input, 1,665,363 output, 311,583,766 cache-read, 7,827,351 cache-write), about **$78.51 API-equivalent**. (Checkpoint on Oct 20 ~22:50 was about $5.27.) |
| Claude API inside WealthSei (runtime) | `claude-haiku-5-5`, `claude-sonnet-5-5` | The app's own LLM calls. Haiku: F02 category for an unknown merchant, F04 recurring review. Sonnet, through the tool-using agent: F08 to F13 (and the explanations in F05, F06, F07). | Token counts per call are in `llm.log` (`aicalls` in the CLI). Anthropic Console (Nov 9, 6:51 PM UTC): Sonnet 338,620 input + 23,459 output tokens, Haiku 47,702 input + 9,702 output tokens, 419,483 tokens in total, **$1.00** spend this month (the dashboard does not split cost by model). The CLI log also records 15 further calls made during the final checks later that day. |
| VS Code + Java extension | n/a | Editing, running tests | Free |

Notes on cost: the figure is a computed API price, not necessarily what was billed (it depends on the plan used). Stage 1 usage happened before the last conversation summary and is not included.

## 3. Log entries

### 2026-10-20 - Project skeleton and first domain classes
- **My direction:** build in small finished pieces, no week-by-week schedule; keep API keys out of Git as the assignment requires; buy the API key later.
- **AI contribution:** drafted the Maven setup, a Java `.gitignore`, `.env.example`, and `Money`, `Category`, `Transaction` with unit tests.
- **Defect found by tests:** `Money.ZERO` was created before the rounding constant was initialised, so the class crashed on load (14 of 17 tests failed in the AI's check). Fixed by reordering the declarations.
- **My verification:** ran `mvn test` on my machine with real JUnit 5: 17 tests passing. I committed and pushed.

### 2026-10-20 - Environment setup problems
- **Problem:** Maven was not installed. Homebrew started compiling about 45 packages from source (Intel Mac on a new macOS), which would have taken hours. SDKMAN failed because macOS ships Bash 3.2.
- **How we solved it:** I ran the commands and pasted the output; the AI diagnosed it. I chose to stop the Homebrew build; we switched to downloading the JDK 17 and Maven archives into `~/tools`.
- **Problem:** VS Code showed 80 false errors ("record" not recognised, lambdas "only at source level 1.8"). The Java engine crashed on Java 17 (it needs 21), and the project was imported as "J2SE-1.5".
- **Fix:** I installed JDK 21 for the editor engine and edited my VS Code settings; the AI traced the "J2SE-1.5" library to the missing `maven.compiler.source` / `target` properties, and I applied them to `pom.xml`. All problems cleared.
- **Lesson:** the command-line build (`mvn test`) and the editor are separate; trust Maven for correctness.

### 2026-10-27 - Domain batch 2: planning inputs and budget model
- **My direction:** continue with the next piece; commit each part separately; skip per-class cost details in the report and keep one row per tool.
- **AI contribution:** drafted `Frequency`, `IncomeSource`, `FixedBill`, `PlannedExpense`, `FinancialPlan`, `BudgetLine`, `BudgetLimits`, `Budget`, `BudgetLineStatus`, `BudgetStatus`, `AlertType`, `AlertSeverity`, `Alert` and 5 test classes.
- **Design decisions discussed and recorded (to list in "changes from Stage 1"):**
  - `Frequency` gained `BIWEEKLY` (pay is often every two weeks).
  - `BudgetLineStatus` includes its `category` so it can be matched to a budget line.
  - `ratio` and `totalSpent` are derived by methods, not stored.
  - Alert levels follow the Stage 1 rule: 80% or more is WARNING, over 100% is OVER. Exactly 100% stays WARNING (limit reached, not exceeded).
  - Payment dates are computed from the first date, so a Jan 31 bill falls on Feb 28 then Mar 31.
- **My verification:** ran `mvn test` with real JUnit 5: 51 tests passing. I committed in separate pieces and pushed.

### 2026-10-27 - F01 Import transactions (CSV) and the first part of F02
- **My direction:** move on to the first working feature; I did not object to writing a small CSV reader instead of using Apache Commons CSV (the AI's sandbox cannot download Maven libraries, so code using it could not be tested before handing over).
- **AI contribution:** drafted `CsvParser`, `CsvRecord`, `RowParsing`, `BankCsvAdapter` with `SignedAmountCsvAdapter` and `DebitCreditCsvAdapter`, `CsvImporter`, `TransactionRepository` with an in-memory version, `TransactionService`, `CategorizationStrategy`, `KeywordRuleStrategy`, `Categorizer`, the records `ImportResult`, `ParseResult`, `TxFilter`, the `Categories` list, and 60 tests.
- **Design decisions to list in "changes from Stage 1":**
  - Own small `CsvParser` class instead of Apache Commons CSV; it plays the "adaptee" role in the Adapter pattern.
  - `CsvImporter` keeps a list of adapter factories instead of a list of `Class` objects.
  - `findById` returns an `Optional`.
  - Duplicate detection matches by count, so two real identical purchases in one file are both kept, but re-importing a file adds nothing.
  - An amount like `12,50` is rejected rather than guessed, to avoid silently misreading a European-style number.
  - Known limitation: some credit-card exports show purchases as positive numbers; those would be read as income.
- **Defect found while building:** the strict compiler flagged missing `serialVersionUID` fields on the new exception classes; fixed before handing over.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9).

### 2026-10-27 - F03 Budget limits, tracking and alerts
- **My direction:** continue straight into the next feature so the app has something runnable; real `mvn test` after F01 passed with 111 tests, which I reported back before this started.
- **AI contribution:** drafted `BudgetRepository` (with an in-memory version), `BudgetCalculator`, `BudgetService`, `AlertMonitor` and `AlertListener` (Observer pattern), `ValidationException`, and 27 tests, following the Stage 1 design for Fig 3.2.
- **Design decisions to list in "changes from Stage 1":**
  - `BudgetRepository.find` returns an `Optional`.
  - `AlertMonitor` only raises a budget alert when the level for a category gets worse (nothing to WARNING, WARNING to OVER), so the same alert is not repeated on every refresh; dropping back under 80% resets it.
  - A listener that throws is skipped so it cannot stop the other listeners.
  - `BudgetCalculator` counts only expenses dated in the month; income (including refunds marked as income) is ignored, and spending in categories with no limit is not shown.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9).

### 2026-11-02 - Plan service and facade (rest of F03)
- **My direction:** keep moving forward one piece at a time; the user-facing CLI comes next.
- **AI contribution:** drafted `PlanRepository` with an in-memory version, `PlanService` (balance, safety buffer, income, fixed bills, planned expenses), `WealthSeiFacade` (Facade pattern: one entry point for the GUI and CLI that refreshes budget alerts after an import or a category correction), `affectedMonths` on `ImportResult`, and 14 tests.
- **Design decisions to list in "changes from Stage 1":**
  - `ImportResult` carries the months touched by an import so the facade refreshes only those budgets.
  - `PlanService` starts from a zero balance dated today when no plan is saved yet; a balance date in the future is rejected.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9).

### 2026-11-02 - F02 learned rules and undo (Command pattern)
- **My direction:** finish F02 properly: a correction should teach the app and be reversible. I questioned why F03 was pushed before F02 was finished, and the AI explained which classes are shared and which are not.
- **AI contribution:** drafted `LearnedRuleRepository` (in-memory version), `LearnedRuleStrategy`, the `Command` interface, `CommandHistory` (undo/redo), `CorrectCategoryCommand`, `CategoryCorrector`, the facade changes (`undoCorrection`, `redoCorrection`) and 20 tests.
- **Design decisions to list in "changes from Stage 1":**
  - A correction saves a merchant rule used by later imports; the learned rule is checked before the keyword rules.
  - Undo restores the old category and the old learned rule (or removes the new one). Income and "Uncategorized" corrections are not learned.
  - Past transactions from the same merchant are not changed automatically, only future imports.
  - The LLM fallback for unknown merchants is still to do (needs the API key and LangChain4j).
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). On Nov 9 `correct <id> groceries` changed a category and `undo` put it back (Goodlife Fitness returned to Uncategorized).

### 2026-11-02 - First runnable version: command-line interface
- **My direction:** I wanted something I can actually run and talk to, not only classes. I left the CLI library choice to the AI; it recommended a small hand-written command reader because it can be fully tested in the AI's sandbox (picocli could not be downloaded there).
- **AI contribution:** drafted `CliApp` (commands: import, transactions with filters, categories, correct, undo, redo, budget set/status, plan show/balance/buffer/income/bill/expense), `ArgTokenizer` (quoted arguments), `Main`, `WealthSeiFactory` (Factory pattern: one place that wires the services), `Categories.find`, and 25 tests.
- **Defects found while testing:** the first test run showed that merchant names are stored title-cased ("Loblaws"), so my expected text was wrong; and 36-character ids made the table unreadable. Fixed by showing 8-character ids and accepting any unique prefix in `correct`.
- **Design decisions to list in "changes from Stage 1":**
  - Hand-written command reader instead of picocli.
  - Data is in memory for now; it is lost when the program exits (persistence comes next).
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). I also ran the CLI by hand on Nov 9 (`recurring`, `safe`, `forecast`, `habits`, `score`, `goal`, `afford`, `whatif`, `ask`, `review`, `transactions`, `proposals`, `export`, `correct`, `undo`) and every command ran.

### 2026-11-02 - Saving data between sessions (file-based storage)
- **My direction:** I told the AI to go with its own suggestion for storage. It recommended plain text files over SQLite because it could test them fully (the SQLite library could not be downloaded in its sandbox).
- **AI contribution:** drafted `TsvFile` (tab-separated files with escaping and atomic replace), four file-backed repositories (`PersistentTransactionRepository`, `PersistentBudgetRepository`, `PersistentPlanRepository`, `PersistentLearnedRuleRepository`) that wrap the in-memory ones (Decorator pattern), `WealthSeiFactory.persistent(dir)`, a data folder setting in `Main` (`WEALTHSEI_HOME`, default `~/.wealthsei`), `BudgetRepository.findAll`, and 26 tests.
- **Design decisions to list in "changes from Stage 1":**
  - Text files instead of SQLite (no extra library; data can be opened in a text editor). The repository interfaces are unchanged, so SQLite could still be added later.
  - A bad data file stops start-up with a message naming the file and line.
  - The undo history and the alert monitor's memory are not saved; after a restart a budget already at WARNING may alert once more.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). I quit and restarted the CLI on Nov 9 and the earlier data was still there: the October transactions, the plan, the Test trip goal and the earlier AI call log.

### 2026-11-04 - F04 Recurring payment and subscription detector
- **My direction:** continue with the next feature in the design (F04, then F05).
- **AI contribution:** drafted `RecurringPayment`, `RecurringDetector` (no AI: groups expenses by merchant, checks the gaps between payments and the amounts), `AnalyticsService`, `RecurringReport` with a template summary, `RecurringRepository` (in-memory and file-backed, for the review flags), the facade methods, the CLI commands `recurring` and `recurring flag|unflag`, a sample CSV, and 28 tests.
- **Defect found by tests:** a pattern whose amounts were steady only half the time scored exactly 0.80 and was not shown as "possible"; fixed by moving the cut-off to 0.85.
- **Design decisions to list in "changes from Stage 1":**
  - Confidence is a fixed formula: 0.6 x share of regular gaps + 0.4 x share of steady amounts. Groups with fewer than 3 payments, under 75% regular gaps, or under 50% steady amounts are not reported.
  - A pattern whose last payment is more than two intervals old is treated as cancelled.
  - `flagRecurring` also takes today's date so it can refuse a merchant that is not a detected recurring payment.
  - The summary is a fixed template for now. The LLM will be able to phrase it later; the template stays as the fallback the design asks for.
  - `RecurringPayment` gained `priceIncrease` and `occurrences`.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). On Nov 9 `recurring` on my own data found 3 recurring payments, about 74.98 per month, with Netflix flagged for a 2.50 price rise. I did not use `sample-subscriptions.csv` for this check.

### 2026-11-04 - Checking the code against the Stage 1 design
- **My direction:** I asked the AI to make sure classes and methods follow Stage 1; more classes are fine, fewer are not.
- **AI contribution:** compared every class named in the Stage 1 report with the code (40 built with the Stage 1 name, 103 still to build, each belonging to a feature not built yet), then aligned the places where the code had drifted: `LearnedRuleRepository` became `RuleRepository` (`save`, `delete`, `findAll` returning the new `LearnedRule` record), `CorrectCategoryCommand` became `RecategorizeCommand` and now calls `learn()` and `forget()` on `LearnedRuleStrategy` as the Stage 1 sequence diagram shows, `Command.description()` became `describe()`, `CommandHistory.run()` became `execute()`. Generated `docs/stage1-conformance.md`, and added 4 tests.
- **Finding:** the plan classes (`FinancialPlan`, `IncomeSource`, `FixedBill`, `PlannedExpense`) are not in Stage 1 at all. They are extras that carry the balance, income and bills; Stage 1 only had `Account` with an opening balance. To be listed in the report's changes section.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9).

### 2026-11-04 - F05 Safe-to-Spend Coach and 30-day forecast
- **My direction:** continue with F05 and keep the class and method names as in Stage 1.
- **AI contribution:** drafted `Forecast`, `DailyBalance`, `SafeToSpendResult`, `ForecastInputs` (with `deepCopy()`, the Prototype pattern), `ForecastEngine` (`project`, `monthlySurplus`), `SafeToSpendCalculator` (`calculate`), `SavingsGoal`, `GoalStatus`, `GoalRepository` (in-memory), the low-balance alert in `AlertMonitor`, `AnalyticsService.safeToSpend/forecast`, the facade methods, the CLI commands `safe [date]` and `forecast [days]`, and 45 tests. It also aligned `RecurringRepository` with Stage 1 (`saveFlag`, `flaggedMerchants`).
- **Defect found by tests:** one of the AI's test expectations was wrong (it subtracted payments that happened before the balance date); the code was right and the test was corrected after I checked the arithmetic by hand.
- **Design decisions to list in "changes from Stage 1":**
  - The balance today is the plan's balance plus the transactions dated after the balance date, up to today.
  - The forecast includes only committed money (income, plan bills, recurring payments, planned expenses); a recurring payment whose name matches a plan bill is counted once. Everyday spending is not projected.
  - `DailyBalance` carries the day's income and outgoing as well as the balance; `SafeToSpendResult` carries extra fields (balance, expected income, buffer, days left, shortfall).
  - A new plan starts with a safety buffer of $200 (the Stage 1 default). With no plan, `safe` asks the user to set a balance first.
  - The LOW_BALANCE alert is raised once, again if the balance would drop below zero, and again only after the balance has recovered.
  - The explanation is a fixed template for now; the LLM can phrase it later.
  - Goals can be stored here; creating them from the CLI comes with F09 (see that entry).
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). On Nov 9 `safe` gave 263.14 per day (5,789.01 left over 22 days: balance 3000.00 + income 3000.00 - bills 10.99 - goals 0.00 - buffer 200.00) and `forecast` showed the lowest balance, 2,989.01, on 2026-11-12. The GUI dashboard showed the same figures.

### 2026-11-04: F06 habit detective and F07 health score

- **My direction:** I asked about F06, F07 and F08 before starting F09. Together we agreed F06 and F07 are plain calculations I can build and test now, and F08 needs the language-model layer, so it comes later with the agent.
- **AI contribution:** `HabitAnalyzer` (five rules with fixed thresholds), `Insight` and `InsightType`, `HealthScoreCalculator` (30/25/25/20 weights, re-scaled when a part has no data), `HealthScore`, `ScoreComponent`, template explanations, the `habits` and `score` CLI commands, and 31 new tests (329 in total in the AI's stand-in runner).
- **Design decisions to list in "changes from Stage 1":**
  - Habit rules look only at non-essential spending, so rent and groceries do not hide habits.
  - Fewer than 30 days of history gives a "need more data" error; no findings gives "no notable patterns".
  - Savings rate and emergency buffer are measured over the 30-day forecast, so they need a plan.
  - `ScoreComponent` has an extra `detail` field and `HealthScore` has an `excluded` list.
  - "Change from last month" is not computed yet (there is no stored history of past scores); the field exists and the explanation uses it once known.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). On Nov 9 `habits 2026-10` reported no notable patterns (the October data is small) and `score` gave 100 / 100 for November, with budget adherence and goal progress left out and the rest re-scaled.

### 2026-11-04: F09 savings goals

- **My direction:** finish F09 before the language-model work because it is plain arithmetic and F08 needs goals as a tool.
- **AI contribution:** `GoalService`, `GoalPlanner`, `GoalRequest`, `FeasibilityReport`, `GoalOption`, a goal alert in `AlertMonitor`, saved goals (`PersistentGoalRepository`), `goal add/list/replan/save/monthly` commands, goals re-checked after every import, `sample-habits.csv`, and 32 new tests (361 in the AI's stand-in runner).
- **Defects found while testing:** three of the AI's own test expectations were wrong (month arithmetic), and the first month-counting rule (days divided by 30.4) made "one year away" count as 13 months, so it was changed to calendar months.
- **Design decisions to list in "changes from Stage 1":**
  - Methods take today's date as a parameter (`createGoal(request, today)`, `projectedCompletion(goal, surplus, today)`), like `asOf` earlier, so tests control the date.
  - Part of a month counts as a whole month; one year away is 12 months.
  - The surplus available to a goal is the plan surplus minus what the other open goals already take each month.
  - Status rules: achieved when saved reaches the target; on track when the monthly contribution covers the requirement; at risk when it does not but the surplus could; behind otherwise. Behind or at risk raises a GOAL_RISK alert only when it gets worse.
  - `GoalOptionKind` enum added; `MonthlySurplusProvider` interface lets the goal service ask the analytics layer for the surplus; goals now persist in `goals.tsv`.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). On Nov 9 `goal add "Test trip" 1000 2027-03-01` raised the at-risk alert (it needs 250.00 per month); `goal list` and `goal replan 2d10cf89` said it can be reached on time at 250.00 per month, leaving 2,614.85 per month free.

### 2026-11-04: LLM layer and F08 affordability agent

- **My direction:** I bought the API key, put it only in a git-ignored `.env`, and asked for the language-model layer and F08 to follow Stage 1 (provider chain, tools, grounding check, trace). I chose to wait for the key before starting this piece.
- **AI contribution:**
  - `llm` package: `LLMProvider`, `ClaudeProvider` (talks to the Messages API), `MockLLMProvider`, `RetryingLLMProvider`, `LoggingLLMProvider`, `UnavailableLLMProvider`, `LlmConfig` (reads `.env`, never prints the key), a small JSON reader/writer.
  - `agent` package: `AgentController`, `Planner`, `PromptBuilder`, `ResponseParser`, `ToolManager`, four tools (forecast, budget status, goals, transactions), `GroundingChecker`, `AgentTrace`.
  - `PurchaseAssessor` (the fixed rules for Yes / Yes-but / Wait / No), `afford` and `trace` CLI commands, and 54 new tests (452 in the AI's stand-in runner), all using a scripted model.
- **Design decisions to list in "changes from Stage 1":**
  - No LangChain4j: the Messages API is called with the JDK's HTTP client and a small JSON class, because I could not build or test against LangChain4j in the AI's environment. `ClaudeProvider` is still the Adapter over an `HttpTransport`.
  - `ToolSpec`, `ToolCall`, `ToolArgs`, `Message` live in the `llm` package; `ToolCall` has an `id` (the API needs it); `AgentResult` has `verdict` and `tokensUsed`; `AgentStep` is a sealed interface.
  - Settings come from `.env` or environment variables instead of `config.properties`.
  - For an affordability question the controller runs the purchase-impact tool first. The rules then act as a floor: the model may be more cautious but never more optimistic, and if it cannot be reached the answer is written from the rules.
  - The grounding check compares figures with tool results (dollar amounts, percents, decimals and numbers of 100 or more; whole numbers may be rounded); one correction is allowed, then the answer is flagged.
  - Traces are kept for the session only.
- **Live check:** the AI's environment cannot reach the API, so I ran the first real call myself on my machine (see the next entry) and repeated it on Nov 9.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). Live run on Nov 9 with my key: `afford "laptop" 900` answered Yes-but (lowest balance 2,079.11 on 2026-11-14 against 2,979.11 without the laptop; safe-to-spend 261.25 to 220.34 per day) and pointed to the at-risk Test trip goal. `trace` showed two tool calls (forecast, goals), "All figures match tool results", and the call was recorded in `llm.log` (`aicalls`).

### 2026-11-04: first live AI run, a plan bug it exposed, and F10 what-if simulator

- **Live run:** with my key in `.env`, `afford "laptop" 600` worked: three model calls, 1,642 + 1,607 + 1,802 = 5,051 tokens (from `llm.log`). The first run showed a safe-to-spend figure that did not match my hand calculation. I traced it to the same income being added twice to the saved plan (the AI worked out that 8,800 / 27 days = 325.93 matched a double income). Fix: an income or bill with the same name now replaces the old one, with a test.
- **My direction:** F10 as in Stage 1: the agent turns a plain-words scenario into structured changes, a deterministic simulator compares six months with and without them.
- **AI contribution:** `ScenarioSimulator` (uses `ForecastInputs.deepCopy()`), `Scenario`, `ScenarioResult`, the four `ScenarioChange` classes, `ScenarioParser`, `ScenarioTool`, the prompt for what-if tasks, a `whatif` command that also accepts typed changes (`whatif cancel=Netflix caps=dining=150 income=200 buy=600@2026-12-01`) so it works without the model, and 34 new tests (487 in the AI's stand-in runner).
- **Defects found:** six of the AI's own new test expectations were wrong (hand arithmetic); running real sample data showed that `cancel=Netflix` did not find "Netflix.com", so a part of a name now works when it picks exactly one item, and an ambiguous name is refused with the list.
- **Design decisions to list in "changes from Stage 1":**
  - The tool takes four plain-text fields (`cancel`, `caps`, `income_increase`, `one_time_expenses`) instead of a nested array, so the model fills in simple values and the code validates them.
  - The forecast only contains committed money (income, bills, recurring payments, planned expenses). A category cap is therefore modelled as the average monthly spend (last up to 3 full months) minus the cap, counted as extra money each month from the first of next month. A raise is extra money from the first of next month.
  - `simulate(scenario, today)` takes the date, like earlier methods; `Scenario` and `ScenarioResult` are in the `analytics` package.
  - More than 5 changes, an unknown name or category, a non-positive value and a date outside the six months are all refused with a message.
- **My verification:** I ran `mvn test` on my machine; the full suite, including this batch, passes (596 tests, 0 failures, 0 errors on Nov 9). Live run on Nov 9: `whatif "cancel Spotify and cap dining at 150"` gave a six-month balance change of 65.94, lowest balance 2,979.11 to 2,990.10 and monthly savings up by 10.99, and said the effect is small because only 60.17 a month of everyday spending is counted. `trace` showed one scenario tool call and "All figures match tool results". It offered 2 changes as proposals (`proposals from-whatif`).

### 2026-11-04: card statements, AI categorizer, F13 proposals, F14 export, everyday spending

- **My direction:** import my real credit-card CSV (Neo); finish F02's AI step; F13 approval queue with State and Command patterns; F14 export; make affordability and what-if count normal everyday spending.
- **AI contribution:** `CardStatementCsvAdapter` and `CardMerchantCleaner` (skip card payments, clean merchant names); `LLMCategorizationStrategy` (Haiku, last resort after learned and keyword rules, only when a key is set); `Proposal` with `ProposalState` and five states, the proposal commands and `CommandFactory`, `ProposalService`, `proposals` CLI; `ReportService` with Markdown, CSV and text exporters (Template Method); alert levels primed at startup so alerts do not repeat after a restart; `typicalMonthlySpending` in the analytics so the forecast and what-if figures include normal spending.
- **Defects found:** a new keyword ("cafe") broke an existing categorizer test; an unset budget was reported as a tool failure instead of "no budget set"; forecasts ignored everyday spending ("3887 left per month" on my real data); the same budget alert printed again after every restart.
- **Design decisions to list in "changes from Stage 1":** `UndoneState` added to the proposal states; the categorizer is only used when a key exists; pending proposals are kept for the session only; card payments are skipped rather than imported as income.
- **My verification:** Real-data import gave 72 imported / 8 card payments skipped. On Nov 9 I also checked `transactions month=2026-10`, `proposals` (two waiting), `export 2026-10 md <file>` (the file was written, then deleted because it holds real data) and `correct` followed by `undo`; all worked.

### 2026-11-05: F12 chat with memory

- **My direction:** F12 as in Stage 1: free-form questions with a short memory, saved preferences, off-topic redirect, vague times assumed and stated.
- **AI contribution:** `ConversationMemory` (our own bounded window, not langchain4j's), `UserProfileMemory`, `MemoryManager`, `MemoryRepository` with in-memory and file versions, `InsightTool` (the sixth tool), a chat section in the prompt, `ask` and `forget` commands, 9 tests.
- **Defects found:** none in the live run; an existing test counted five tools and had to become six.
- **Design decisions to list in "changes from Stage 1":** `ConversationMemory` is a plain bounded list; figures from earlier answers in the window are allowed in the grounding check; a model failure is not remembered.
- **My verification:** Live run on Nov 9 with my key: `ask` about October dining spending answered that there are no dining transactions in October (true for my current data, and consistent with the review); "and on shopping?" was understood as the same month; "what is the capital of France?" was politely declined as outside finances. Each answer has a trace and the call is in `aicalls`.

### 2026-11-05: F11 monthly review

- **My direction:** F11 as in Stage 1: a review with what happened, what went well and what to fix, up to three fixes as proposals, saved, with a numbers-only fallback.
- **AI contribution:** `ReviewService`, `ReviewResult`, the review prompt, `review` command, fix selection by code (goals behind schedule, subscriptions whose price rose, skipping fixes already waiting), 10 tests.
- **Defects found:** none. One thing to know when reading the October review: its "received 0.00" counts only actual October transactions (my test data has none), while the health score measures the savings rate over the forecast window using the plan's projected income, so the two figures come from different sources and look different on this data.
- **Design decisions to list in "changes from Stage 1":** the fixes come from code rules, not from the model, so every suggestion is backed by numbers; reviews are kept for the session only; the previous review is passed to the model as a short summary from memory.
- **My verification:** On Nov 9 `review 2026-10` with the key gave the three-part AI review, a health score of 86 / 100 and two proposals (put 250.00 a month toward the Test trip goal; review the Netflix.com payment). With the key removed it ran the numbers-only version ("[Numbers only] The AI model was not available"), with the same score and the same two proposals.

### 2026-11-06: F04 AI review (added after the first version)
- **My direction:** F04 was designed as a hybrid feature (the model words the review message) but the first version only had the fixed template, so the AI part was missing. I asked for it to be added, with the template kept as the fallback.
- **AI contribution:** drafted `RecurringReviewer` (asks Claude Haiku for 2 or 3 sentences from the computed facts only), `RecurringReview`, `AnalyticsService.reviewRecurring`, the facade method, the CLI command `recurring review`, the dashboard "AI review" button (runs in the background so the window does not freeze), and 8 tests.
- **Design decisions:** the detection and the flag stay plain code. The model sees only the computed list, never raw transactions. Every number in the reply must also appear in the facts sent, otherwise the template summary is shown with the reason. Answers are remembered for identical facts, so the model is not called again until the data changes. It is a button and a command, not part of every screen refresh, to keep cost and waiting time down.
- **Not tested live in the sandbox** (no API key there); the tests use a scripted model. **My verification:** On Nov 9 I ran `recurring review` with the key on: the AI wording said the three payments add up to 74.98 per month, put the Netflix 2.50 price rise first, and gave the same amounts and dates as `recurring` (45.00, 18.99, 10.99). One thing I noticed: the next-due dates it quotes (2026-11-03 and 2026-11-05) are before today because the last imported month is October; they come from the data, not from the model.

### 2026-11-05 to 2026-11-06: Swing GUI

- **My direction:** a desktop GUI over the same facade as the command line, with a top-navigation layout (Dashboard, Transactions, Goals, Proposals, Assistant, Reports), a chat popup, toasts for alerts, and every feature of the command line reachable from it. I reviewed screenshots of each screen and asked for changes (spacing, button placement, dashboard cards, month picker, "Set a limit", plan menu).
- **AI contribution:** drafted the GUI classes in `presentation/gui`: `MainWindow`, `ShellPanel` (the `AppContext` the screens share), `DashboardView` and `DashboardData`, `TransactionsView`, `GoalsView`, `ProposalsView`, `AssistantView` (Ask, Can I afford it?, What if...), `ReportsView`, `PlanDialogs`, `TraceDialog`, `ChatDock` and `ChatPanel`, and small widgets (`Theme`, `Card`, `TopBar`, `Toast`, `Menus`, `Dropdown`, `Segmented`, `Text`). Also `GuiLogicTest` (6 tests for money and date parsing, text wrapping and the dashboard data).
- **Defects found (from my screenshots and runs):** the hero text crowded the cards; a button stretched to the full card width; an input field was misaligned; wrapped HTML labels were clipped (replaced by our own `Text` component that wraps by the available width); the first import into an already-loaded folder said "0 transactions imported" because every row was a duplicate.
- **Design decisions to list in "changes from Stage 1":** Swing instead of JavaFX (no extra dependency, runs on the plain JDK); a top-navigation layout instead of side menus; the GUI and CLI share one `WealthSeiFacade`, so no business logic lives in the screens; long calls (AI answers, reviews) run in a background worker so the window does not freeze.
- **My verification:** Ran every screen while recording the GUI videos for all 14 features. On Nov 9 I opened the dashboard on my data and compared it with the CLI: safe to spend 263.14 per day for 22 more days, 5,789 free this month, bills coming up 11 and 0 set aside for goals (same as `safe`), and a health score of 86 for October (same as `review 2026-10`).

### 2026-11-06: Demo data and the demo videos

- **My direction:** show real-looking data in the videos, using the same statement format as my own bank files but with invented transactions, never my real data or key.
- **AI contribution:** `demo/make_demo_data.py` (a deterministic generator for invented statements in the Neo layout), four monthly CSVs, `demo/load-demo.sh` (loads them and a plan, budgets and goals into `~/.wealthsei-demo` only, and refuses any other folder), small statements for the categorization demo, a set of on-screen feature cards, and per-feature recording steps and video texts.
- **Defects found:** a merchant name with a random suffix broke `recurring flag` (the demo name was simplified); the loader's relative paths depend on the folder it runs from.
- **My verification:** Checked that no real merchant or amount appears in the demo files and that no key or `.env` is visible in any frame of the videos.

### 2026-11-06: Problems found while recording the feature videos

- **My direction:** record each feature once in the GUI and once in the CLI, including the AI part, and fix anything that looks wrong on screen.
- **Defects found and fixed (each with a test where it could be tested):**
  - The Needs attention card held only five rows, so three over-budget rows and two unusual expenses hid the weekend spike and the other habits; now eight rows, with at most three over-budget and two unusual-expense rows.
  - The grounding check flagged "100" in "55 out of 100" as an invented figure, and the rewrite request made the model add a note about what it changed; the scale is now ignored and the rewrite request asks for only the corrected answer.
  - Answers sometimes contained markdown (`**bold**`); the prompt now forbids it and a clean-up step removes it.
  - A whole-number score in an answer was not checked against the tools; a number right after the word "score" is now checked.
  - F04 had no AI call although the design says the model words the review; `recurring review` and the "AI review" button were added (see the F04 entry).
- **AI contribution:** `PlainText`, the `GroundingChecker` and `Planner` changes, the `aicalls` command (the last model calls from `llm.log` with this session's and the whole log's totals), and the tests above.
- **A mistake of mine to note honestly:** I first said a health score of 55 in an answer was wrong, because my sandbox data gave 58; it was 55 on my machine, and the trace showed the figure came from the tool. The extra check is still correct but it was not fixing a wrong answer.
- **My verification:** Reran each fixed case on my machine and confirmed that the screens and the CLI show the same figures.

### 2026-11-07: Stage 1 audit before pushing
- **My direction:** before pushing, compare every class, pattern, feature and domain item with the Stage 1 report and list anything skipped, missed or changed.
- **AI contribution:** compared the code with the report (class level, method level, patterns, feature behaviours) and wrote the result to `docs/stage1-conformance.md`; found one real gap and fixed it.
- **Defect found:** Stage 1 says the undo stack must be bounded, but `CommandHistory` grew without limit. It is now capped at 100 commands, with a test.
- **Differences to list in the report (Section 4):** Swing instead of JavaFX; own `ClaudeProvider`, `CsvParser` and `ConversationMemory` instead of langchain4j and Apache Commons CSV; `ExplanationService`, `AnalysisFacts`, `ChatModel` not built; TSV files instead of SQLite; custom CLI parser instead of picocli; extra `UndoneState`.
- **My verification:** `mvn test` on Nov 9: 596 tests, 0 failures, 0 errors (also run on a fresh clone of the repository earlier). All commits are pushed.

## 4. Weekly commit summary

Dates are Toronto local time. The code commits, with messages and links, are listed in Section 6.1 of the report; the repository history is at https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commits.

| Period | Dates | Required | Commits | Links |
|---|---|---|---|---|
| 1 | Oct 20-26 | 5 | 5 | [a10be9f](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/a10be9f), [64a4daa](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/64a4daa), [725906a](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/725906a), [b850c8a](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/b850c8a), [7a9ce76](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/7a9ce76) |
| 2 | Oct 27-Nov 2 | 5 | 21 | first [cc80d07](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/cc80d07), last [cb4155c](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/cb4155c) |
| 3 | Nov 3-9 | 5 | 55 so far (Nov 4 to Nov 8) | first [0e6ef2a](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/0e6ef2a), latest [ad60564](https://github.com/Rishit-Shah/EECS-3311-Project---WealthSei/commit/ad60564) |

## 5. Representative interactions to keep for the report

- A test failure, its root cause and the fix (the `Money.ZERO` initialisation bug).
- Editor errors that looked like code errors, traced to a build-file setting (my log output → the AI's diagnosis → my fix).
- Design-to-code decisions (alert thresholds, `BIWEEKLY`, date drift) discussed and recorded.
- Questions I raised about the design and the AI's answers, such as where `Alert` and `BudgetStatus` sit in the diagrams.

## 5b. Late Stage 2 finding: manual entry (Nov 7)

- I noticed the Stage 1 input said "a CSV file path, or a NewTransaction" and asked whether we had a manual-entry option. A search of my submitted UXF files showed `addTransaction(entry: NewTransaction)` on the facade and service, and `validate` on the service. The earlier conformance check had compared the Markdown copy of Stage 1, not the UXF files, so it missed this.
- The AI added `NewTransaction`, `addTransaction`, `validate`, the CLI `add` command and a GUI dialog, with 9 tests. I reviewed and ran them.
- Lesson: compare the diagrams that were actually submitted, not a summary of them.

## 6. Final totals

- Runtime (the app's own calls, Anthropic Console, data as of Nov 9 6:51 PM UTC): 419,483 tokens (386,322 input + 33,161 output), of which Sonnet 362,079 and Haiku 57,404; **$1.00** spend. The Console showed usage on Nov 5, 6 and 7. The CLI `aicalls` log on my machine lists 20 calls (41,986 tokens) before the final checks and 15 more calls (33,191 tokens) during them on Nov 9.
- Development (the chat tool, Stage 2, Oct 20 to Nov 9 2:41 PM Toronto): 321,126,431 tokens (49,951 plain input, 1,665,363 output, 311,583,766 cache-read, 7,827,351 cache-write), about $78.51 API-equivalent. See Section 2.

## 7. Standalone CLI and screenshots (Nov 20)

- **My ask:** after the instructor's follow-up instructions (a CLI that can be run directly from a terminal, for example `java -jar Agent.jar -LLMAPI -input task.txt`, with the options documented, and screenshots for each feature), I asked the AI to check what the submission was missing.
- **AI work:** a runnable jar built by `mvn package`; `CliOptions` (`-input`, `-LLMAPI`, `-no-ai`, `-data-dir`, `-help`); `CliApp.runScript` to run a task file; `demo/task.txt`; 8 new tests; a README section with the options and a working example; Section 8 of the report (screenshots, requirement, implementation pointer and "Try it" steps for each feature).
- **My verification:** `mvn test` on Nov 20: 604 tests, 0 failures, 0 errors. I ran `-help` and `-input demo/task.txt` with my key on. I took the screenshots from my own runs and recordings.
- **What I corrected:** my first test command had no `-data-dir` and wrote demo data into my default folder; the task file was changed to only read and ask, so it can be run repeatedly with `-data-dir ~/.wealthsei-demo`.

## 8. Stage 3: KUMA evaluation (December 2026)

- **Tools.** Claude Code (command line, `claude-sonnet-5-5`) for read-only checks and one controlled edit; a separate Claude chat for most of the preparation and drafting. I ran every command that started a build, a Docker run or a KUMA Case in my own terminal and made every commit myself, without a co-author line.
- **Claude Code.** Five jobs, all with prompts that forbade reading `.env` or any key and starting a KUMA run: (1) a state check before any run (no container running, no `run_<id>.json` report yet); (2) a read-only review of the interrupted run `run_dd47506c…`, which pointed out that the answers explained which lookup was used while my profile forbade revealing tool arguments; (3) an edit of `stage3/requirement.md` with a diff I approved (BR-11 added) and a copy to the course folder, after I interrupted its first, script-based edit; (4) on 2026-12-04, a read-only review of the final agent for KUMA (`main` at `29285a9`): protocol check of `EvalSession`, risks that could fail a Case for reasons other than the answers, and statements in the profile that the code does not back; (5) on 2026-12-04, a local `mvn test` (625 tests, 0 failures), `mvn -q package` and one real `--eval-session` input. I did not change the agent after the review; the findings are recorded in Section 2.5 of the report.
- **Chat with Claude.** The `--eval-session` entry point and `EvalSessionTest`; model-free seeding of the demo data (a preflight showed three model calls before the first question); `export_case.py`, `check_format.py` and `replay_cases.py`; draft reviews that I then corrected from the pasted outputs; the `AnswerFormat` check, the `basis` notes and prompt rules; the Stage 3 report.
- **My verification.** I ran the ten official Cases one at a time and pasted the reports, Case files and answers. For each Case the figures in the answers were checked against the demo statements (the reviews say which I did not recompute). `mvn test`: 625 tests, 0 failures, 0 errors on Dec 4. Key scans of `stage3` and `src` before every commit printed nothing.
- **What I corrected.** I disagreed with the Judge on Cases 2, 4, 7 and 8 and said why. A draft review of Case 5 missed that its answers used bullet lists and ran past six sentences; I added a correction after `check_format.py` showed 11 of 30 answers broke the rule. After the format change, the replay showed the model saying "Your loan isn't paid off" in Case 4 without any data; I added a prompt rule against confirming or denying what no tool covers and replayed it before the retest.
- **Commits.** `3525c97` (improvements), `c0b793d` (evidence, reviews, retest). Credits: about two per Case; ten Cases and one retest.


## Stage 3 addendum: Claude Code jobs 6 and 7 (2026-12-04)

- Job 6: Claude Code compared `java-example/src/main/java/EvalMain.java` with `EvalSession.java` (no protocol difference that changes how KUMA treats a normal session) and built the image with `docker build -t java-agent-eval:retest .`.
- Job 7: Claude Code ran the preflight with the real model (pass, no `[MODEL_UNAVAILABLE]`), proposed three changes to `EvalSession`, and implemented the one I approved: when the model provider throws, the session now exits with code 1 instead of returning the fallback as an answer. It added the test, `mvn test` shows 625 tests with 0 failures, and it built the image `java-agent-eval:retest2` and repeated the preflight. I declined its other two proposals (a 105-second guard and changing `telemetry_export_ok`).
- The ten official Cases and the retest R1 ran on the build before this change. The change does not alter any answer. It is covered by a unit test only and was not forced inside Docker.
