# Gate B feasibility prototype and harness — TEST-ONLY

Everything under `gateb/` is **test-only** prototype and harness material for the WP1 Architecture C Gate B
feasibility proofs (`docs/PHASE-4-WP1-GATE-B-PLAN.md` Revision 6, D4-36; preparation authorized by D4-37).

- It exists **only** on branch `phase-4-gate-b-feasibility` and is never merged into `phase-4`, `main` or an
  accepted tag (plan §4.2, D4-37 AU-3).
- It is **not** an implementation. Gate C is not authorized.
- It is **not** part of the production build: the root `pom.xml` does not compile `gateb/`, and the regular CI
  (`ci.yml`) never runs it. `gateb/` is built with plain `javac` (JDK 21, no dependencies) by
  `gateb/build.sh` / `gateb/build.ps1`.
- **No proof is executed by anything here unless AU-9 is recorded** (see
  `.github/workflows/gate-b-feasibility.yml` and `gateb/AU-9-GUARD.md`).

| Path | Content |
|---|---|
| `sql/migration/V9001…V90xx` | Test-only Flyway migrations, in a version range and location that cannot collide with production migrations (`src/main/resources/db/migration`, V0001…). Applied only to scratch databases. |
| `sql/harness/` | Harness-only SQL installed by the harness superuser in scratch clusters (barrier functions, role grant candidates). Never in a migration chain. |
| `src/gateb/...` | Dependency-free Java prototype and harness components. |
| `selfcheck/` | Pure-logic self-checks of harness evaluators on synthetic inputs. They run no proof, take no lock, start no subject process and open no database connection. |
| `vm/` | Owner-run setup instructions and scripts for the V-H persistence VMs (D4-37 AU-4, OD-R3 Option A). |

Naming rule: every Java type is in package `gateb.*`; every SQL object created by `gateb/sql` is prefixed `gateb_`
or is a column documented below as test-only.
