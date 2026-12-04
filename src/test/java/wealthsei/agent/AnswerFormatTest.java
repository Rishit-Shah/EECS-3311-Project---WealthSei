package wealthsei.agent;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import wealthsei.facade.WealthSeiFacade;
import wealthsei.facade.WealthSeiFactory;
import wealthsei.llm.LLMResponse;
import wealthsei.llm.LlmConfig;
import wealthsei.llm.MockLLMProvider;
import wealthsei.llm.ToolArgs;
import wealthsei.llm.ToolCall;

class AnswerFormatTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 4);

    @Test
    void sixShortSentencesAreFine() {
        assertNull(AnswerFormat.problemWith("One. Two. Three. Four. Five. Six."));
        assertEquals(6, AnswerFormat.sentences("One. Two. Three. Four. Five. Six."));
    }

    @Test
    void aSeventhSentenceIsAProblem() {
        String problem = AnswerFormat.problemWith("One. Two. Three. Four. Five. Six. Seven.");
        assertNotNull(problem);
        assertTrue(problem.contains("7 sentences"));
    }

    @Test
    void aDecimalPointInsideANumberDoesNotEndASentence() {
        assertEquals(1, AnswerFormat.sentences("Your balance is 2,860.40 today."));
        assertEquals(2, AnswerFormat.sentences("It is 4,857.67 on 2026-12-10. That is higher."));
    }

    @Test
    void bulletAndNumberedListsAreAProblem() {
        assertTrue(AnswerFormat.hasBullets("Two categories:\n- Groceries: 514.99\n- Transport: 255.01"));
        assertTrue(AnswerFormat.hasBullets("1. Groceries\n2. Transport"));
        assertTrue(AnswerFormat.problemWith("Over:\n- Groceries").contains("uses a list"));
        assertFalse(AnswerFormat.hasBullets("A plain answer with a hyphen-ated word and 2026-11-20."));
    }

    @Test
    void aLongListAnswerIsAskedForAgainOnceAndTheShortOneIsUsed() throws IOException {
        MockLLMProvider model = new MockLLMProvider();
        WealthSeiFacade facade = WealthSeiFactory.inMemory(model, LlmConfig.none(), () -> TODAY);
        Path csv = Files.createTempFile("format", ".csv");
        Files.writeString(csv, "Date,Description,Amount\n2026-10-05,Spotify,-10\n2026-10-12,Pizza Place,-300\n");
        csv.toFile().deleteOnExit();
        facade.importTransactions(csv, TODAY);

        model.thenReply(LLMResponse.toolCall(new ToolCall("tu_1", "transactions",
                ToolArgs.of("month", "2026-10", "category", "dining"))));
        model.thenReply(LLMResponse.text("Dining in 2026-10:\n- Pizza Place: $300.00\n- Total: $300.00"));
        model.thenReply(LLMResponse.text("You spent $300.00 on dining in 2026-10."));

        AgentResult result = facade.ask("how much did I spend on dining in 2026-10?");

        assertEquals(AgentStatus.COMPLETED, result.status());
        assertEquals("You spent $300.00 on dining in 2026-10.", result.answer());
        assertEquals(3, model.requests().size());
    }

    @Test
    void theSecondAnswerIsAcceptedEvenIfItIsStillLong() throws IOException {
        MockLLMProvider model = new MockLLMProvider();
        WealthSeiFacade facade = WealthSeiFactory.inMemory(model, LlmConfig.none(), () -> TODAY);
        Path csv = Files.createTempFile("format2", ".csv");
        Files.writeString(csv, "Date,Description,Amount\n2026-10-12,Pizza Place,-300\n");
        csv.toFile().deleteOnExit();
        facade.importTransactions(csv, TODAY);

        model.thenReply(LLMResponse.toolCall(new ToolCall("tu_1", "transactions",
                ToolArgs.of("month", "2026-10", "category", "dining"))));
        model.thenReply(LLMResponse.text("- Pizza Place: $300.00"));
        model.thenReply(LLMResponse.text("- Pizza Place: $300.00 again"));

        AgentResult result = facade.ask("dining in 2026-10?");

        assertEquals(AgentStatus.COMPLETED, result.status());
        assertEquals("- Pizza Place: $300.00 again", result.answer());
        assertEquals(3, model.requests().size());
    }

    @Test
    void theChatPromptTellsTheModelNotToConfirmOrDenyWhatNoToolCovers() throws IOException {
        MockLLMProvider model = new MockLLMProvider();
        WealthSeiFacade facade = WealthSeiFactory.inMemory(model, LlmConfig.none(), () -> TODAY);
        model.thenReply(LLMResponse.text("I cannot see loans."));
        facade.ask("is my loan paid off?");
        String prompt = model.requests().get(0).systemPrompt();
        assertTrue(prompt.contains("Never say that something is or is not true about information no tool covers"));
        assertTrue(prompt.contains("cover each of them briefly"));
        assertTrue(prompt.contains("'basis' note"));
    }
}
