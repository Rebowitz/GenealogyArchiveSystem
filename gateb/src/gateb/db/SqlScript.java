package gateb.db;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY. Executes the harness SQL scripts under {@code gateb/sql/harness} through JDBC exactly as written, so the
 * script under test (V-R's grant candidate) is the single source of truth. Supports the subset of psql those scripts
 * use: {@code \set ON_ERROR_STOP on} (implied: JDBC stops at the first error), {@code --} comment lines, the
 * identifier variable form {@code :"name"}, and dollar-quoted bodies. Anything else that looks like a psql
 * meta-command or an unsupplied variable is refused rather than guessed.
 */
public final class SqlScript {

    private static final Pattern VARIABLE = Pattern.compile(":\"([A-Za-z_][A-Za-z0-9_]*)\"");
    private static final Pattern IDENT = Pattern.compile("[a-z_][a-z0-9_]{0,62}");

    private SqlScript() {
    }

    /** Statements of {@code script}, variables substituted as quoted identifiers, in order. */
    public static List<String> statements(String script, Map<String, String> identifiers) {
        StringBuilder body = new StringBuilder();
        for (String line : script.split("\\R", -1)) {
            String t = line.strip();
            if (t.startsWith("\\")) {
                if (!t.equals("\\set ON_ERROR_STOP on")) {
                    throw new IllegalArgumentException("unsupported psql meta-command: " + t);
                }
                continue;
            }
            body.append(line).append('\n');
        }
        Matcher m = VARIABLE.matcher(body);
        StringBuilder substituted = new StringBuilder();
        while (m.find()) {
            String value = identifiers.get(m.group(1));
            if (value == null) {
                throw new IllegalArgumentException("script variable not supplied: " + m.group(1));
            }
            m.appendReplacement(substituted, Matcher.quoteReplacement(quoteIdent(value)));
        }
        m.appendTail(substituted);
        return split(substituted.toString());
    }

    /** Only plain lower-case identifiers are accepted, so quoting can never change meaning. */
    public static String quoteIdent(String name) {
        if (!IDENT.matcher(name).matches()) {
            throw new IllegalArgumentException("identifier refused: " + name);
        }
        return "\"" + name + "\"";
    }

    /** Splits on top-level semicolons, honouring quotes, dollar-quoted bodies and comments. */
    static List<String> split(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int i = 0;
        String dollar = null;
        boolean single = false;
        boolean dq = false;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (dollar != null) {
                if (sql.startsWith(dollar, i)) {
                    cur.append(dollar);
                    i += dollar.length();
                    dollar = null;
                } else {
                    cur.append(c);
                    i++;
                }
                continue;
            }
            if (single) {
                cur.append(c);
                single = c != '\'';
                i++;
                continue;
            }
            if (dq) {
                cur.append(c);
                dq = c != '"';
                i++;
                continue;
            }
            if (c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                int nl = sql.indexOf('\n', i);
                i = nl < 0 ? sql.length() : nl;
                continue;
            }
            if (c == '$') {
                Matcher tag = Pattern.compile("\\$[A-Za-z_]*\\$").matcher(sql).region(i, sql.length());
                if (tag.lookingAt()) {
                    dollar = tag.group();
                    cur.append(dollar);
                    i += dollar.length();
                    continue;
                }
            }
            if (c == '\'') {
                single = true;
            } else if (c == '"') {
                dq = true;
            }
            if (c == ';') {
                if (!cur.toString().isBlank()) {
                    out.add(cur.toString().strip());
                }
                cur.setLength(0);
            } else {
                cur.append(c);
            }
            i++;
        }
        if (dollar != null || single || dq) {
            throw new IllegalArgumentException("unterminated quote in script");
        }
        if (!cur.toString().isBlank()) {
            out.add(cur.toString().strip());
        }
        return out;
    }
}
