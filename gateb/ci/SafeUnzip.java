import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * TEST-ONLY (D4-43 CP-02, D4-42-IR-01). Safe extraction of the APPROVED Maven distribution archive with the job's own
 * JDK (java.util.zip plus explicit central-directory parsing), replacing the external {@code unzip} on Windows runners.
 * No dependency beyond the JDK.
 * <p>
 * <b>extract</b> {@code <archive> <expected-sha256> <fresh-destination> <top-directory> <manifest-out> <required...>}
 * <ol>
 *   <li>Reads the archive ONCE into memory and requires its SHA-256 to equal the expected digest. Every later step works on
 *       these exact authenticated bytes, never on the file again.</li>
 *   <li>Admits the archive structure before writing anything. The end-of-central-directory record must be unique and
 *       exact, with no trailing data, single disk, no ZIP64. Every central entry is checked for: a safe relative name
 *       under {@code <top-directory>/} (no absolute or drive path, backslash, {@code ..} or {@code .} segment, colon,
 *       control character, Windows reserved device name, or segment ending in a dot or space); a regular file or
 *       directory only (Unix mode {@code S_IFLNK} and other types, and the DOS reparse-point attribute, refused); no
 *       encryption; stored or deflated only. Names must be unique exactly and case-insensitively, with no file/directory
 *       prefix collision. The local headers, read in sequence, must name the same entries with the same CRC and
 *       sizes.</li>
 *   <li>Extracts into a destination that must NOT exist (created fresh). Files are written with CREATE_NEW, so nothing is
 *       overwritten or followed. Every target resolves inside the destination. CRC-32 and size are checked against the
 *       central directory.</li>
 *   <li>Completeness: every central entry was written, every required relative path exists, and the manifest (SHA-256 of
 *       every extracted file, as read from the authenticated bytes) is written.</li>
 * </ol>
 * <b>verify</b> {@code <directory> <manifest>}: the installed tree must contain exactly the manifest's files with those
 * digests, and no link or other object. This binds the installed distribution to the admitted archive before it runs.
 * <p>
 * Output: one line {@code SAFE-UNZIP RESULT class=OK|ARCHIVE|UNSAFE|EXTRACTION|INCOMPLETE|VERIFY ...}. Exit 0 only for
 * OK.
 */
public final class SafeUnzip {

    /** A refusal with its failure class. */
    public static final class Refused extends Exception {
        final String cls;

        Refused(String cls, String message) {
            super(message);
            this.cls = cls;
        }
    }

    record Central(String name, int flags, int method, long crc, long compressed, long size, int versionMadeBy,
                   long external, long localOffset) {
        boolean directory() {
            return name.endsWith("/");
        }
    }

    private static final Pattern RESERVED = Pattern.compile("(?i)(con|prn|aux|nul|com[0-9¹²³]|lpt[0-9¹²³])(\\..*)?");

    public static void main(String[] args) {
        try {
            String r = switch (args.length > 0 ? args[0] : "") {
                case "extract" -> {
                    if (args.length < 6) {
                        throw new Refused("USAGE", "extract <archive> <sha256> <destination> <top> <manifest> <required...>");
                    }
                    byte[] bytes = Files.readAllBytes(Path.of(args[1]));
                    List<String> required = List.of(args).subList(6, args.length);
                    yield extract(bytes, args[2], Path.of(args[3]), args[4], Path.of(args[5]), required);
                }
                case "verify" -> {
                    if (args.length != 3) {
                        throw new Refused("USAGE", "verify <directory> <manifest>");
                    }
                    yield verify(Path.of(args[1]), Path.of(args[2]));
                }
                default -> throw new Refused("USAGE", "extract | verify");
            };
            System.out.println("SAFE-UNZIP RESULT class=OK " + r);
        } catch (Refused e) {
            System.out.println("SAFE-UNZIP RESULT class=" + e.cls + " " + e.getMessage());
            System.exit(1);
        } catch (IOException | RuntimeException e) {
            System.out.println("SAFE-UNZIP RESULT class=EXTRACTION " + e);
            System.exit(1);
        }
    }

    static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Extraction of authenticated bytes (see the class comment). Returns a summary. */
    public static String extract(byte[] bytes, String expectedSha256, Path destination, String top, Path manifest,
                                 List<String> required) throws Refused, IOException {
        String actual = sha256(bytes);
        if (!actual.equals(expectedSha256)) {
            throw new Refused("ARCHIVE", "archive SHA-256 " + actual + " is not the expected " + expectedSha256);
        }
        if (!top.matches("[A-Za-z0-9][A-Za-z0-9._-]*")) {
            throw new Refused("USAGE", "top directory " + top + " is not a plain name");
        }
        List<Central> entries = admit(bytes, top);
        Path dest = destination.toAbsolutePath().normalize();
        if (Files.exists(dest, LinkOption.NOFOLLOW_LINKS)) {
            throw new Refused("EXTRACTION", "destination " + dest + " already exists (a fresh destination is required)");
        }
        Files.createDirectory(dest);
        Map<String, String> digests = new TreeMap<>();
        long total = 0;
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            for (Central c : entries) {
                ZipEntry e = z.getNextEntry();
                if (e == null || !e.getName().equals(c.name())) {
                    throw new Refused("UNSAFE", "local entry " + (e == null ? "<end>" : e.getName()) + " does not match central entry " + c.name());
                }
                Path target = dest.resolve(c.name()).normalize();
                if (!target.startsWith(dest) || target.equals(dest)) {
                    throw new Refused("UNSAFE", "entry " + c.name() + " resolves outside the destination");
                }
                if (c.directory()) {
                    makeDirectories(dest, target);
                    continue;
                }
                makeDirectories(dest, target.getParent());
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                CRC32 crc = new CRC32();
                long n = 0;
                try (OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    byte[] buf = new byte[65536];
                    for (int k; (k = z.read(buf)) > 0; ) {
                        out.write(buf, 0, k);
                        md.update(buf, 0, k);
                        crc.update(buf, 0, k);
                        n += k;
                    }
                } catch (FileAlreadyExistsException x) {
                    throw new Refused("UNSAFE", "entry " + c.name() + " would replace an existing object");
                }
                if (n != c.size() || crc.getValue() != c.crc()) {
                    throw new Refused("ARCHIVE", "entry " + c.name() + " size/CRC " + n + "/" + Long.toHexString(crc.getValue())
                            + " differs from the central directory " + c.size() + "/" + Long.toHexString(c.crc()));
                }
                digests.put(c.name().substring(top.length() + 1), HexFormat.of().formatHex(md.digest()));
                total += n;
            }
            if (z.getNextEntry() != null) {
                throw new Refused("UNSAFE", "the local entries continue beyond the central directory");
            }
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        } catch (java.util.zip.ZipException e) {
            throw new Refused("ARCHIVE", "malformed entry data: " + e.getMessage());
        }
        Path root = dest.resolve(top);
        for (String r : required) {
            Path p = root.resolve(r).normalize();
            if (!p.startsWith(root) || !Files.exists(p, LinkOption.NOFOLLOW_LINKS)) {
                throw new Refused("INCOMPLETE", "required " + top + "/" + r + " is missing after extraction");
            }
        }
        StringBuilder m = new StringBuilder();
        digests.forEach((k, v) -> m.append(v).append("  ").append(k).append('\n'));
        Files.writeString(manifest, m, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return "archive_sha256=" + actual + " entries=" + entries.size() + " files=" + digests.size() + " bytes=" + total
                + " destination=" + root;
    }

    private static void makeDirectories(Path dest, Path dir) throws IOException, Refused {
        Path rel = dest.relativize(dir);
        Path cur = dest;
        for (Path part : rel) {
            cur = cur.resolve(part);
            if (Files.exists(cur, LinkOption.NOFOLLOW_LINKS)) {
                BasicFileAttributes a = Files.readAttributes(cur, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (!a.isDirectory() || a.isSymbolicLink() || a.isOther()) {
                    throw new Refused("UNSAFE", cur + " is not an ordinary directory");
                }
            } else {
                Files.createDirectory(cur);
            }
        }
    }

    /** Structural admission of the whole archive before anything is written. */
    static List<Central> admit(byte[] b, String top) throws Refused {
        ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        int eocd = -1;
        for (int i = b.length - 22; i >= Math.max(0, b.length - 22 - 65535); i--) {
            if (bb.getInt(i) == 0x06054b50) {
                if (eocd != -1) {
                    throw new Refused("ARCHIVE", "more than one end-of-central-directory record");
                }
                eocd = i;
            }
        }
        if (eocd < 0) {
            throw new Refused("ARCHIVE", "no end-of-central-directory record (malformed or truncated)");
        }
        int disk = u16(bb, eocd + 4), cdDisk = u16(bb, eocd + 6), onDisk = u16(bb, eocd + 8), count = u16(bb, eocd + 10);
        long cdSize = u32(bb, eocd + 12), cdOffset = u32(bb, eocd + 16);
        int commentLength = u16(bb, eocd + 20);
        if (eocd + 22 + commentLength != b.length) {
            throw new Refused("ARCHIVE", "data after the end-of-central-directory record (or truncated comment)");
        }
        if (disk != 0 || cdDisk != 0 || onDisk != count || count == 0xFFFF || cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) {
            throw new Refused("ARCHIVE", "multi-disk or ZIP64 archives are not admitted");
        }
        if (cdOffset + cdSize != eocd) {
            throw new Refused("ARCHIVE", "central directory bounds do not meet the end record (malformed or truncated)");
        }
        List<Central> out = new ArrayList<>();
        Set<String> exact = new HashSet<>();
        Set<String> folded = new HashSet<>();
        int p = (int) cdOffset;
        for (int i = 0; i < count; i++) {
            if (p + 46 > eocd || bb.getInt(p) != 0x02014b50) {
                throw new Refused("ARCHIVE", "central directory entry " + i + " is malformed");
            }
            int madeBy = u16(bb, p + 4), flags = u16(bb, p + 8), method = u16(bb, p + 10);
            long crc = u32(bb, p + 16), csize = u32(bb, p + 20), size = u32(bb, p + 24);
            int nl = u16(bb, p + 28), xl = u16(bb, p + 30), cl = u16(bb, p + 32);
            long external = u32(bb, p + 38), local = u32(bb, p + 42);
            if (p + 46 + nl + xl + cl > eocd) {
                throw new Refused("ARCHIVE", "central directory entry " + i + " overruns the directory");
            }
            String name = new String(b, p + 46, nl, StandardCharsets.UTF_8);
            Central c = new Central(name, flags, method, crc, csize, size, madeBy, external, local);
            entry(c, top);
            if (local >= cdOffset || local + 30 > cdOffset || bb.getInt((int) local) != 0x04034b50) {
                throw new Refused("ARCHIVE", "entry " + name + " has no local header at its recorded offset");
            }
            if (!exact.add(name)) {
                throw new Refused("UNSAFE", "duplicate entry " + name);
            }
            String f = name.toLowerCase(Locale.ROOT);
            if (!folded.add(f)) {
                throw new Refused("UNSAFE", "entry " + name + " collides case-insensitively with another entry");
            }
            out.add(c);
            p += 46 + nl + xl + cl;
        }
        if (p != eocd) {
            throw new Refused("ARCHIVE", "central directory size disagrees with its entries");
        }
        for (Central c : out) { // a file may not also be a directory prefix of another entry
            if (!c.directory() && folded.stream().anyMatch(o -> o.startsWith(c.name().toLowerCase(Locale.ROOT) + "/"))) {
                throw new Refused("UNSAFE", "entry " + c.name() + " is both a file and a directory prefix");
            }
        }
        return out;
    }

    private static void entry(Central c, String top) throws Refused {
        String n = c.name();
        if (n.isEmpty() || n.startsWith("/") || n.indexOf('\\') >= 0 || n.indexOf(':') >= 0) {
            throw new Refused("UNSAFE", "entry name " + printable(n) + " is absolute, has a drive, a backslash or a colon");
        }
        if (!n.startsWith(top + "/")) {
            throw new Refused("UNSAFE", "entry " + printable(n) + " is outside the expected " + top + "/");
        }
        for (int i = 0; i < n.length(); i++) {
            if (n.charAt(i) < 0x20 || n.charAt(i) == 0x7f) {
                throw new Refused("UNSAFE", "entry name " + printable(n) + " has a control character");
            }
        }
        String body = c.directory() ? n.substring(0, n.length() - 1) : n;
        for (String seg : body.split("/", -1)) {
            if (seg.isEmpty() || seg.equals(".") || seg.equals("..") || seg.endsWith(".") || seg.endsWith(" ")
                    || RESERVED.matcher(seg).matches() || seg.matches(".*[<>\"|?*].*")) {
                throw new Refused("UNSAFE", "entry " + printable(n) + " has an unsafe path segment '" + printable(seg) + "'");
            }
        }
        if ((c.flags() & 0x1) != 0 || (c.flags() & 0x40) != 0) {
            throw new Refused("UNSAFE", "entry " + n + " is encrypted");
        }
        if (c.method() != 0 && c.method() != 8) {
            throw new Refused("UNSAFE", "entry " + n + " uses unsupported compression method " + c.method());
        }
        int host = c.versionMadeBy() >>> 8;
        long unixMode = (c.external() >>> 16) & 0xFFFF;
        if (host == 3 && unixMode != 0) { // Unix host: the file type bits are authoritative
            long type = unixMode & 0170000;
            if (type == 0120000) {
                throw new Refused("UNSAFE", "entry " + n + " is a symbolic link");
            }
            if (type != 0 && type != 0100000 && type != 0040000) {
                throw new Refused("UNSAFE", "entry " + n + " has unsupported file type " + Long.toOctalString(type));
            }
            if ((type == 0040000) != c.directory() && type != 0) {
                throw new Refused("UNSAFE", "entry " + n + " type disagrees with its name");
            }
        }
        if ((c.external() & 0x400) != 0) {
            throw new Refused("UNSAFE", "entry " + n + " carries the reparse-point attribute");
        }
        if (c.directory() && (c.size() != 0 || c.compressed() > 2)) {
            throw new Refused("UNSAFE", "directory entry " + n + " carries data");
        }
    }

    /** The installed tree equals the manifest exactly (see the class comment). */
    public static String verify(Path dir, Path manifest) throws Refused, IOException {
        Map<String, String> want = new LinkedHashMap<>();
        for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
            if (!line.matches("[0-9a-f]{64}  .+")) {
                throw new Refused("VERIFY", "manifest line is malformed: " + printable(line));
            }
            want.put(line.substring(66), line.substring(0, 64));
        }
        Map<String, String> have = new TreeMap<>();
        List<String> problems = new ArrayList<>();
        Path root = dir.toAbsolutePath().normalize();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                BasicFileAttributes a = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                String rel = root.relativize(p).toString().replace('\\', '/');
                if (a.isSymbolicLink() || a.isOther()) {
                    problems.add(rel + " is a link or other object");
                } else if (a.isRegularFile()) {
                    try (InputStream in = Files.newInputStream(p, LinkOption.NOFOLLOW_LINKS)) {
                        have.put(rel, sha256(in.readAllBytes()));
                    }
                }
            }
        }
        for (var e : want.entrySet()) {
            String h = have.remove(e.getKey());
            if (h == null) {
                problems.add(e.getKey() + " is missing");
            } else if (!h.equals(e.getValue())) {
                problems.add(e.getKey() + " differs from the admitted archive");
            }
        }
        // The wrapper's own marker file (mvnw.url) is written by the bootstrap after extraction and is expected.
        have.remove("mvnw.url");
        have.keySet().forEach(k -> problems.add(k + " is not part of the admitted archive"));
        if (!problems.isEmpty()) {
            throw new Refused("VERIFY", String.join("; ", problems.subList(0, Math.min(5, problems.size())))
                    + (problems.size() > 5 ? " (+" + (problems.size() - 5) + " more)" : ""));
        }
        return "verified files=" + want.size() + " directory=" + root;
    }

    private static int u16(ByteBuffer b, int i) {
        return Short.toUnsignedInt(b.getShort(i));
    }

    private static long u32(ByteBuffer b, int i) {
        return Integer.toUnsignedLong(b.getInt(i));
    }

    private static String printable(String s) {
        StringBuilder o = new StringBuilder();
        for (char ch : s.toCharArray()) {
            o.append(ch < 0x20 || ch == 0x7f ? String.format("\\x%02x", (int) ch) : String.valueOf(ch));
        }
        return o.toString();
    }
}
