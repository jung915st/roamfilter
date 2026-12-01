package com.mycom.utils;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Formats concise, credential-safe database connection error summaries for display
 * in UI status banners so operators can immediately identify which database source
 * failed and why.
 */
public final class DbErrorSummary {

    private static final int MAX_SUMMARY_LENGTH = 220;

    private DbErrorSummary() {
    }

    /**
     * Extracts a safe host/database target from a JDBC URL (stripping credentials
     * and query parameters).
     */
    public static String extractSafeTarget(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.trim().isEmpty()) {
            return "unknown target";
        }
        String value = jdbcUrl.trim();
        int queryIdx = value.indexOf('?');
        if (queryIdx >= 0) {
            value = value.substring(0, queryIdx);
        }
        int schemeEnd = value.indexOf("://");
        if (schemeEnd >= 0) {
            value = value.substring(schemeEnd + 3);
        }
        int atIdx = value.lastIndexOf('@');
        if (atIdx >= 0) {
            value = value.substring(atIdx + 1);
        }
        return value.isEmpty() ? "unknown target" : value;
    }

    /**
     * Builds a brief single-line error message identifying the database source,
     * target host/schema, primary error line, and root cause (if distinct).
     */
    public static String formatBriefError(String sourceName, String target, Throwable error) {
        StringBuilder sb = new StringBuilder();
        sb.append(sourceName != null && !sourceName.trim().isEmpty() ? sourceName.trim() : "Database");
        if (target != null && !target.trim().isEmpty()) {
            sb.append(" (").append(target.trim()).append(")");
        }
        sb.append(": ");

        if (error == null) {
            sb.append("Connection failed");
            return sb.toString();
        }

        String primary = firstLine(error.getMessage());
        if (primary.isEmpty()) {
            primary = error.getClass().getSimpleName();
        }
        sb.append(primary);

        Throwable root = getRootCause(error);
        if (root != null && root != error) {
            String rootMsg = firstLine(root.getMessage());
            String rootSummary = rootMsg.isEmpty()
                    ? root.getClass().getSimpleName()
                    : root.getClass().getSimpleName() + ": " + rootMsg;
            if (!primary.contains(rootMsg.isEmpty() ? root.getClass().getSimpleName() : rootMsg)) {
                sb.append(" (").append(rootSummary).append(")");
            }
        }

        String result = sb.toString();
        if (result.length() > MAX_SUMMARY_LENGTH) {
            return result.substring(0, MAX_SUMMARY_LENGTH - 3) + "...";
        }
        return result;
    }

    /**
     * Combines non-blank, deduplicated status messages into a single banner line.
     */
    public static String combineMessages(String... messages) {
        if (messages == null || messages.length == 0) {
            return null;
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String msg : messages) {
            if (msg != null && !msg.trim().isEmpty()) {
                unique.add(msg.trim());
            }
        }
        if (unique.isEmpty()) {
            return null;
        }
        return String.join(" | ", unique);
    }

    private static String firstLine(String text) {
        if (text == null) {
            return "";
        }
        String[] lines = text.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return "";
    }

    private static Throwable getRootCause(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current.getCause() != null && current.getCause() != current && depth < 16) {
            current = current.getCause();
            depth++;
        }
        return current;
    }
}
