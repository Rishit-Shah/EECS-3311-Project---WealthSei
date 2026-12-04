package wealthsei;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import wealthsei.agent.AgentResult;
import wealthsei.agent.AgentStatus;
import wealthsei.facade.WealthSeiFacade;
import wealthsei.facade.WealthSeiFactory;
import wealthsei.llm.Json;
import wealthsei.llm.LLMException;
import wealthsei.llm.LLMProvider;
import wealthsei.llm.LLMRequest;
import wealthsei.llm.LLMResponse;
import wealthsei.llm.LlmConfig;
import wealthsei.llm.UnavailableLLMProvider;
import wealthsei.presentation.cli.CliApp;

/**
 * The evaluation entry point for the KUMA course runner: {@code java -jar wealthsei.jar --eval-session}.
 *
 * <p>The runner writes one JSON line per input ({@code id}, {@code input}, {@code otlp}) to standard input and reads one JSON line
 * per input from standard output ({@code id}, {@code output}, {@code telemetry_export_ok}). One session is one Case: the agent, its
 * conversation memory and the finance data are created once and kept for every input, so follow-up questions work. Standard output
 * carries JSON only; diagnostics go to standard error.
 *
 * <p>The session starts from the same invented demo data used in the demonstration videos (four months of card transactions, a plan,
 * budgets and three goals), held in memory only, with the date fixed at {@link #TODAY} so every Case starts from the same state.
 * The data is loaded without calling the model, so the same 23 transactions the rules cannot categorise are left uncategorized in every Case.
 * WealthSei does not export OpenTelemetry traces, so {@code telemetry_export_ok} is always {@code false}.
 */
public final class EvalSession {

    /** The date the session treats as today (the demo data covers August to November 2026). */
    public static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private static final String[] STATEMENTS = {
        "NeoDemoMastercard__2026-08-01_2026-08-31.csv", "NeoDemoMastercard__2026-09-01_2026-09-30.csv",
        "NeoDemoMastercard__2026-10-01_2026-10-31.csv", "NeoDemoMastercard__2026-11-01_2026-11-30.csv"};

    private EvalSession() {
    }

    /**
     * Answers every input line from {@code in} until end of input.
     *
     * @return 0 when the input ended normally, 1 when a line could not be answered, including when a model call failed and
     *         the agent could only give its model-unavailable fallback
     */
    public static int run(BufferedReader in, PrintStream out, PrintStream err, LLMProvider provider, LlmConfig config) throws IOException {
        SwitchableProvider model = new SwitchableProvider(new UnavailableLLMProvider());
        WealthSeiFacade facade;
        try {
            facade = seededFacade(model, provider, config);
        } catch (IOException | RuntimeException e) {
            err.println("Evaluation failed: could not load the starting data: " + e.getMessage());
            return 1;
        }
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            String id = null;
            try {
                Map<String, Object> request = Json.parseObject(line);
                id = String.valueOf(request.get("id"));
                Object input = request.get("input");
                if (request.get("id") == null || !(input instanceof String question)) {
                    throw new IllegalArgumentException("each line needs an id and a text input");
                }
                model.resetFailure();
                AgentResult result = facade.ask(question);
                // A failed model call is an execution failure, not an answer to be judged. A reply the agent could not use
                // also ends as MODEL_UNAVAILABLE, but the provider did not fail, so that one is still returned.
                if (result.status() == AgentStatus.MODEL_UNAVAILABLE && model.failure() != null) {
                    err.println("Evaluation failed on input " + id + ": the model call failed: " + model.failure().getMessage());
                    return 1;
                }
                String output = result.status() == AgentStatus.COMPLETED ? result.answer()
                        : result.answer() + " [" + result.status() + "]";
                Map<String, Object> reply = new LinkedHashMap<>();
                reply.put("id", id);
                reply.put("output", output);
                reply.put("telemetry_export_ok", Boolean.FALSE);
                out.println(Json.write(reply));
                if (out.checkError()) {
                    err.println("Evaluation failed: the response pipe is closed.");
                    return 1;
                }
            } catch (RuntimeException e) {
                err.println("Evaluation failed on input " + id + ": " + e.getClass().getSimpleName() + ": " + e.getMessage());
                return 1;
            }
        }
        return 0;
    }

    /** A new in-memory facade loaded with the demo data, with the same steps as {@code demo/load-demo.sh}. */
    static WealthSeiFacade seededFacade(LLMProvider provider, LlmConfig config) throws IOException {
        return seededFacade(new SwitchableProvider(new UnavailableLLMProvider()), provider, config);
    }

    private static WealthSeiFacade seededFacade(SwitchableProvider model, LLMProvider provider, LlmConfig config)
            throws IOException {
        // The starting data is loaded with the model switched off, so every Case starts from identical data and the import makes
        // no model calls: transactions the rules cannot place stay "uncategorized". The model is switched on for the questions.
        WealthSeiFacade facade = WealthSeiFactory.inMemory(model, config, () -> TODAY);
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        PrintStream quiet = new PrintStream(sink, true, StandardCharsets.UTF_8);
        CliApp cli = new CliApp(facade, quiet, () -> TODAY);
        Path tempDir = Files.createTempDirectory("wealthsei-eval");
        try {
            for (String name : STATEMENTS) {
                Path file = tempDir.resolve(name);
                try (InputStream resource = EvalSession.class.getResourceAsStream("/eval-demo/" + name)) {
                    if (resource == null) {
                        throw new IOException("missing resource eval-demo/" + name);
                    }
                    Files.copy(resource, file);
                }
                cli.execute("import " + file);
            }
        } finally {
            try (var files = Files.list(tempDir)) {
                files.forEach(f -> f.toFile().delete());
            }
            tempDir.toFile().delete();
        }
        cli.execute("plan balance 2860.40");
        cli.execute("plan buffer 200");
        cli.execute("plan income Paycheque 1685 biweekly 2026-11-13");
        cli.execute("plan bill Rent 1250 monthly 2026-12-01 rent");
        for (String month : new String[] {"2026-10", "2026-11"}) {
            cli.execute("budget set " + month + " dining=450 groceries=400 shopping=150 transport=150 subscriptions=70");
        }
        String laptop = goalId(cli, sink, "goal add \"Laptop\" 1400 2026-12-20 350");
        String fund = goalId(cli, sink, "goal add \"Emergency fund\" 3000 2027-06-01 900");
        cli.execute("goal add \"Trip to Vancouver\" 1800 2027-03-15 400");
        cli.execute("goal monthly " + laptop + " 420");
        cli.execute("goal monthly " + fund + " 300");
        model.use(provider);
        return facade;
    }

    /**
     * Forwards every request to one provider that can be replaced once the starting data is loaded, and remembers whether
     * that provider failed since the last reset.
     */
    private static final class SwitchableProvider implements LLMProvider {
        private volatile LLMProvider target;
        private volatile LLMException failure;

        SwitchableProvider(LLMProvider target) {
            this.target = target;
        }

        void use(LLMProvider next) {
            this.target = next;
        }

        void resetFailure() {
            failure = null;
        }

        LLMException failure() {
            return failure;
        }

        @Override
        public LLMResponse complete(LLMRequest request) {
            try {
                return target.complete(request);
            } catch (LLMException e) {
                failure = e;
                throw e;
            }
        }
    }

    private static String goalId(CliApp cli, ByteArrayOutputStream sink, String command) throws IOException {
        sink.reset();
        cli.execute(command);
        String text = sink.toString(StandardCharsets.UTF_8);
        int open = text.indexOf("Goal added (");
        int close = open < 0 ? -1 : text.indexOf(')', open);
        if (close < 0) {
            throw new IOException("could not create a goal: " + text.strip());
        }
        return text.substring(open + "Goal added (".length(), close);
    }
}
