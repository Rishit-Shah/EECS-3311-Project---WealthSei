# WealthSei — An AI Personal Finance Agent

EECS3311 Software Design, Fall 2026 course project.

WealthSei is an AI agent that helps with everyday money decisions: safe-to-spend
guidance, "can I afford this?" checks, savings-goal planning, what-if
simulations and monthly reviews. It has a GUI and a CLI.

![WealthSei Dashboard (GUI, demo data)](docs/img/screenshots/overview-dashboard.png)

*The GUI Dashboard on the invented demo data. The tabs are Dashboard, Transactions, Goals, Proposals, Assistant and Reports.* More screenshots of every feature, in the GUI and the CLI, are in Section 8 of the [Stage 2 report](docs/WealthSei_Stage2_Report.pdf).

## Project stages

| Stage | Description | Status |
|---|---|---|
| 1 | Design (features, UML, patterns, traceability) | [Stage 1 report](docs/WealthSei_Stage1_Report.md) |
| 2 | AI-assisted implementation | [Stage 2 report](docs/WealthSei_Stage2_Report.md) |
| 3 | Evaluation with KUMA and deterministic tests | [Stage 3 report](stage3-report.pdf) |

**Student:** Rishit Shah 
## Stage 2: build, run and demo

Stage 2 implementation: full report in [WealthSei_Stage2_Report.md](docs/WealthSei_Stage2_Report.md). Differences from the Stage 1 design are listed in [docs/stage1-conformance.md](docs/stage1-conformance.md) and in Section 4 of that report.

## Prerequisites

- JDK 17 or newer (`java -version`)
- Maven 3.9 or newer (`mvn -version`)
- Optional, for the AI features: an Anthropic API key (console.anthropic.com). Everything else works without one.

## Install dependencies and build

The only dependency is JUnit 5 (tests, downloaded by Maven). The application itself uses only the JDK.

```
mvn -q compile
```

Run all unit tests (604 tests):

```
mvn test
```

## Local configuration (API key)

1. Copy the example file:

```
cp .env.example .env
```

2. Open `.env` and replace `sk-ant-REPLACE_ME` with your own key. `.env` is in `.gitignore` and is never committed.
   The key is read from `.env` (or the `ANTHROPIC_API_KEY` environment variable) and is never printed or logged.
3. The models are set in `.env` too: `WEALTHSEI_HAIKU_MODEL` (categorizing and the recurring-payments review) and
   `WEALTHSEI_SONNET_MODEL` (the question-answering agent).

Without a key the app starts normally; AI features fall back to fixed templates or say the AI is unavailable.
With a key, the first line printed says `AI features: on (...)`.

Your data is saved in `~/.wealthsei` (override with the environment variable `WEALTHSEI_HOME`).
Call details (model, tokens, time; never questions, answers or the key) go to `llm.log` in that folder.

## Launch

Run from the project folder (the one containing `pom.xml` and `.env`). Use `compile exec:java` so edits are rebuilt.

GUI:

```
mvn -q compile exec:java -Dexec.mainClass=wealthsei.Main -Dexec.args="gui"
```

CLI (interactive; type `help` for every command, `exit` to quit):

```
mvn -q compile exec:java -Dexec.mainClass=wealthsei.Main
```

CLI, one command and exit:

```
mvn -q compile exec:java -Dexec.mainClass=wealthsei.Main -Dexec.args="safe"
```

### Standalone jar (run the CLI directly from a terminal)

Build the jar once, then run it. There are no runtime dependencies, so the jar needs nothing else:

```
mvn -q package
java -jar target/wealthsei.jar -help
```

Options (one or two dashes):

| Option | Meaning |
|---|---|
| `-input <file>` | Run every command in the task file (one per line; blank lines and lines starting with `#` are skipped), then exit. |
| `-LLMAPI` | Use the Claude API; stop with an error if no API key is configured. |
| `-no-ai` | Never call the API, even if a key is configured (rules and templates only). |
| `-data-dir <dir>` | Folder for saved data (default: `WEALTHSEI_HOME`, else `~/.wealthsei`). |
| `-help` | Show the options. |

With no option it behaves as before: no arguments = interactive session, a command = run it and exit, `gui` = open the window.

Working example (uses the safe demo data, see below; the task file only reads and asks questions, so it can be run again and again):

```
bash demo/load-demo.sh
java -jar target/wealthsei.jar -data-dir ~/.wealthsei-demo -input demo/task.txt
java -jar target/wealthsei.jar -LLMAPI -data-dir ~/.wealthsei-demo -input demo/task.txt   # fails clearly if no key is set
```

`demo/task.txt` is plain text with one CLI command per line, including agent commands such as `afford "laptop" 600` and `ask "..."`. Always pass `-data-dir ~/.wealthsei-demo` when you run it, so your own data is never touched.
The jar and `-input` were added on Nov 20, after the instructor's follow-up instructions; the earlier demonstration videos start the same CLI with `mvn exec:java`.

## Safe sample data (try it without any real data)

`demo/` contains invented statements (no real transactions). This script loads them, a plan and three goals
into a separate folder, `~/.wealthsei-demo`, so your real data is never touched:

```
bash demo/load-demo.sh
```

Then open the app on it:

```
WEALTHSEI_HOME=~/.wealthsei-demo mvn -q compile exec:java -Dexec.mainClass=wealthsei.Main -Dexec.args="gui"
```

Other small sample files in the project root: `sample-transactions.csv`, `sample-subscriptions.csv`,
`sample-habits.csv`.

## Example usage (CLI)

```
import demo/NeoDemoMastercard__2026-10-01_2026-10-31.csv
transactions month=2026-10 category=dining
add 2026-10-20 12.50 "Corner Market" category=groceries
budget set 2026-10 dining=450 groceries=400
budget status 2026-10
plan balance 2860.40
plan income Paycheque 1685 biweekly 2026-11-13
safe
forecast 30
recurring
recurring review
habits 2026-10
score 2026-10
goal add "Laptop" 1400 2026-12-20 350
goal replan <goalId>
afford "laptop" 600
trace
whatif cancel=Netflix caps=dining=150
proposals from-whatif
proposals approve <id>
proposals undo
review 2026-10
ask "How much did I spend on dining last month?"
export 2026-10 md ~/october.md
```

`correct <txId> <categoryId>` fixes a category (the app remembers the merchant); `undo` / `redo` reverse it.

## Features and where they live

| ID | Feature | Main classes |
|---|---|---|
| F01 | Import transactions (CSV or manual entry) | `CsvImporter`, `BankCsvAdapter` and subclasses, `CardStatementCsvAdapter`, `CsvParser` |
| F02 | Categorization and corrections | `Categorizer`, `KeywordRuleStrategy`, `LearnedRuleStrategy`, `LLMCategorizationStrategy`, `RecategorizeCommand` |
| F03 | Budgets and alerts | `BudgetService`, `BudgetCalculator`, `AlertMonitor` |
| F04 | Recurring payments / subscriptions | `RecurringDetector`, `AnalyticsService`, `RecurringReviewer` |
| F05 | Safe-to-spend and forecast | `ForecastEngine`, `SafeToSpendCalculator` |
| F06 | Habit detective | `HabitAnalyzer` |
| F07 | Financial health score | `HealthScoreCalculator` |
| F08 | Affordability agent | `AgentController`, `Planner`, `ToolManager`, `GroundingChecker`, `PurchaseAssessor` |
| F09 | Savings goals | `GoalService`, `GoalPlanner` |
| F10 | What-if scenarios | `ScenarioParser`, `ScenarioSimulator` |
| F11 | Monthly review | `ReviewService` |
| F12 | Chat with memory | `ConversationMemory`, `UserProfileMemory`, `MemoryManager` |
| F13 | Proposals needing approval | `ProposalService`, `Proposal` and its states, `CommandFactory` |
| F14 | Report export | `ReportService`, `ReportExporter` and subclasses |

Design patterns: Facade (`WealthSeiFacade`), Strategy (categorizers), Adapter (CSV and Claude API), Observer
(`AlertMonitor`), Command (`CommandHistory`), State (proposals), Decorator (`Persistent*` repositories, retrying and
logging LLM providers), Template Method (`ReportExporter`), Factory (`WealthSeiFactory`, `CommandFactory`),
Prototype (`ForecastInputs.deepCopy`).

Package layout under `src/main/java/wealthsei`: `domain`, `importing`, `repository`, `service`, `analytics`,
`command`, `llm`, `agent`, `report`, `facade`, `presentation/cli`, `presentation/gui`.

## How the AI is used (and kept honest)

- The AI never invents numbers: budgets, forecasts, scores and goal feasibility are computed by code; the agent
  reads them through tools, and a grounding check rejects an answer containing a figure that no tool returned
  (one correction attempt, then the answer is flagged).
- `trace` (and the Assistant's trace button) shows which tools were called and where each figure came from.
- `aicalls` shows the recent AI calls (model, tokens, time). Costs and the development-time AI use are in the
  Stage 2 report and in [`docs/ai-log.md`](docs/ai-log.md) and [`docs/ai-usage.md`](docs/ai-usage.md).

## Try each feature (GUI and CLI)

After `bash demo/load-demo.sh`, start the GUI or the CLI on the demo data (see above). The report shows a screenshot of each feature in both interfaces, with these same steps: **Section 8** of [docs/WealthSei_Stage2_Report.pdf](docs/WealthSei_Stage2_Report.pdf).

| Feature | GUI | CLI |
|---|---|---|
| F01 | Transactions → **Import CSV** | `import demo/NeoDemoMastercard__2026-10-01_2026-10-31.csv`; `add 2026-11-07 12.50 "Corner Market"` |
| F02 | Transactions → change a row's category; **Undo** / **Redo** | `correct <txId> shopping`; `undo`; `redo` |
| F03 | Dashboard → Budget card → **Set a limit** | `budget set 2026-10 dining=300 groceries=600`; `budget status 2026-10` |
| F04 | Dashboard → Recurring payments; **AI review** | `recurring`; `recurring flag spotify`; `recurring review` |
| F05 | Assistant → Ask: "how much can I safely spend per day?" | `safe`; `forecast` |
| F06 | Assistant → Ask: "what are my spending habits in October?" | `habits 2026-10` |
| F07 | Assistant → Ask: "what is my financial health score?" | `score 2026-10` |
| F08 | Assistant → **Can I afford it?** → **How did you get this?** | `afford "laptop" 600`; `trace` |
| F09 | Goals tab; Assistant: "is my laptop goal in track?" | `goal list`; `goal replan <goalId>` |
| F10 | Assistant → **What if…** → **Run with AI** | `whatif cancel=Spotify caps=dining=150` |
| F11 | Reports → **Generate review** | `review 2026-10`; `trace` |
| F12 | Assistant → Ask: "How much did I spend on dining in October?" | `ask "How much did I spend on dining in October?"`; `trace` |
| F13 | Proposals tab (after a what-if: **Turn 2 changes into proposals**) | `proposals from-whatif`; `proposals`; `proposals approve <id>` |
| F14 | Reports → format → **Save report…** | `export 2026-10 md ~/october.md` |

The agent features (F08–F12) and the AI wording in F04–F07 need an API key (see *Local configuration*); without one they fall back to rules and templates. Every CLI answer from the agent ends with `trace <id>`, which shows the tool calls behind it.

## Stage 3: evaluation with KUMA

Full report: [stage3-report.pdf](stage3-report.pdf) (Word: [stage3-report.docx](stage3-report.docx); Markdown: [stage3-report.md](stage3-report.md)). Evidence: [`stage3/`](stage3/).

**What was added.** `java -jar wealthsei.jar --eval-session` runs the agent in the KUMA evaluation protocol: one JSON line per Input on stdin (`{"id","input","otlp"}`), one JSON line per answer on stdout (`{"id","output","telemetry_export_ok"}`), diagnostics on stderr, one session per Case with its conversation memory kept. Each session starts from the same invented demo data (bundled in the jar, loaded without any model call) with today fixed at 2026-11-20. WealthSei does not export OpenTelemetry traces, so the Judge sees only questions and answers.

**Run it yourself** (needs Docker, Java 17, Maven, a KUMA key and an Anthropic key; keys are read from environment variables and never stored):

```
mvn test
mvn -q package
cp target/wealthsei.jar <course-demo>/my-agent.jar
cd <course-demo>
docker build -t java-agent-eval:course .
docker run --rm -e KUMA_API_KEY -e ANTHROPIC_API_KEY --mount "type=bind,source=$PWD/results,target=/results" java-agent-eval:course python preflight.py
docker run --rm -e KUMA_API_KEY -e ANTHROPIC_API_KEY -e KUMA_MAX_STEPS --mount "type=bind,source=$PWD/results,target=/results" java-agent-eval:course
python3 stage3/export_case.py <NN> <run_id>
```

Each `docker run` evaluates one Case. The requirement profile given to KUMA is [`stage3/requirement.md`](stage3/requirement.md) (Strategy Group CAND-012 Finance, version 1).

**Results.** Ten official Cases: 5 Judge passes and 5 issues. My review of each (inputs, expected, actual, figures checked against the demo data, Judge verdict, my judgment, missing evidence) is in [`stage3/case-reviews.md`](stage3/case-reviews.md); reports and answers are in [`stage3/evidence/case-01` to `case-10`](stage3/evidence/). I disagreed with the Judge on four Cases (a false positive, an out-of-scope Case, a Case where most issues asked the agent to act as a bank, and a pass I rate as misleading in part) and found three problems it could not see.

**Improvements and retest.** Answers now follow the six-sentence, no-list rule through a check with one retry; forecast and what-if results say whether everyday spending is included; ambiguous follow-ups cover each earlier category; and the assistant does not confirm or deny facts that no tool covers. Retest: one official Case (R1, Judge pass) and a replay of the ten original prompts (format violations 11 of 30 answers before, 0 of 30 after). See [`stage3/retest-review.md`](stage3/retest-review.md) and [`stage3/retest/`](stage3/retest/). The original ten Cases are kept unchanged.

**Claude Code.** Used for read-only checks before the Cases, one controlled edit of the requirement profile, and, at the end, a review of the final agent for the KUMA evaluation and a local build and run; excerpts and findings are in Section 2 of the report.

**Tests.** 624 deterministic JUnit tests (`mvn test`), none of which calls a real model. Stage 3 added `EvalSessionTest`, `AnswerFormatTest` and two `CliOptionsTest` tests.

## Project documents

- [`docs/stage1-conformance.md`](docs/stage1-conformance.md): Stage 1 classes and methods vs. the code, and what was added or changed.
- [`docs/ai-log.md`](docs/ai-log.md): AI collaboration log.
- [`docs/ai-usage.md`](docs/ai-usage.md) and `scripts/ai-usage.sh`: how AI token usage is totalled.

## Demonstration videos

Also indexed by feature in the Stage 2 report (Section 7). All videos use invented demo data only.

| ID | Feature | GUI demo | CLI demo |
|---|---|---|---|
| F01 | Import transactions (CSV or manual entry) | [GUI video](https://www.youtube.com/watch?v=IuKLwaqHMj4) | [CLI video](https://www.youtube.com/watch?v=S9wAQwrDvTk) |
| F02 | Categorization and corrections | [GUI video](https://www.youtube.com/watch?v=wP0EjDVBP4Q) | [CLI video](https://www.youtube.com/watch?v=Nerwf8442Z4) |
| F03 | Budgets and alerts | [GUI video](https://youtu.be/T7yu2Cuq-7c) | [CLI video](https://www.youtube.com/watch?v=TSALZRgdeQQ) |
| F04 | Recurring payments / subscriptions | [GUI video](https://youtu.be/CL4O3BdPj9Y) | [CLI video](https://youtu.be/oFYOGEhMv6s) |
| F05 | Safe-to-spend and forecast | [GUI video](https://youtu.be/VXB-AQRf45U) | [CLI video](https://youtu.be/XkTgEJcGAMg) |
| F06 | Habit detective | [GUI video](https://youtu.be/NX8BO9QgJ7c) | [CLI video](https://youtu.be/H1Pr89MZJmw) |
| F07 | Financial health score | [GUI video](https://youtu.be/QchTzeQavGg) | [CLI video](https://youtu.be/PUYuD7kA78E) |
| F08 | Affordability agent | [GUI video](https://youtu.be/hgBisO-yNps) | [CLI video](https://youtu.be/mHH2tObicxQ) |
| F09 | Savings goals | [GUI video](https://youtu.be/pjaA9EA_er0) | [CLI video](https://youtu.be/zYbl2amQ1xQ) |
| F10 | What-if scenarios | [GUI video](https://youtu.be/sr6ZeIOjvGw) | [CLI video](https://youtu.be/fa5guZbTO-I) |
| F11 | Monthly review | [GUI video](https://youtu.be/c_ku3EHiG-4) | [CLI video](https://youtu.be/BVwFyLeVzNg) |
| F12 | Chat with memory | [GUI video](https://youtu.be/7pM860_9wrw) | [CLI video](https://youtu.be/asXd1FVOAtE) |
| F13 | Proposals needing approval | [GUI video](https://youtu.be/cRXxYoqjJa4) | [CLI video](https://youtu.be/geAHvxzxwPY) |
| F14 | Report export | [GUI video](https://youtu.be/_mjlCXFyK10) | [CLI video](https://youtu.be/4kad3BqnIeM) |

## Safety

No API keys or real financial data are in this repository. `.env` and private statement files are git-ignored.
All data under `demo/` is invented.
