package com.cartsignal.utils;

import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves Spintax templates of the form {option1 | option2 | option3}.
 *
 * <p>Each bracketed group is replaced with one randomly chosen option.
 * Groups may be nested; outer groups are resolved first, so inner groups
 * inside the chosen option are handled automatically on the next pass
 * (no recursion limit for typical email templates).
 *
 * <p>Example:
 * <pre>
 *   "{Hello | Hi}, {world | there}!"
 *   → "Hi, there!"   (or any other combination)
 * </pre>
 */
public final class SpintaxParser {

    /*
     * Only matches groups that contain at least one pipe character, e.g. {a | b}.
     * This deliberately excludes double-brace placeholders like {{email}} so they
     * survive intact for the caller's own substitution step.
     */
    private static final Pattern SPINTAX = Pattern.compile("\\{([^{}]*\\|[^{}]*)\\}");

    private SpintaxParser() {}

    /**
     * Parses {@code text} and resolves every Spintax group to one random option.
     *
     * @param text raw Spintax template; may be {@code null} or empty
     * @return resolved string, or the original value if no groups are found
     */
    public static String parse(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String result = text;
        Matcher matcher = SPINTAX.matcher(result);

        while (matcher.find()) {
            String[] options = matcher.group(1).split("\\|", -1);
            String chosen = options[ThreadLocalRandom.current().nextInt(options.length)].trim();
            result = result.substring(0, matcher.start()) + chosen + result.substring(matcher.end());
            matcher = SPINTAX.matcher(result);
        }

        return result;
    }
}
