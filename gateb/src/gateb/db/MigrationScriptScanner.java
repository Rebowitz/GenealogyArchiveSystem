package gateb.db;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (D4-40 FP-03 §9.2; GB-IR-02, E-5). Admission scan of a SQL migration script for the managed-transaction
 * invariant under {@code flyway.postgresql.transactional.lock=false}: Flyway runs each versioned SQL migration and its
 * history row in ONE transaction on one connection; a statement that ends, starts or splits that transaction, or that
 * cannot run inside one, would let effects commit apart from their history row.
 * <p>
 * The scanner is a PostgreSQL lexer, not a pattern match on raw text: it removes {@code --} and nested {@code /* *\/}
 * comments, single-quoted strings (including {@code E''} escapes), quoted identifiers and dollar-quoted bodies, then
 * splits on {@code ;} and examines the head of every statement case-insensitively, so comments, line breaks, case and
 * spacing cannot hide a statement. Refused:
 * <ul>
 *   <li>transaction control at statement level: {@code BEGIN}, {@code START}, {@code COMMIT}, {@code END},
 *       {@code ROLLBACK}, {@code ABORT}, {@code SAVEPOINT}, {@code RELEASE}, {@code PREPARE TRANSACTION},
 *       {@code SET TRANSACTION}, {@code SET SESSION CHARACTERISTICS};</li>
 *   <li>{@code CALL} (a procedure may contain transaction control);</li>
 *   <li>statements that cannot run in a transaction block: {@code VACUUM}, {@code CREATE/DROP DATABASE},
 *       {@code CREATE/DROP TABLESPACE}, {@code ALTER SYSTEM}, and any statement containing {@code CONCURRENTLY};</li>
 *   <li>Flyway script directives ({@code flyway:} in a comment, e.g. {@code executeInTransaction=false}) and psql
 *       meta-commands (a line starting with a backslash);</li>
 *   <li>an unterminated comment, string, identifier or dollar quote (the script cannot be read reliably).</li>
 * </ul>
 * Transaction control inside a {@code DO} body or function body runs inside the migration's transaction block, where
 * PostgreSQL refuses it ("invalid transaction termination"), so it cannot split the transaction; such bodies are not
 * refused here. This is defence before execution; the authoritative membership check remains the fresh-session
 * {@code xmin} comparison of each migration's effects and its history row.
 */
public final class MigrationScriptScanner {

    private static final Pattern DIRECTIVE = Pattern.compile("(?i)flyway\\s*:");

    /** Settings that change how PostgreSQL (and this lexer) read string literals and bytes. */
    private static final java.util.Set<String> LEXICAL = java.util.Set.of("STANDARD_CONFORMING_STRINGS", "BACKSLASH_QUOTE",
            "CLIENT_ENCODING", "ESCAPE_STRING_WARNING");

    private MigrationScriptScanner() {
    }

    /** A Flyway placeholder occurrence ({@code ${name}}) and its lexical context. */
    public record Placeholder(String name, String context, int offset) {
    }

    /** Lexical contexts of placeholders: only {@link #STRING} (a standard single-quoted literal) is admitted. */
    public static final String STRING = "standard string literal";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]*)}");

    /**
     * D4-41 CP-02: every placeholder occurrence in the RAW script, with its lexical context (code, comment, standard
     * string, escape string, quoted identifier, dollar-quoted body). Flyway substitutes placeholders in the whole text,
     * so a placeholder outside a standard string literal could change the statement structure.
     */
    public static List<Placeholder> placeholders(String script) {
        List<Placeholder> out = new ArrayList<>();
        scan(script, out);
        return out;
    }

    private static void collect(List<Placeholder> out, String region, int base, String context) {
        if (out == null) {
            return;
        }
        var m = PLACEHOLDER.matcher(region);
        while (m.find()) {
            out.add(new Placeholder(m.group(1), context, base + m.start()));
        }
        int unterminated = region.lastIndexOf("${");
        if (unterminated >= 0 && region.indexOf('}', unterminated) < 0) {
            out.add(new Placeholder(region.substring(unterminated), "unterminated placeholder", base + unterminated));
        }
    }

    /** The problems of one script; empty when it is admitted. */
    public static List<String> problems(String script) {
        return scan(script, null);
    }

    private static List<String> scan(String script, List<Placeholder> placeholders) {
        List<String> problems = new ArrayList<>();
        StringBuilder code = new StringBuilder();
        List<String> comments = new ArrayList<>();
        int i = 0;
        int n = script.length();
        boolean lineStart = true;
        while (i < n) {
            char c = script.charAt(i);
            if (lineStart && c == '\\') {
                problems.add("psql meta-command at offset " + i);
            }
            if (c == '\n') {
                lineStart = true;
                code.append(c);
                i++;
                continue;
            }
            if (!Character.isWhitespace(c)) {
                lineStart = false;
            }
            if (c == '-' && i + 1 < n && script.charAt(i + 1) == '-') {
                int e = script.indexOf('\n', i);
                e = e < 0 ? n : e;
                comments.add(script.substring(i, e));
                collect(placeholders, script.substring(i, e), i, "line comment");
                code.append(' ');
                i = e;
            } else if (c == '/' && i + 1 < n && script.charAt(i + 1) == '*') {
                int depth = 0;
                int j = i;
                StringBuilder body = new StringBuilder();
                while (j < n) {
                    if (j + 1 < n && script.charAt(j) == '/' && script.charAt(j + 1) == '*') {
                        depth++;
                        j += 2;
                    } else if (j + 1 < n && script.charAt(j) == '*' && script.charAt(j + 1) == '/') {
                        depth--;
                        j += 2;
                        if (depth == 0) {
                            break;
                        }
                    } else {
                        body.append(script.charAt(j));
                        j++;
                    }
                }
                if (depth != 0) {
                    problems.add("unterminated block comment at offset " + i);
                    return problems;
                }
                comments.add(body.toString());
                collect(placeholders, script.substring(i, j), i, "block comment");
                code.append(' ');
                i = j;
            } else if (c == '\'') {
                boolean escapes = i > 0 && (script.charAt(i - 1) == 'E' || script.charAt(i - 1) == 'e')
                        && (i < 2 || !Character.isLetterOrDigit(script.charAt(i - 2)) && script.charAt(i - 2) != '_');
                int j = i + 1;
                boolean closed = false;
                while (j < n) {
                    char d = script.charAt(j);
                    if (escapes && d == '\\') {
                        j += 2;
                        continue;
                    }
                    if (d == '\'') {
                        if (j + 1 < n && script.charAt(j + 1) == '\'') {
                            j += 2;
                            continue;
                        }
                        closed = true;
                        break;
                    }
                    j++;
                }
                if (!closed) {
                    problems.add("unterminated string literal at offset " + i);
                    return problems;
                }
                collect(placeholders, script.substring(i + 1, j), i + 1, escapes ? "escape string literal" : STRING);
                code.append(" '' ");
                i = j + 1;
            } else if (c == '"') {
                int j = i + 1;
                boolean closed = false;
                while (j < n) {
                    if (script.charAt(j) == '"') {
                        if (j + 1 < n && script.charAt(j + 1) == '"') {
                            j += 2;
                            continue;
                        }
                        closed = true;
                        break;
                    }
                    j++;
                }
                if (!closed) {
                    problems.add("unterminated quoted identifier at offset " + i);
                    return problems;
                }
                collect(placeholders, script.substring(i + 1, j), i + 1, "quoted identifier");
                code.append(" ident ");
                i = j + 1;
            } else if (c == '$' && i + 1 < n && script.charAt(i + 1) == '{') {
                int close = script.indexOf('}', i);
                int stop = close < 0 ? n : close + 1;
                collect(placeholders, script.substring(i, stop), i, "code");
                code.append(" placeholder ");
                i = stop;
            } else if (c == '$' && (i == 0 || !isIdent(script.charAt(i - 1)))) {
                int j = i + 1;
                while (j < n && isIdent(script.charAt(j)) && !(j == i + 1 && Character.isDigit(script.charAt(j)))) {
                    j++;
                }
                if (j < n && script.charAt(j) == '$') {
                    String tag = script.substring(i, j + 1);
                    int end = script.indexOf(tag, j + 1);
                    if (end < 0) {
                        problems.add("unterminated dollar quote " + tag + " at offset " + i);
                        return problems;
                    }
                    collect(placeholders, script.substring(i, end + tag.length()), i, "dollar-quoted body");
                    code.append(" $body$ ");
                    i = end + tag.length();
                } else {
                    code.append(c);
                    i++;
                }
            } else {
                code.append(c);
                i++;
            }
        }
        for (String comment : comments) {
            if (DIRECTIVE.matcher(comment).find()) {
                problems.add("Flyway script directive in a comment: " + comment.strip());
            }
        }
        for (String raw : code.toString().split(";")) {
            String s = raw.strip().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
            if (s.isEmpty()) {
                continue;
            }
            String head = refusedHead(s);
            if (head != null) {
                problems.add("statement not admitted in a managed migration transaction (" + head + "): "
                        + (s.length() > 80 ? s.substring(0, 80) + "..." : s));
            }
        }
        return problems;
    }

    private static boolean isIdent(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static String refusedHead(String s) {
        String[] w = s.split("[ (]", 4);
        String a = w[0];
        String b = w.length > 1 ? w[1] : "";
        switch (a) {
            case "BEGIN", "START", "COMMIT", "END", "ROLLBACK", "ABORT", "SAVEPOINT", "RELEASE" -> {
                return "transaction control " + a;
            }
            case "CALL" -> {
                return "CALL (a procedure may control transactions)";
            }
            case "VACUUM" -> {
                return "VACUUM cannot run in a transaction block";
            }
            default -> {
                // continue below
            }
        }
        if (a.equals("PREPARE") && b.equals("TRANSACTION")) {
            return "PREPARE TRANSACTION";
        }
        if (a.equals("SET") && (b.equals("TRANSACTION") || (b.equals("SESSION") && s.startsWith("SET SESSION CHARACTERISTICS")))) {
            return "transaction characteristics";
        }
        if ((a.equals("CREATE") || a.equals("DROP")) && (b.equals("DATABASE") || b.equals("TABLESPACE"))) {
            return a + " " + b + " cannot run in a transaction block";
        }
        // D4-41 CP-02: the scanner (and Flyway's parser) assume PostgreSQL's lexical defaults; a script may not change them.
        if (a.equals("SET") || a.equals("RESET")) {
            String[] words = s.split("[ =(]+");
            int k = 1;
            if (k < words.length && (words[k].equals("LOCAL") || words[k].equals("SESSION"))) {
                k++;
            }
            String setting = k < words.length ? words[k] : "";
            if (LEXICAL.contains(setting) || setting.equals("ALL") || setting.equals("NAMES") || setting.equals("ROLE")
                    || setting.equals("SESSION_AUTHORIZATION")) {
                return a + " " + setting + " (lexical or session settings are fixed during migration)";
            }
        }
        if (s.contains("SET_CONFIG")) {
            return "set_config (settings are fixed during migration)";
        }
        if (a.equals("ALTER") && (b.equals("DATABASE") || b.equals("ROLE") || b.equals("USER"))
                && LEXICAL.stream().anyMatch(x -> s.contains(" " + x))) {
            return "ALTER " + b + " of a lexical setting";
        }
        if (a.equals("ALTER") && b.equals("SYSTEM")) {
            return "ALTER SYSTEM cannot run in a transaction block";
        }
        if ((" " + s + " ").contains(" CONCURRENTLY ")) {
            return "CONCURRENTLY cannot run in a transaction block";
        }
        return null;
    }
}
