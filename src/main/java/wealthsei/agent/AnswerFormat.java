package wealthsei.agent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks an answer against the format rule in the prompt: at most six sentences and no bullet lists.
 * The model sometimes ignores the rule when it lists several categories, so the controller uses this to
 * ask once for a shorter answer, the same way it asks again for figures no tool produced.
 */
final class AnswerFormat {

    static final int MAX_SENTENCES = 6;

    private static final Pattern BULLET = Pattern.compile("(?m)^\\s*(?:[-*\\u2022]|\\d+[.)])\\s+\\S");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");

    private AnswerFormat() {
    }

    /** Number of sentences; a full stop inside a number such as 2,860.40 does not end one. */
    static int sentences(String answer) {
        int count = 0;
        for (String part : SENTENCE_END.split(answer.strip())) {
            if (part.chars().anyMatch(Character::isLetter)) {
                count++;
            }
        }
        return count;
    }

    static boolean hasBullets(String answer) {
        Matcher m = BULLET.matcher(answer);
        return m.find();
    }

    /** The instruction to send back to the model, or null when the answer follows the rule. */
    static String problemWith(String answer) {
        int n = sentences(answer);
        boolean bullets = hasBullets(answer);
        if (n <= MAX_SENTENCES && !bullets) {
            return null;
        }
        String what = bullets && n > MAX_SENTENCES ? "has " + n + " sentences and uses a list"
                : bullets ? "uses a list" : "has " + n + " sentences";
        return "Your answer " + what + ". Rewrite it in at most " + MAX_SENTENCES + " sentences of plain prose, with no "
                + "bullet points or numbered lists, keeping every figure that matters (you may leave out the least "
                + "important ones). Use only figures from the tool results. Reply with only the rewritten answer: do "
                + "not explain what you changed and do not mention this message.";
    }
}
