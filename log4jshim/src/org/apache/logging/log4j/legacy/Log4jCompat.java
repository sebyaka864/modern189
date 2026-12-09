package org.apache.logging.log4j.legacy;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.apache.logging.log4j.core.pattern.RegexReplacement;

/**
 * Log4j 2.0-beta9 entry points that modern Log4j 2 removed. The Java agent redirects calls to the
 * old signatures here (Minecraft's QueueLogAppender, Forge's TerminalConsoleAppender, mods).
 */
public final class Log4jCompat {
    private Log4jCompat() {}

    /** beta9: PatternLayout.createLayout(pattern, config, replace, charsetName, alwaysWriteExceptions). */
    public static PatternLayout createLayout(String pattern, Configuration config, RegexReplacement replace,
                                             String charsetName, String always) {
        Charset charset = StandardCharsets.UTF_8;
        if (charsetName != null) {
            try {
                charset = Charset.forName(charsetName);
            } catch (RuntimeException ignored) {
                // keep UTF-8
            }
        }
        return PatternLayout.newBuilder()
                .withPattern(pattern != null ? pattern : PatternLayout.DEFAULT_CONVERSION_PATTERN)
                .withConfiguration(config)
                .withRegexReplacement(replace)
                .withCharset(charset)
                .withAlwaysWriteExceptions(always == null || Boolean.parseBoolean(always))
                .build();
    }
}
