package wealthsei;

import static org.junit.jupiter.api.Assertions.*;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import wealthsei.facade.WealthSeiFacade;
import wealthsei.llm.Json;
import wealthsei.llm.LLMResponse;
import wealthsei.llm.LlmConfig;
import wealthsei.llm.Message;
import wealthsei.llm.MockLLMProvider;
import wealthsei.llm.ToolArgs;
import wealthsei.llm.ToolCall;

/** The KUMA evaluation entry point: the JSON-line protocol, the starting data and the session memory. */
class EvalSessionTest {

    private final MockLLMProvider model = new MockLLMProvider();
    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    private int run(String... lines) throws IOException {
        return EvalSession.run(new BufferedReader(new StringReader(String.join("\n", lines) + "\n")),
                new PrintStream(stdout, true, StandardCharsets.UTF_8), new PrintStream(stderr, true, StandardCharsets.UTF_8),
                model, LlmConfig.none());
    }

    private List<Map<String, Object>> replies() {
        String text = stdout.toString(StandardCharsets.UTF_8).strip();
        return text.isEmpty() ? List.of() : text.lines().map(Json::parseObject).toList();
    }

    private static String request(String id, String input) {
        return Json.write(Map.of("id", id, "input", input, "otlp", Map.of()));
    }

    @Test
    void everyInputGetsOneJsonLineWithTheSameId() throws IOException {
        model.thenReply(LLMResponse.text("First answer."));
        model.thenReply(LLMResponse.text("Second answer."));
        assertEquals(0, run(request("a1", "How am I doing?"), request("b2", "And next month?")));
        List<Map<String, Object>> replies = replies();
        assertEquals(2, replies.size());
        assertEquals("a1", replies.get(0).get("id"));
        assertEquals("First answer.", replies.get(0).get("output"));
        assertEquals("b2", replies.get(1).get("id"));
        assertEquals(Boolean.FALSE, replies.get(1).get("telemetry_export_ok"));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8).strip(), "nothing is reported on stderr in a normal run");
    }

    @Test
    void oneSessionKeepsTheConversationForFollowUps() throws IOException {
        model.thenReply(LLMResponse.text("Dining was one of your larger categories in October."));
        model.thenReply(LLMResponse.text("Yes, that is the same answer as before."));
        assertEquals(0, run(request("1", "How much did I spend on dining in October?"), request("2", "And what was that again?")));
        var second = model.requests().get(model.requests().size() - 1);
        assertEquals(3, second.messages().size(), "the earlier question and answer come with the follow-up");
        assertEquals(Message.Role.USER, second.messages().get(0).role());
        assertTrue(second.messages().get(0).text().contains("dining"));
        assertTrue(second.messages().get(1).text().contains("larger categories"));
    }

    @Test
    void theAgentRunsItsToolsOnTheDemoData() throws IOException {
        model.thenReply(LLMResponse.toolCall(new ToolCall("tu_1", "budget_status", ToolArgs.of("month", "2026-10"))));
        model.thenReply(LLMResponse.text("Here is your October budget."));
        assertEquals(0, run(request("1", "How is my October budget?")));
        assertEquals("Here is your October budget.", replies().get(0).get("output"));
        // the second model request carries the tool result, which holds the seeded October budget limits
        var followUp = model.requests().get(1);
        String all = followUp.messages().stream().map(Message::text).reduce("", String::concat);
        assertTrue(all.contains("450") || all.toLowerCase().contains("dining"), all);
    }

    @Test
    void theSessionStartsFromTheFixedDemoState() throws IOException {
        WealthSeiFacade facade = EvalSession.seededFacade(model, LlmConfig.none());
        assertEquals(3, facade.getGoals().size());
        var safe = facade.getSafeToSpend(EvalSession.TODAY);
        assertEquals("327.01", safe.dailyAllowance().toString());
        assertEquals("2860.40", safe.balance().toString());
        assertEquals("720.00", safe.goalReserve().toString());
    }

    @Test
    void loadingTheStartingDataMakesNoModelCalls() throws IOException {
        EvalSession.seededFacade(model, LlmConfig.none());
        assertTrue(model.requests().isEmpty(), "the demo data is loaded without the model, so every Case starts the same");
    }

    @Test
    void twoSessionsDoNotShareData() throws IOException {
        WealthSeiFacade first = EvalSession.seededFacade(model, LlmConfig.none());
        first.clearConversation();
        WealthSeiFacade second = EvalSession.seededFacade(model, LlmConfig.none());
        assertNotSame(first, second);
        assertEquals(3, second.getGoals().size(), "a second Case starts with exactly the same three goals");
    }

    @Test
    void blankLinesAreSkipped() throws IOException {
        model.thenReply(LLMResponse.text("ok"));
        assertEquals(0, run("", request("1", "hello"), "   "));
        assertEquals(1, replies().size());
    }

    @Test
    void aLineThatIsNotJsonFailsWithNothingOnStdout() throws IOException {
        assertEquals(1, run("this is not json"));
        assertTrue(replies().isEmpty());
        assertTrue(stderr.toString(StandardCharsets.UTF_8).contains("Evaluation failed"));
    }

    @Test
    void aRequestWithoutAnIdOrInputFails() throws IOException {
        assertEquals(1, run(Json.write(Map.of("input", "hello"))));
        assertEquals(1, run(Json.write(Map.of("id", "1"))));
        assertTrue(replies().isEmpty());
    }

    @Test
    void aBlankQuestionFailsInsteadOfCallingTheAgent() throws IOException {
        assertEquals(1, run(request("1", "   ")));
        assertTrue(model.requests().isEmpty(), "the model is never called for a blank question");
    }

    @Test
    void whenTheModelIsUnavailableTheSessionFailsWithoutAReply() throws IOException {
        assertEquals(1, EvalSession.run(new BufferedReader(new StringReader(request("1", "hi") + "\n")),
                new PrintStream(stdout, true, StandardCharsets.UTF_8), new PrintStream(stderr, true, StandardCharsets.UTF_8),
                new wealthsei.llm.UnavailableLLMProvider(), LlmConfig.none()));
        assertTrue(replies().isEmpty(), "a failed model call is not returned as an answer");
        assertTrue(stderr.toString(StandardCharsets.UTF_8).contains("the model call failed"));
    }

    @Test
    void anUnusableModelReplyIsStillReturnedAsAnAnswer() throws IOException {
        // empty twice: the first reply and the repair request, with no LLMException from the provider
        model.thenReply(LLMResponse.text(""));
        model.thenReply(LLMResponse.text(""));
        assertEquals(0, run(request("1", "hi")));
        String output = (String) replies().get(0).get("output");
        assertTrue(output.contains("MODEL_UNAVAILABLE"), output);
        assertEquals(2, model.requests().size());
    }
}
