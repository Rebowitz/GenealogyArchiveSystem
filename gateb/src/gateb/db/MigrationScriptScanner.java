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

    private MigrationScriptScanner() {
    }

    /** The problems of one script; empty when it is admitted. */
    public static List<String> problems(String script) {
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
                code.append(" ident ");
                i = j + 1;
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
        if (a.equals("ALTER") && b.equals("SYSTEM")) {
            return "ALTER SYSTEM cannot run in a transaction block";
        }
        if ((" " + s + " ").contains(" CONCURRENTLY ")) {
            return "CONCURRENTLY cannot run in a transaction block";
        }
        return null;
    }
}
