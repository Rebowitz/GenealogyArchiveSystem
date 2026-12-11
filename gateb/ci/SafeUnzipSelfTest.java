import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/**
 * TEST-ONLY (D4-43 CP-02, D4-42-IR-01). Inert synthetic archives that exercise the INNER extraction controls of
 * {@link SafeUnzip}. Each archive is built byte by byte here, and SafeUnzip is given that archive's own digest. The
 * approved distribution's outer digest admission (in bootstrap-maven.sh) would refuse every one of them before
 * extraction, so this separately attributable path is the only way to reach the inner controls. Production digest
 * admission is not weakened: the bootstrap passes only the approved digest. The archives contain only short text.
 * <p>
 * Usage: {@code SafeUnzipSelfTest <scratch-directory> [<approved-archive> <approved-sha256>]}. The approved archive, when
 * given, is also extracted (positive control) and its installed copy tampered with (verify control).
 */
public final class SafeUnzipSelfTest {

    record E(String name, byte[] data, int method, int unixMode, int flags, long dos, String localName) {
        static E file(String n, String d) {
            return new E(n, d.getBytes(StandardCharsets.UTF_8), 8, 0100644, 0, 0, null);
        }

        static E dir(String n) {
            return new E(n, new byte[0], 0, 040755, 0, 0x10, null);
        }

        E mode(int m) {
            return new E(name, data, method, m, flags, dos, localName);
        }

        E withFlags(int f) {
            return new E(name, data, method, unixMode, f, dos, localName);
        }

        E withMethod(int m) {
            return new E(name, data, m, unixMode, flags, dos, localName);
        }

        E withDos(long d) {
            return new E(name, data, method, unixMode, flags, d, localName);
        }

        E local(String n) {
            return new E(name, data, method, unixMode, flags, dos, n);
        }
    }

    static byte[] zip(List<E> entries) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream cd = new ByteArrayOutputStream();
        for (E e : entries) {
            byte[] stored = e.method == 8 ? deflate(e.data) : e.data;
            CRC32 crc = new CRC32();
            crc.update(e.data);
            byte[] name = e.name.getBytes(StandardCharsets.UTF_8);
            byte[] lname = (e.localName == null ? e.name : e.localName).getBytes(StandardCharsets.UTF_8);
            int offset = out.size();
            le32(out, 0x04034b50); le16(out, 20); le16(out, e.flags | 0x800); le16(out, e.method); le16(out, 0); le16(out, 0x21);
            le32(out, (int) crc.getValue()); le32(out, stored.length); le32(out, e.data.length);
            le16(out, lname.length); le16(out, 0); out.writeBytes(lname); out.writeBytes(stored);
            le32(cd, 0x02014b50); le16(cd, (3 << 8) | 20); le16(cd, 20); le16(cd, e.flags | 0x800); le16(cd, e.method);
            le16(cd, 0); le16(cd, 0x21); le32(cd, (int) crc.getValue()); le32(cd, stored.length); le32(cd, e.data.length);
            le16(cd, name.length); le16(cd, 0); le16(cd, 0); le16(cd, 0); le16(cd, 0);
            le32(cd, (int) (((long) e.unixMode << 16) | e.dos)); le32(cd, offset); cd.writeBytes(name);
        }
        int cdOffset = out.size();
        out.writeBytes(cd.toByteArray());
        le32(out, 0x06054b50); le16(out, 0); le16(out, 0); le16(out, entries.size()); le16(out, entries.size());
        le32(out, cd.size()); le32(out, cdOffset); le16(out, 0);
        return out.toByteArray();
    }

    static byte[] deflate(byte[] in) {
        Deflater d = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        d.setInput(in);
        d.finish();
        byte[] buf = new byte[in.length + 64];
        int n = d.deflate(buf);
        d.end();
        return Arrays.copyOf(buf, n);
    }

    static void le16(ByteArrayOutputStream o, int v) {
        o.write(v & 0xff); o.write((v >>> 8) & 0xff);
    }

    static void le32(ByteArrayOutputStream o, int v) {
        le16(o, v & 0xffff); le16(o, (v >>> 16) & 0xffff);
    }

    static final String T = "apache-maven-3.9.11";
    static int failures = 0;
    static int cases = 0;

    static List<E> good() {
        return new ArrayList<>(List.of(E.dir(T + "/"), E.dir(T + "/bin/"), E.file(T + "/bin/mvn", "#!/bin/sh\necho synthetic\n"),
                E.file(T + "/bin/mvn.cmd", "@echo synthetic\r\n"), E.dir(T + "/lib/"), E.file(T + "/lib/a.jar", "jar")));
    }

    static void expect(Path base, String id, String cls, byte[] archive, String digest, String... required) throws Exception {
        cases++;
        Path dest = base.resolve("x-" + id);
        Path manifest = base.resolve("m-" + id + ".sha256");
        String got;
        String detail;
        try {
            detail = SafeUnzip.extract(archive, digest, dest, T, manifest, List.of(required.length == 0 ? new String[]{"bin/mvn"} : required));
            got = "OK";
        } catch (SafeUnzip.Refused r) {
            got = r.cls;
            detail = r.getMessage();
        }
        boolean wrote = Files.exists(manifest);
        boolean ok = got.equals(cls) && (cls.equals("OK") == wrote);
        if (!ok) {
            failures++;
        }
        System.out.println("SAFE-UNZIP-SELFTEST " + id + " " + (ok ? "PASS" : "FAIL") + " expect=" + cls + " got=" + got + " :: " + detail);
    }

    static void expect(Path base, String id, String cls, List<E> entries) throws Exception {
        byte[] z = zip(entries);
        expect(base, id, cls, z, SafeUnzip.sha256(z));
    }

    public static void main(String[] args) throws Exception {
        Path base = Path.of(args[0]).toAbsolutePath();
        Files.createDirectories(base);
        expect(base, "positive-synthetic", "OK", good());
        byte[] g = zip(good());
        expect(base, "tampered-digest", "ARCHIVE", g, "0".repeat(64));
        expect(base, "malformed", "ARCHIVE", "this is not a zip archive at all".getBytes(StandardCharsets.UTF_8),
                SafeUnzip.sha256("this is not a zip archive at all".getBytes(StandardCharsets.UTF_8)));
        byte[] trunc = Arrays.copyOf(g, g.length - 9);
        expect(base, "truncated", "ARCHIVE", trunc, SafeUnzip.sha256(trunc));
        byte[] trailing = Arrays.copyOf(g, g.length + 4);
        expect(base, "trailing-data", "ARCHIVE", trailing, SafeUnzip.sha256(trailing));
        List<E> l;
        l = good(); l.add(E.file(T + "/../escape", "x")); expect(base, "parent-traversal", "UNSAFE", l);
        l = good(); l.add(E.file("/" + T + "/abs", "x")); expect(base, "absolute-path", "UNSAFE", l);
        l = good(); l.add(E.file("C:/" + T + "/drive", "x")); expect(base, "drive-path", "UNSAFE", l);
        l = good(); l.add(E.file(T + "\\bin\\backslash", "x")); expect(base, "backslash", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/ads:stream", "x")); expect(base, "alternate-stream", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/CON", "x")); expect(base, "reserved-name", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/trailingdot.", "x")); expect(base, "trailing-dot", "UNSAFE", l);
        l = good(); l.add(E.file("other-top/x", "x")); expect(base, "outside-top", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/mvn", "#!/bin/sh\necho second\n")); expect(base, "duplicate", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/MVN", "x")); expect(base, "case-collision", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/lib/a.jar/inner", "x")); expect(base, "file-directory-prefix", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/link", "/etc/passwd").mode(0120777)); expect(base, "symlink-member", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/fifo", "").mode(0010644)); expect(base, "special-member", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/rp", "x").withDos(0x400)); expect(base, "reparse-attribute", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/enc", "x").withFlags(1)); expect(base, "encrypted", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/bz", "x").withMethod(12)); expect(base, "unsupported-method", "UNSAFE", l);
        l = good(); l.add(E.file(T + "/bin/x", "x").local(T + "/bin/y")); expect(base, "local-central-mismatch", "UNSAFE", l);
        l = good(); l.remove(2); expect(base, "incomplete", "INCOMPLETE", l);
        // a pre-existing destination (an executable already in place there) is refused; nothing is written into it
        Path pre = base.resolve("x-preexisting-destination");
        Files.createDirectories(pre.resolve(T).resolve("bin"));
        Files.writeString(pre.resolve(T).resolve("bin").resolve("mvn"), "#!/bin/sh\necho PLANTED\n");
        expect(base, "preexisting-destination", "EXTRACTION", g, SafeUnzip.sha256(g));
        if (!Files.readString(pre.resolve(T).resolve("bin").resolve("mvn")).contains("PLANTED")) {
            failures++;
            System.out.println("SAFE-UNZIP-SELFTEST preexisting-destination FAIL: the planted file was changed");
        }
        // verify: the installed copy must equal the manifest exactly
        verifyCases(base, base.resolve("x-positive-synthetic").resolve(T), base.resolve("m-positive-synthetic.sha256"), "synthetic");
        if (args.length == 3) {
            byte[] approved = Files.readAllBytes(Path.of(args[1]));
            expect(base, "approved-distribution", "OK", approved, args[2], "bin/mvn", "bin/mvn.cmd", "boot", "lib", "conf/settings.xml");
            verifyCases(base, base.resolve("x-approved-distribution").resolve(T), base.resolve("m-approved-distribution.sha256"), "approved");
        }
        System.out.println("SAFE-UNZIP-SELFTEST " + cases + " cases, " + failures + " failure(s)");
        System.exit(failures == 0 ? 0 : 1);
    }

    static void verifyCases(Path base, Path tree, Path manifest, String label) throws Exception {
        cases++;
        String r = verifyResult(tree, manifest);
        boolean ok = r.equals("OK");
        System.out.println("SAFE-UNZIP-SELFTEST verify-" + label + " " + (ok ? "PASS" : "FAIL") + " expect=OK got=" + r);
        failures += ok ? 0 : 1;
        Path mvn = tree.resolve("bin").resolve("mvn");
        byte[] orig = Files.readAllBytes(mvn);
        Files.writeString(mvn, "#!/bin/sh\necho SUBSTITUTED\n");
        cases++;
        r = verifyResult(tree, manifest);
        ok = r.startsWith("VERIFY") && r.contains("differs");
        System.out.println("SAFE-UNZIP-SELFTEST verify-" + label + "-substituted " + (ok ? "PASS" : "FAIL") + " expect=VERIFY got=" + r);
        failures += ok ? 0 : 1;
        Files.write(mvn, orig);
        Path extra = tree.resolve("bin").resolve("extra");
        Files.writeString(extra, "x");
        cases++;
        r = verifyResult(tree, manifest);
        ok = r.startsWith("VERIFY") && r.contains("not part of the admitted archive");
        System.out.println("SAFE-UNZIP-SELFTEST verify-" + label + "-extra " + (ok ? "PASS" : "FAIL") + " expect=VERIFY got=" + r);
        failures += ok ? 0 : 1;
        Files.delete(extra);
    }

    static String verifyResult(Path tree, Path manifest) throws Exception {
        try {
            SafeUnzip.verify(tree, manifest);
            return "OK";
        } catch (SafeUnzip.Refused e) {
            return e.cls + " " + e.getMessage();
        }
    }
}
