package gateb.db;

import org.flywaydb.core.api.ResourceProvider;
import org.flywaydb.core.api.resource.LoadableResource;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * TEST-ONLY D4-42 FC-02 (feasibility branch): the authenticated execution resources of one migrate call. Flyway 12.4.0's
 * public {@link ResourceProvider} extension point (no new dependency): when a configuration names a resource provider,
 * {@code FlywayExecutor.createResourceAndClassProviders} takes every SQL migration resource from it and none from the
 * location scanner. This provider holds private, immutable copies of exactly the bytes that admission authenticated
 * against the pinned corpus manifest. Nothing is read from the filesystem or class path after admission, so replacing,
 * adding or re-resolving a file there after admission cannot change what Flyway parses, checksums or executes.
 * <p>
 * The physical location Flyway reports for each resource is {@value #SCHEME} + the admission key, so the
 * transaction-boundary guard and the execution binding can tie each executing migration to its admitted entry.
 */
public final class AuthenticatedResources implements ResourceProvider {

    public static final String SCHEME = "gateb-authenticated:";

    /**
     * One admitted resource: admission key, script file name, the migration version admission resolved for it, and a
     * private copy of its authenticated bytes.
     */
    public record Entry(String key, String filename, String version, byte[] bytes) {
        public Entry {
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }

    private final Map<String, Entry> byFilename = new TreeMap<>();
    private final Map<String, Entry> byKey = new TreeMap<>();

    public AuthenticatedResources(Collection<Entry> entries) {
        for (Entry e : entries) {
            if (byFilename.put(e.filename(), e) != null) {
                throw new IllegalArgumentException("two admitted resources share the script name " + e.filename());
            }
            byKey.put(e.key(), e);
        }
    }

    /** The authenticated bytes for an admission key (a copy), or null. */
    public byte[] bytes(String key) {
        Entry e = byKey.get(key);
        return e == null ? null : e.bytes();
    }

    public java.util.Set<String> keys() {
        return Collections.unmodifiableSet(byKey.keySet());
    }

    public List<Entry> entries() {
        return List.copyOf(byKey.values());
    }

    /** The versions admission resolved, fixed at admission (never re-resolved from the filesystem). */
    public java.util.Set<String> versions() {
        java.util.Set<String> v = new java.util.TreeSet<>();
        byKey.values().forEach(e -> v.add(e.version()));
        return Collections.unmodifiableSet(v);
    }

    @Override
    public LoadableResource getResource(String name) {
        Entry e = byFilename.get(name);
        return e == null ? null : new Resource(e);
    }

    @Override
    public Collection<LoadableResource> getResources(String prefix, String[] suffixes) {
        List<LoadableResource> out = new ArrayList<>();
        for (Entry e : byFilename.values()) {
            if (!e.filename().startsWith(prefix)) {
                continue;
            }
            for (String s : suffixes) {
                if (e.filename().endsWith(s)) {
                    out.add(new Resource(e));
                    break;
                }
            }
        }
        return out;
    }

    private static final class Resource extends LoadableResource {
        private final Entry entry;
        private final byte[] bytes;

        Resource(Entry entry) {
            this.entry = entry;
            this.bytes = entry.bytes();
        }

        @Override
        public Reader read() {
            return new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8);
        }

        @Override
        public String getAbsolutePath() {
            return SCHEME + entry.key();
        }

        @Override
        public String getAbsolutePathOnDisk() {
            return SCHEME + entry.key();
        }

        @Override
        public String getFilename() {
            return entry.filename();
        }

        @Override
        public String getRelativePath() {
            return entry.filename();
        }
    }
}
