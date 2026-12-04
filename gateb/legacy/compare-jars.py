#!/usr/bin/env python3
"""TEST-ONLY (D4-39 CW-7, GB-IR-07). Read-only comparison of two builds of the same legacy JAR.

Classifies every difference between JAR A and JAR B (Spring Boot executable JARs, including the nested library JARs
under BOOT-INF/lib, compared recursively) as one of:
  PACKAGING    - entry order, timestamps, compression method/level, ZIP extra fields or comments only (content equal);
  CONTENT      - an entry present in both with different uncompressed bytes (compiled or resource content);
  MEMBERSHIP   - an entry present in only one JAR;
and reports which content differences fall in META-INF metadata (build environment: Build-Jdk-Spec, Created-By,
pom.properties, etc.), in BOOT-INF/lib (dependency), or in BOOT-INF/classes (compiled application content).
Neither input is modified. Usage: compare-jars.py <A.jar> <B.jar>
"""
import hashlib
import io
import sys
import zipfile


def entries(data):
    z = zipfile.ZipFile(io.BytesIO(data))
    out = {}
    order = []
    for i in z.infolist():
        b = z.read(i.filename)
        out[i.filename] = (b, i)
        order.append(i.filename)
    return out, order


def area(name):
    if name.startswith('BOOT-INF/lib/'):
        return 'dependency'
    if name.startswith('BOOT-INF/classes/'):
        return 'application'
    if name.startswith('META-INF/') or name.endswith('.properties') and 'maven' in name:
        return 'build-metadata'
    if name.startswith('org/springframework/boot/loader/'):
        return 'boot-loader'
    return 'other'


def compare(a, b, prefix, report, depth=0):
    ea, oa = entries(a)
    eb, ob = entries(b)
    only_a = sorted(set(ea) - set(eb))
    only_b = sorted(set(eb) - set(ea))
    for n in only_a:
        report.append(('MEMBERSHIP', area(n), prefix + n, 'only in A'))
    for n in only_b:
        report.append(('MEMBERSHIP', area(n), prefix + n, 'only in B'))
    common = [n for n in oa if n in eb]
    if [n for n in oa if n in eb] != [n for n in ob if n in ea]:
        report.append(('PACKAGING', 'order', prefix or '(top)', 'entry order differs'))
    pk = {'time': 0, 'compress': 0, 'extra': 0, 'comment': 0}
    for n in common:
        ba, ia = ea[n]
        bb, ib = eb[n]
        if ba != bb:
            if n.endswith('.jar') and depth < 2:
                sub = []
                compare(ba, bb, prefix + n + '!/', sub, depth + 1)
                kinds = {k for k, *_ in sub}
                if kinds <= {'PACKAGING'}:
                    report.append(('PACKAGING', area(n), prefix + n, 'nested JAR differs in packaging only'))
                else:
                    report.append(('CONTENT', area(n), prefix + n, 'nested JAR content differs'))
                report.extend(sub)
            else:
                report.append(('CONTENT', area(n), prefix + n, 'sha256 A=%s B=%s' % (
                    hashlib.sha256(ba).hexdigest()[:16], hashlib.sha256(bb).hexdigest()[:16])))
            continue
        if ia.date_time != ib.date_time:
            pk['time'] += 1
        if ia.compress_type != ib.compress_type or ia.compress_size != ib.compress_size:
            pk['compress'] += 1
        if ia.extra != ib.extra:
            pk['extra'] += 1
        if ia.comment != ib.comment:
            pk['comment'] += 1
    for k, v in pk.items():
        if v:
            report.append(('PACKAGING', k, prefix or '(top)', '%d equal-content entries differ in %s' % (v, k)))


def main():
    a = open(sys.argv[1], 'rb').read()
    b = open(sys.argv[2], 'rb').read()
    print('A %s sha256=%s size=%d' % (sys.argv[1], hashlib.sha256(a).hexdigest(), len(a)))
    print('B %s sha256=%s size=%d' % (sys.argv[2], hashlib.sha256(b).hexdigest(), len(b)))
    report = []
    compare(a, b, '', report)
    summary = {}
    for kind, ar, *_ in report:
        summary[(kind, ar)] = summary.get((kind, ar), 0) + 1
    print('SUMMARY ' + ', '.join('%s/%s=%d' % (k, ar, n) for (k, ar), n in sorted(summary.items())) if report else 'SUMMARY identical')
    for r in report:
        print('\t'.join(r))
    if a == b:
        print('VERDICT byte-identical')
    elif all(k == 'PACKAGING' for k, *_ in report):
        print('VERDICT packaging-only differences (every entry has identical content)')
    else:
        areas = sorted({ar for k, ar, *_ in report if k != 'PACKAGING'})
        print('VERDICT content or membership differences in: ' + ', '.join(areas))


if __name__ == '__main__':
    main()
