package org.genealogyarchive.migration;

import org.flywaydb.core.api.ResourceProvider;
import org.flywaydb.core.api.resource.LoadableResource;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An approved migration corpus, admitted before use (contract s.7.1, s.7.4; Gate C increment C13): exactly the approved
 * file names, each found once, with exactly the approved bytes, and only statements that Flyway runs inside the
 * migration's own transaction. The bytes are read once. Flyway is given these bytes and nothing else, so what was
 * authenticated is what is parsed and executed; a file, script configuration or callback beside them is never seen.
 *
 * <p>The statement rules are a conservative scan, not a PostgreSQL parser. What the scan does not allow is refused, although
 * some of it would be harmless.
 */
public final class MigrationCorpus {

    /** The corpus is not the approved one, or holds something that may not run. Nothing was executed. */
    public static final class CorpusRefusedException extends RuntimeException {
        CorpusRefusedException(String message) {
            super("Migration corpus refused: " + message);
        }
    }

    private static final Pattern NAME = Pattern.compile("V([0-9]{4})__[a-z0-9_]+\\.sql");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]*)}");
    private static final Pattern VALUE = Pattern.compile("([0-9a-f]{2})*");
    private static final Pattern DOLLAR_TAG = Pattern.compile("\\$([A-Za-z_][A-Za-z_0-9]*)?\\$");
    /** How a permitted statement begins. Transaction control, COPY, SET, CALL and everything nontransactional are not here. */
    private static final Pattern PERMITTED = Pattern.compile("(ALTER (TABLE|SEQUENCE|FUNCTION|TRIGGER|INDEX)|COMMENT ON"
            + "|CREATE (OR REPLACE )?(FUNCTION|TRIGGER|CONSTRAINT TRIGGER|TABLE|SEQUENCE|VIEW)|CREATE (UNIQUE )?INDEX"
            + "|DROP (TABLE|FUNCTION|TRIGGER|INDEX|VIEW|SEQUENCE)|DO|INSERT INTO|UPDATE|DELETE FROM|WITH|SELECT)\\b.*");

    private final NavigableMap<String, String> texts;

    private MigrationCorpus(NavigableMap<String, String> texts) {
        this.texts = Collections.unmodifiableNavigableMap(texts);
    }

    /**
     * @param approved SHA-256 (lower-case hexadecimal) by file name
     * @param roots    class path directories, each with a trailing slash; every approved file must be in exactly one place
     */
    public static MigrationCorpus read(Map<String, String> approved, ClassLoader loader, String... roots) {
        Map<String, byte[]> found = new TreeMap<>();
        for (String name : approved.keySet()) {
            List<String> places = new ArrayList<>();
            try {
                for (String root : roots) {
                    Collections.list(loader.getResources(root + name)).forEach(place -> places.add(root + name));
                }
                if (places.size() != 1) {
                    throw new CorpusRefusedException(name + " exists " + places.size() + " times");
                }
                try (var in = loader.getResourceAsStream(places.get(0))) {
                    found.put(name, in.readAllBytes());
                }
            } catch (IOException e) {
                throw new UncheckedIOException("The migration corpus could not be read", e);
            }
        }
        return admit(approved, found);
    }

    static MigrationCorpus admit(Map<String, String> approved, Map<String, byte[]> found) {
        if (approved.isEmpty() || !approved.keySet().equals(found.keySet())) {
            throw new CorpusRefusedException("the files are not the approved ones");
        }
        NavigableMap<String, String> texts = new TreeMap<>();
        Set<String> versions = new TreeSet<>();
        found.forEach((name, bytes) -> {
            Matcher m = NAME.matcher(name);
            if (!m.matches() || !versions.add(m.group(1))) {
                throw new CorpusRefusedException(name + " is not the name of a versioned migration of its own");
            }
            if (!sha256(bytes).equals(approved.get(name))) {
                throw new CorpusRefusedException(name + " does not have the approved content");
            }
            String text = decode(name, bytes);
            for (String statement : statements(name, text)) {
                requirePermitted(name, statement);
            }
            texts.put(name, text);
        });
        int expected = 1;
        for (String version : versions) {
            if (Integer.parseInt(version) != expected++) {
                throw new CorpusRefusedException("the versions are not consecutive from 0001; found " + version);
            }
        }
        return new MigrationCorpus(texts);
    }

    /** The newest version, as Flyway records it. */
    public String lastVersion() {
        return texts.lastKey().substring(1, 5);
    }

    /** What identifies this corpus: the digest of all names with the digests of their content. */
    public String digest() {
        StringBuilder all = new StringBuilder();
        texts.forEach((name, text) -> all.append(name).append(' ').append(sha256(text.getBytes(StandardCharsets.UTF_8))).append('\n'));
        return sha256(all.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** The version of the one migration that uses the value {@code name}. */
    public String versionUsing(String name) {
        List<String> files = texts.entrySet().stream().filter(e -> e.getValue().contains("${" + name + "}")).map(Map.Entry::getKey).toList();
        if (files.size() != 1) {
            throw new CorpusRefusedException("the value " + name + " is used by " + files);
        }
        return files.get(0).substring(1, 5);
    }

    /** Names of the values the corpus needs. */
    Set<String> placeholders() {
        Set<String> names = new TreeSet<>();
        texts.values().forEach(t -> PLACEHOLDER.matcher(t).results().forEach(r -> names.add(r.group(1))));
        return names;
    }

    /** Only hexadecimal text is ever substituted, so a value can end no literal, comment or statement. */
    void requireValues(Map<String, String> values) {
        if (!values.keySet().equals(placeholders())) {
            throw new CorpusRefusedException("the values supplied are not those it needs: " + placeholders());
        }
        values.forEach((name, value) -> {
            if (!VALUE.matcher(value).matches()) {
                throw new CorpusRefusedException("the value of " + name + " is not hexadecimal text");
            }
        });
    }

    /** All that Flyway can load. */
    ResourceProvider resources() {
        List<LoadableResource> all = texts.entrySet().stream().<LoadableResource>map(e -> new Admitted(e.getKey(), e.getValue())).toList();
        return new ResourceProvider() {
            @Override
            public LoadableResource getResource(String name) {
                return all.stream().filter(r -> r.getRelativePath().equals(name)).findFirst().orElse(null);
            }

            @Override
            public Collection<LoadableResource> getResources(String prefix, String[] suffixes) {
                return all.stream().filter(r -> r.getFilename().startsWith(prefix)
                        && java.util.Arrays.stream(suffixes).anyMatch(r.getFilename()::endsWith)).toList();
            }
        };
    }

    private static void requirePermitted(String name, String statement) {
        String s = statement.strip().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        if (!PERMITTED.matcher(s).matches() || s.contains(" CONCURRENTLY ")) {
            throw new CorpusRefusedException(name + " has a statement that may not run in a migration: "
                    + s.substring(0, Math.min(60, s.length())));
        }
    }

    /** The top-level statements without comments; a literal or quoted body is replaced by one quote character. */
    private static List<String> statements(String name, String text) {
        List<String> all = new ArrayList<>();
        StringBuilder statement = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (text.startsWith("--", i)) {
                int end = text.indexOf('\n', i);
                i = end < 0 ? text.length() : end;
            } else if (text.startsWith("/*", i) || c == '\\') {
                throw new CorpusRefusedException(name + " uses block comments or backslashes outside a literal");
            } else if (c == '\'' || c == '"') {
                boolean escapes = i > 0 && c == '\'' && Character.toUpperCase(text.charAt(i - 1)) == 'E'
                        && (i == 1 || !isWord(text.charAt(i - 2)));
                if (i > 0 && !escapes && (isWord(text.charAt(i - 1)) || text.charAt(i - 1) == '&')) {
                    throw new CorpusRefusedException(name + " uses a literal form that is not supported");
                }
                i = endOfQuoted(name, text, i, c, escapes);
                statement.append(c);
            } else if (c == '$') {
                Matcher tag = DOLLAR_TAG.matcher(text).region(i, text.length());
                if (tag.lookingAt()) {
                    int end = text.indexOf(tag.group(), tag.end());
                    if (end < 0) {
                        throw new CorpusRefusedException(name + " has an unterminated body");
                    }
                    i = end + tag.group().length();
                    statement.append('$');
                } else {
                    throw new CorpusRefusedException(name + " uses $ outside a literal or body");
                }
            } else if (c == ';') {
                all.add(statement.toString());
                statement.setLength(0);
                i++;
            } else {
                statement.append(c);
                i++;
            }
        }
        if (!statement.toString().isBlank()) {
            throw new CorpusRefusedException(name + " ends within a statement");
        }
        all.removeIf(String::isBlank);
        return all;
    }

    private static boolean isWord(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static int endOfQuoted(String name, String text, int start, char quote, boolean escapes) {
        for (int i = start + 1; i < text.length(); i++) {
            if (escapes && text.charAt(i) == '\\') {
                i++;
            } else if (text.charAt(i) == quote) {
                if (i + 1 < text.length() && text.charAt(i + 1) == quote) {
                    i++;
                } else {
                    return i + 1;
                }
            }
        }
        throw new CorpusRefusedException(name + " has an unterminated literal");
    }

    private static String decode(String name, byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (text.startsWith("\uFEFF")) {
                throw new CorpusRefusedException(name + " starts with a byte order mark");
            }
            return text;
        } catch (CharacterCodingException e) {
            throw new CorpusRefusedException(name + " is not UTF-8");
        }
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Admitted extends LoadableResource {
        private final String name;
        private final String text;

        private Admitted(String name, String text) {
            this.name = name;
            this.text = text;
        }

        @Override
        public Reader read() {
            return new StringReader(text);
        }

        @Override
        public String getAbsolutePath() {
            return name;
        }

        @Override
        public String getAbsolutePathOnDisk() {
            return name;
        }

        @Override
        public String getFilename() {
            return name;
        }

        @Override
        public String getRelativePath() {
            return name;
        }
    }
}
