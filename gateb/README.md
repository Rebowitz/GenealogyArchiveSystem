# Gate B feasibility prototype and harness — TEST-ONLY

Everything under `gateb/` is **test-only** prototype and harness material for the WP1 Architecture C Gate B
feasibility proofs (`docs/PHASE-4-WP1-GATE-B-PLAN.md` Revision 6, D4-36; preparation authorized by D4-37).

- It exists **only** on branch `phase-4-gate-b-feasibility` and is never merged into `phase-4`, `main` or an
  accepted tag (plan §4.2, D4-37 AU-3).
- It is **not** an implementation. Gate C is not authorized.
- It is **not** part of the production build. `gateb/src` is built with plain `javac` (JDK 21, no dependencies) by
  `gateb/build.sh` / `gateb/build.ps1`. The Spring, Flyway and JDBC-dependent `gateb/harness` is compiled only by the
  root `pom.xml` profile **`gateb`** (`./mvnw -Pgateb -DskipTests test-compile`), as **test** sources into
  `target/test-classes`; the profile is inactive by default, so the regular build and CI (`ci.yml`) never compile it.
- The production-side prototype (`org.genealogyarchive.data.EffectOwnerTokens`, `OutermostTransactions`,
  `GatebPrototypeHooks`, `org.genealogyarchive.preservation.EffectIntervals` and the marked call sites) is **inert
  unless a Gate B harness installs it**; production startup never does, so the regular suite runs accepted behaviour.
- **No proof is executed by anything here except a released run**: the owner's attended approval of one identified
  GitHub run of a release commit (D4-49; D4-46 Assignment 44). The decision-level AU-9 authority is retired and
  refuses. See `.github/workflows/gate-b-feasibility.yml`, `gateb/AU-9-GUARD.md` and `gateb/FORMAL-RUN-PROCEDURE.md`.

| Path | Content |
|---|---|
| `sql/migration/V9001…V90xx` | Test-only Flyway migrations, in a version range and location that cannot collide with production migrations (`src/main/resources/db/migration`, V0001…). Applied only to scratch databases. |
| `sql/harness/` | Harness-only SQL installed by the harness superuser in scratch clusters (barrier functions, role grant candidates). Never in a migration chain. |
| `src/gateb/...` | Dependency-free Java prototype and harness components. |
| `selfcheck/` | Pure-logic self-checks of harness evaluators on synthetic inputs. They run no proof, take no lock, start no subject process and open no database connection. |
| `vm/` | Owner-run setup instructions and scripts for the V-H persistence VMs (D4-37 AU-4, OD-R3 Option A). |
| `harness/gateb/db` | `GatebFlyway` (authentic chain plus `sql/migration`); `MigrationWiringCheck` (non-proof). |
| `harness/gateb/maint` | Maintenance-tool prototype (contract §6.4–§7.6, §9.2; OD-5 dedicated-table stand-in). |
| `harness/gateb/run` | `GateBRunner` dispatcher (`--readiness` lists every item's runner state), `FrRunner`, `VhProbe`. `GateBRunner` is the only formal entry; it consumes the run's one-use release verdict first (`FrRunner` refuses). |
| `tools/` | Sysinternals Handle pin and its fail-closed fetch-and-verify script (GAS-GB-PREP-005). |
| `ci/`, `legacy/` | Proof-job helper (track_commit_timestamp) and the AU-6 legacy-artifact build script. |

Naming rule: every Java type is in package `gateb.*`; every SQL object created by `gateb/sql` is prefixed `gateb_`
or is a column documented below as test-only.
