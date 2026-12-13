package com.mycom.utils;

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves {@code ${VAR}} and {@code ${VAR:default}} placeholders in property values
 * from environment variables.
 *
 * <p>An environment variable that is unset or blank falls back to the default, so
 * docker-compose entries such as {@code NETFLOW_DB_URL=${NETFLOW_DB_URL:-}} keep the
 * default from the properties file. A placeholder with no value and no default is left
 * unchanged.
 */
public final class EnvPlaceholderResolver {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}:]+)(?::([^}]*))?\\}");

    private EnvPlaceholderResolver() {
    }

    /** Resolves placeholders against {@link System#getenv(String)}. */
    public static String resolve(String input) {
        return resolve(input, System::getenv);
    }

    /** Resolves placeholders against the given variable lookup. */
    public static String resolve(String input, Function<String, String> env) {
        if (input == null) {
            return null;
        }
        Matcher matcher = PLACEHOLDER.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String value = env.apply(matcher.group(1).trim());
            String replacement;
            if (value != null && !value.trim().isEmpty()) {
                replacement = value;
            } else if (matcher.group(2) != null) {
                replacement = matcher.group(2);
            } else {
                replacement = matcher.group(0);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
