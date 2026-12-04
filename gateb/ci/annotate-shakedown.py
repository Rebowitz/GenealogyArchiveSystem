"""TEST-ONLY (D4-38). Publishes the sanitized shakedown observation summaries of one cell as workflow notice
annotations, so the run's observations can be read without downloading the artifact. Every annotation carries the
label HARNESS SHAKEDOWN - NOT GATE B EVIDENCE. Reads only SHAKEDOWN-OBSERVATIONS.txt files (no raw events).
At most 9 annotations per invocation (the per-step notice limit is 10); long content is truncated with a marker,
never dropped silently: the full record is in the uploaded artifact and the committed evidence.
Usage: python annotate-shakedown.py <cell> <shakedown-root>"""
import os
import sys

LABEL = "HARNESS SHAKEDOWN — NOT GATE B EVIDENCE"
LIMIT = 3800


def esc(s):
    return s.replace("%", "%25").replace("\r", "").replace("\n", "%0A")


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # Windows runners default to a legacy code page
    cell, root = sys.argv[1], sys.argv[2]
    lines = []
    for dirpath, _, files in os.walk(root):
        for f in sorted(files):
            if f == "SHAKEDOWN-OBSERVATIONS.txt":
                with open(os.path.join(dirpath, f), encoding="utf-8") as h:
                    for line in h.read().splitlines():
                        if "\t" in line:
                            lines.append(line)
    if not lines:
        print(f"::warning title={LABEL} {cell}::no shakedown observations were recorded")
        return
    # D4-39: one compact outcome line per case first (item | case | outcome), so every case's outcome is public even
    # when the detailed chunks exceed the per-step annotation limit.
    summary = "OUTCOMES: " + "; ".join(" | ".join(l.split(chr(9))[:3]) for l in lines)
    print(f"::notice title={LABEL} {cell} outcomes::{esc(summary[:LIMIT])}")
    chunks, cur = [], ""
    for line in lines:
        item = line.replace("\t", " | ")
        if len(item) > 1800:
            item = item[:1800] + " [truncated; full text in the artifact]"
        if len(cur) + len(item) + 1 > LIMIT:
            chunks.append(cur)
            cur = ""
        cur += item + "\n"
    if cur:
        chunks.append(cur)
    total = len(chunks)
    for i, c in enumerate(chunks[:8]):
        print(f"::notice title={LABEL} {cell} ({i + 1}/{total})::{esc(c)}")
    if total > 8:
        print(f"::warning title={LABEL} {cell}::{total - 8} further annotation(s) not shown; see the artifact")


if __name__ == "__main__":
    main()
