# Shakedown artifacts — owner preservation list (HARNESS SHAKEDOWN — NOT GATE B EVIDENCE)

D4-38 part A. These are the raw records of the non-evidentiary shakedowns listed in [`RUNS.md`](RUNS.md). They are **not Gate B evidence** and must be kept apart from any formal Gate B evidence directory.

**Why this list exists.** Downloading a GitHub Actions artifact requires an authenticated GitHub account, even for a public repository. The builder's session had no GitHub CLI and was not permitted to use the stored git credential for API calls, so it could read only public metadata (names, sizes, expiry and the SHA-256 digest GitHub records for each artifact zip). Nothing was downloaded. Retrieval needs the owner's own signed-in GitHub session.

**Retention.** Every artifact below expires about 90 days after its run (dates in the table). Retrieve before then.

**Recommended local location** (outside formal evidence; not committed unless the owner decides so):
`test-evidence/gate-b-shakedown/artifacts/<request>/<artifact name>.zip` in a local clone, or any owner-controlled archive folder with the same structure.

**How to retrieve and verify (owner).**
1. Open the run URL while signed in to GitHub; in *Artifacts*, download each artifact (a `.zip`). Alternatively, with the GitHub CLI signed in: `gh run download <run id> --repo Rebowitz/GenealogyArchiveSystem --dir <folder>` (this unpacks; keep the zip too if wanted).
2. Verify the downloaded zip against the digest GitHub recorded (table column *zip SHA-256*):
   - Windows PowerShell: `(Get-FileHash -Algorithm SHA256 .\<artifact>.zip).Hash.ToLower()`
   - Linux/macOS: `sha256sum <artifact>.zip`
   The value must equal the digest after `sha256:`. A mismatch means the file is not the recorded artifact.
3. Inside each `gateb-shakedown-<cell>` artifact, every run directory carries its own SHA-256 manifest written by the harness; check it with `sha256sum -c` (Linux) or compare `Get-FileHash` per file (Windows).
4. The `gateb-legacy-artifacts` artifact of a run holds the AU-6 legacy JARs that run used and their `SHA256SUMS`; the expected JAR digests are in `gateb/legacy/AU-6-artifacts.txt`.

**Priority 1** is the run whose artifacts record the substantive P1 observations (GAS-GB-PREP-009).

| Priority | Request | Run | Artifact | Size (bytes) | Expires | zip SHA-256 (GitHub) |
|---|---|---|---|---|---|---|
| 1 — final P1 observations (P1 5 Linux clock step; P1 1–3, 5 Windows cross-account); P2 3/4 Windows | sd-20261202-07 | [46821231227](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46821231227) | `gateb-legacy-artifacts` | 57468852 | 2027-03-02 | `sha256:d6ec1c24e57c89b0445abf242292fc269affb582ab82e7c6f81493725c7f1f6f` |
| 1 — final P1 observations (P1 5 Linux clock step; P1 1–3, 5 Windows cross-account); P2 3/4 Windows | sd-20261202-07 | [46821231227](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46821231227) | `gateb-shakedown-L16` | 66308 | 2027-03-02 | `sha256:9ab011cd4e9add2ea32be5c35b08bc3f410a73d7f7165f28317c3d07cf8aade5` |
| 1 — final P1 observations (P1 5 Linux clock step; P1 1–3, 5 Windows cross-account); P2 3/4 Windows | sd-20261202-07 | [46821231227](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46821231227) | `gateb-shakedown-L18` | 66343 | 2027-03-02 | `sha256:4ae521e0f834f4bac9ac6d581fc2f7098b64b09c537ee8694ef5c13c81dda942` |
| 1 — final P1 observations (P1 5 Linux clock step; P1 1–3, 5 Windows cross-account); P2 3/4 Windows | sd-20261202-07 | [46821231227](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46821231227) | `gateb-shakedown-W16` | 66204 | 2027-03-02 | `sha256:1ddc770f6a3335780b4690bacc665049abeabf04714356d4cd4f485ba523945e` |
| 1 — final P1 observations (P1 5 Linux clock step; P1 1–3, 5 Windows cross-account); P2 3/4 Windows | sd-20261202-07 | [46821231227](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46821231227) | `gateb-shakedown-W18` | 66200 | 2027-03-02 | `sha256:ae05e2cac36112925b83480c4768e889e916c5bf341d8b67f76c497199b6e999` |
| 2 — earlier P1 observations | sd-20261202-04 | [46803483057](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46803483057) | `gateb-legacy-artifacts` | 57468852 | 2027-03-02 | `sha256:5eb9289bd801d03f763ba94b6748fdb861069b612027b22f975374822fa1bc08` |
| 2 — earlier P1 observations | sd-20261202-04 | [46803483057](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46803483057) | `gateb-shakedown-L16` | 45765 | 2027-03-02 | `sha256:e2dd836bf69b77eea59395cbd7b0aa15153b487875a52382923902ea7602891f` |
| 2 — earlier P1 observations | sd-20261202-04 | [46803483057](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46803483057) | `gateb-shakedown-L18` | 45737 | 2027-03-02 | `sha256:622ef9f3ce361a147ab80271b1b7162b37610a4617b5c2b863ed9417bdb1e156` |
| 2 — earlier P1 observations | sd-20261202-04 | [46803483057](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46803483057) | `gateb-shakedown-W16` | 44227 | 2027-03-02 | `sha256:628323c0771653ce0381baf3fdbd8dd31a033b7cb51e852b9dfd071bdae97509` |
| 2 — earlier P1 observations | sd-20261202-04 | [46803483057](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46803483057) | `gateb-shakedown-W18` | 44374 | 2027-03-02 | `sha256:a9d8e3c1427a0be8d986649c6b7b7491fefdcabf8831baaed1fcc9e6c543028f` |
| 2 — earlier P1 observations | sd-20261202-06 | [46810309897](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46810309897) | `gateb-legacy-artifacts` | 57468852 | 2027-03-02 | `sha256:283354edfaf8a6c944f751d3966dd45abee28de3f3ad02b580adff666c82af36` |
| 2 — earlier P1 observations | sd-20261202-06 | [46810309897](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46810309897) | `gateb-shakedown-L16` | 52361 | 2027-03-02 | `sha256:09d561b5320e841f7fb6178665236e726f99413f77b600f7ef442b01fbfe806c` |
| 2 — earlier P1 observations | sd-20261202-06 | [46810309897](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46810309897) | `gateb-shakedown-L18` | 8593 | 2027-03-02 | `sha256:a254f91841d0a396ec484d95f5deeee0ee81298349e2c45b1cf5795c84e3bf73` |
| 2 — earlier P1 observations | sd-20261202-06 | [46810309897](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46810309897) | `gateb-shakedown-W16` | 50544 | 2027-03-02 | `sha256:1264a8c54fcc5af42a37ffe7ef7266a7e799ac240e1ac6794b2569bf724b5faa` |
| 2 — earlier P1 observations | sd-20261202-06 | [46810309897](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46810309897) | `gateb-shakedown-W18` | 50603 | 2027-03-02 | `sha256:b81367694dcda730da7f516589824a24a02d7d6db0b6d94a3c1400be3cae2874` |
| 2 — PREP-010 confirmed; Proof 2 | sd-20261203-09 | [47052469299](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47052469299) | `gateb-legacy-artifacts` | 57468852 | 2027-03-03 | `sha256:e9160bb4482e599a44d1c000f02c56d3f4ebf6de7713a52f7f49d7dc5850194e` |
| 2 — PREP-010 confirmed; Proof 2 | sd-20261203-09 | [47052469299](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47052469299) | `gateb-shakedown-L16` | 119746 | 2027-03-03 | `sha256:9c949d30aac79338ab9b6368ffe0e91be24d86ab8a9e500d600907658b37983e` |
| 2 — PREP-010 confirmed; Proof 2 | sd-20261203-09 | [47052469299](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47052469299) | `gateb-shakedown-L18` | 119535 | 2027-03-03 | `sha256:452e44204913c4b19d46fbed98d6b81ea5cbbe1e198e8dfd3080f7e2b9e99250` |
| 2 — PREP-010 confirmed; Proof 2 | sd-20261203-09 | [47052469299](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47052469299) | `gateb-shakedown-W16` | 118194 | 2027-03-03 | `sha256:9da12b2506588218108cb48117eca4f7a15f2cd1059c9dd11e71e44fd0fa81af` |
| 2 — PREP-010 confirmed; Proof 2 | sd-20261203-09 | [47052469299](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47052469299) | `gateb-shakedown-W18` | 118097 | 2027-03-03 | `sha256:94af3bac17122a7b43c3bd4c35269223b28ed653a542259094912ffdf8b157fc` |
| 3 | sd-20261201-01 | [46791959764](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46791959764) | `gateb-legacy-artifacts` | 57468852 | 2027-03-02 | `sha256:0a413306a3962f685e26e2a83bf167b3389bde50b152e237f848fd7aaca0e3d5` |
| 3 | sd-20261201-01 | [46791959764](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46791959764) | `gateb-shakedown-L18` | 775489 | 2027-03-02 | `sha256:19846b2c4e39f2fa76fd4c36c9b03fde2dfdacc3b39673379765f8caedd55af5` |
| 3 | sd-20261201-01 | [46791959764](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46791959764) | `gateb-shakedown-W16` | 679148 | 2027-03-02 | `sha256:691717a602efaa12d1a45176e43cbf485202ad68f0ef8dbf71af51b230353816` |
| 3 | sd-20261201-01 | [46791959764](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46791959764) | `gateb-shakedown-W18` | 667499 | 2027-03-02 | `sha256:84c2815894df105e01234bb070fa1e59e97923d9588d34906d58370088185f91` |
| 3 | sd-20261201-03 | [46797799951](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46797799951) | `gateb-legacy-artifacts` | 57468852 | 2027-03-02 | `sha256:e2100cf5aa9c722757241bdee4f389d9c40a46d8d0399c443be0002cafb92432` |
| 3 | sd-20261201-03 | [46797799951](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46797799951) | `gateb-shakedown-L16` | 26301 | 2027-03-02 | `sha256:e0128b9ce7d8e7891556c44f75ae493ef039037da448ce0630b188df4f3b1d65` |
| 3 | sd-20261201-03 | [46797799951](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46797799951) | `gateb-shakedown-L18` | 26339 | 2027-03-02 | `sha256:9c2b6d7437cbb314a1faa7ca92ef6dd0c0f1cf97acb780f718d6d7642e0b8de4` |
| 3 | sd-20261201-03 | [46797799951](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46797799951) | `gateb-shakedown-W16` | 27571 | 2027-03-02 | `sha256:52c58c4a82df4dff8e4658cccfbf58442e07e56d63b4403f554ca621436c0804` |
| 3 | sd-20261201-03 | [46797799951](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46797799951) | `gateb-shakedown-W18` | 27621 | 2027-03-02 | `sha256:1e7fc2f7696deeea9ca66bb4b2afa896169942eaea9ab99ecb2e11b133720dbd` |
| 3 — Proof 1 / 12.1 / F-O (PREP-010 first observed) | sd-20261203-08 | [47049107643](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47049107643) | `gateb-legacy-artifacts` | 57468852 | 2027-03-03 | `sha256:7817bdd2479631b4f6730f4f7922253be3e7074f282c3a1872333866e06cdefe` |
| 3 — Proof 1 / 12.1 / F-O (PREP-010 first observed) | sd-20261203-08 | [47049107643](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47049107643) | `gateb-shakedown-L16` | 77302 | 2027-03-03 | `sha256:5387b75ac4a4c38f1410b60e73bfa662883b260b5038a4ba3909e64492419946` |
| 3 — Proof 1 / 12.1 / F-O (PREP-010 first observed) | sd-20261203-08 | [47049107643](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47049107643) | `gateb-shakedown-L18` | 76971 | 2027-03-03 | `sha256:5dcef5e549b5b9333bdfb40156df6c2786f90453c68a21a927f400f8f796a540` |
| 3 — Proof 1 / 12.1 / F-O (PREP-010 first observed) | sd-20261203-08 | [47049107643](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47049107643) | `gateb-shakedown-W16` | 76807 | 2027-03-03 | `sha256:c0ad86b5a4530a1587be4ff9a407aedf7df8c5b16abbc9e9d43c27bd04e2ee58` |
| 3 — Proof 1 / 12.1 / F-O (PREP-010 first observed) | sd-20261203-08 | [47049107643](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/47049107643) | `gateb-shakedown-W18` | 76830 | 2027-03-03 | `sha256:e7d5f53c4c356b14b991e170829644db00f987d070e026dfbafae11e3b76a4f8` |
| 3 | sd-20261201-02 | [46794028337](https://github.com/Rebowitz/GenealogyArchiveSystem/actions/runs/46794028337) | `gateb-legacy-artifacts` | 57468852 | 2027-03-02 | `sha256:7a107bde45c0996ef533e84198cc2c0441dbdba7d55428fcf7aefe6531bb2182` |

Runs with no artifact: sd-20261201-01 L16 (cell failed before upload), sd-20261201-02 (shakedown jobs skipped), sd-20261202-05 (superseded and cancelled before the cells ran). Runs after sd-20261203-09 are listed in `RUNS.md` with their run identifiers; their artifacts follow the same pattern and retention.


## D4-42 cohort (2026-12-10) — owner preservation instructions (HARNESS SHAKEDOWN — NOT GATE B EVIDENCE)

The D4-42 cohort is a **separate cohort**: `RETRIEVAL-INVENTORY-D4-42.csv` (column `cohort` = `D4-42`) lists
sd-20261210-32…37, with:
- **21 artifacts, 240,132,408 bytes**, expiring 2027-03-10;
- one row for each run or attempt that produced no artifact (sd-34 cancelled while pending; sd-36 L18 runner lost;
  sd-37 attempt 1 Windows prepare).

Retrieval needs the owner's own signed-in GitHub session.

**Preservation instructions (owner):**
1. **Keep the cohort apart.** Store it as its own cohort, for example
   `F:\Claude\GenealogyArchiveSystem\Gate-B-Shakedown-Archive\D4-42\<request>\<artifact>-<artifact_id>.zip`.
   - Do not mix it with the 131 preserved ZIPs (1,635,645,200 bytes). The builder did not touch them.
   - Do not mix it with formal Gate B evidence.
   - Two artifacts share the name `gateb-shakedown-W18` in run 48494695805 (attempts 1 and 2), so the artifact id must
     be part of the file name.
2. **Download each artifact id.** For example, `gh api repos/Rebowitz/GenealogyArchiveSystem/actions/artifacts/<artifact_id>/zip > <file>.zip`.
   `gh run download` unpacks, and it merges same-named artifacts of different attempts, so it is not suitable here.
3. **Verify each ZIP** against `github_sha256`, using `Get-FileHash -Algorithm SHA256` or `sha256sum`. Then verify each
   run directory's `MANIFEST.sha256` inside it.
4. **Record a preservation CSV** beside the cohort, with request, run, attempt, artifact id, stored path, bytes and
   SHA-256, as was done for D4-41.
5. **Priority:**
   - **1:** sd-20261210-37 L18 and W18 (final code); sd-20261210-36 W16 and L16 (placement controls; final Linux
     before the last harness change).
   - **2:** sd-20261210-35 L18, W16 and W18 (FC-02 controls; first Windows restoration).
   - **3:** the adverse and infrastructure-lost records of sd-33, sd-35, sd-36 and sd-37. These are preserved, never
     discarded.
