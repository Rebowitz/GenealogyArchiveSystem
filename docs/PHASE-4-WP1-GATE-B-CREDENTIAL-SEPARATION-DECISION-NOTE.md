# Phase 4 WP1 Gate B — credential separation decision note (D4-45 CP-08 §43)

**Status: PREPARED FOR OWNER DECISION — NOTHING CHANGED.**
- No credential was created, changed, revoked, inspected or tested.
- No permission or GitHub variable was changed.
- The accepted trust model is unchanged. The operative trust boundary must be decided and verified by the owner before the affected persistent stage.
- AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD.
- Builder-prepared, pending independent review.

## 1. The problem

The host authority channel (`gateb/src/gateb/guard/OwnerDigestChannel.java`, `host(String variable)`) admits a digest
only when all of the following hold:
1. the fixed client `C:\Program Files\GitHub CLI\gh.exe` passes the chain rule;
2. the caller environment carries none of `OVERRIDES`, and `APPDATA` is the profile's;
3. `gh api --hostname github.com --method GET user --jq .login` returns exactly `Rebowitz`;
4. `gh api --hostname github.com --method GET repos/Rebowitz/GenealogyArchiveSystem/actions/variables/<name>` returns
   exactly that variable with one SHA-256 value.

The guard therefore requires a host credential **associated with the owner account**. It does not constrain what else
that credential can do.

**Procedural separation versus technical separation.** If the credential the host holds (or any other credential obtainable on the host,
trust procedure item 12) can create or update repository variables, then "the owner approves on the owner device; the
host only reads" is a **procedure**, not a technical boundary. An operator able to use the host credential could set
`GAS_GATEB_PV_APPROVED` or `GAS_GATEB_RETENTION_APPROVED` and then invoke the guard. Describing separate approval and
invocation steps does not establish independent approval.

## 2. What the GitHub documentation supports (as cited by the D4-44 independent review; not re-read live by the builder)

The D4-44 independent review cites the [REST API endpoints for GitHub Actions variables](https://docs.github.com/en/rest/actions/variables)
for distinct fine-grained **Variables read** and **Variables write** permissions. The builder's understanding of that
documentation, **to be confirmed by the owner from the current page**:
- **Repository variables.** Reading a repository variable with a fine-grained personal access token or a GitHub App requires the repository permission **Variables: read**. Creating or updating one requires **Variables: write**. Classic tokens and OAuth app tokens need the `repo` scope for either; `repo` therefore grants write.
- **`GET /user`.** It returns the authenticated user for a fine-grained token without any additional permission.

These statements were not fetched or tested in D4-45. The owner reads the current documentation, and records its URL and date, at the time of the decision
(trust procedure item 3(a)), because GitHub may change them. No live behaviour was tested.

## 3. Options

### Option A — owner-operated admission with demonstrated exclusive credential custody

- **What.** The owner operates the host. The host credential may be write-capable. The boundary is explicitly owner-operated: no one other than the owner can use any owner credential on the host.
- **Guard change.** None.
- **Evidence the owner must establish (trust procedure items 5, 7, 12):**
  - the owner is the only resolved administrator and Hyper-V administrator of the host, or every other one is excluded from the owner's logon session and credential store;
  - no other person holds the host's administrative credentials;
  - every owner credential present on the host is listed by target name: the gh token, Git Credential Manager entries and `cmdkey` targets;
  - the owner, and only the owner, invokes each stage.
- **What it does not provide.** Independent approval. Retention approval for destructive cleanup is the owner's own act, recorded as such, and not an independent check of the operator.
- **When suitable.** Single-person operation, which the present D4-44 model already assumes ("the owner and approved host administration").

### Option B — owner-associated fine-grained invocation credential, approval from a separate credential or device

- **What.** The host's `gh` is authenticated with a fine-grained personal access token **owned by `Rebowitz`**, with these limits:
  - repository access limited to `Rebowitz/GenealogyArchiveSystem` only;
  - repository permissions limited to **Variables: read** (plus the mandatory **Metadata: read**), and nothing else;
  - no account permissions;
  - a short expiry matching the stage.

  The owner approves digests (sets the variables) only from a different device or web session, with a credential never present on the host.
- **Guard compatibility.** Established from source and documentation only. Each guard query maps to the token as follows:
  - `GET /user`: returns `.login = Rebowitz` for a token owned by Rebowitz;
  - `GET repos/.../actions/variables/<name>`: needs Variables: read;
  - the chain, environment and configuration checks: unaffected.

  The token must be stored in `gh`'s own credential store (`gh auth login --with-token` from a file or pipe on the owner's instruction). It must **not** be supplied through `GH_TOKEN`/`GITHUB_TOKEN`, which the guard refuses.

  **No guard code change is required.** This is the smallest supported read-only invocation mechanism.
- **Additional host conditions:**
  - no other credential obtainable on the host can write the variables (trust procedure item 12): a workstation that also pushes to the repository with a `repo`-scoped or write-capable credential does not meet this;
  - Option B needs a host whose only owner credential is the read-only token.
- **What it provides.** Technical separation of approval from invocation, to the extent that the token's permissions and the absence of other credentials are verified. A host operator can read the variables but cannot set them.
- **Residual.**
  - A host administrator can still read the read-only token and impersonate reads. This leaks nothing secret, because the variables hold digests, not secrets.
  - The approval device and its credential become part of the trusted base.
  - The fine-grained token itself is created by the owner on the owner device. The builder has not created, tested or inspected one.
- **Manufactured-input verification (D4-45 CP-08).** The guard's pure parts were exercised with manufactured replies only (§4): a `Rebowitz` login reply and a single-digest variable reply are admitted, and every other reply shape is refused. Nothing about token permissions can be verified without a live credential. That verification is an owner action at trust procedure items 6 and 12.

### Option C — narrowly scoped alternate approval mechanism (only if A and B are unsuitable)

- **When.** Only if the owner needs independent approval and Option B cannot be operated, for example because no host can be kept free of write-capable owner credentials.
- **Shape (requirements only; not designed or implemented):**
  - approval is an owner signature over the exact record or receipt digest, made on the owner device with a key never present on the host;
  - the guard verifies it against a public key pinned in reviewed code, in place of (not in addition to) the variable read;
  - the signed statement binds the repository, the variable role (persistent-preparation or retention), the digest, the generation and an expiry;
  - replay and rollback are refused against the ledgered generation.
- **Cost.**
  - A change to the authority channel and to the accepted trust model.
  - A new key-custody procedure.
  - New controls.
  - A new independent review.
  - It is a material redesign of an accepted boundary and needs its own owner decision before any implementation.

## 4. Manufactured-input checks of the current guard (no live credential)

The guard's reply handling is pure and already covered by the existing self-checks (`OwnerDigestChannel.loginProblem`,
`classifyVariable`, `configProblems`, `environmentProblems`; SelfCheck FC-05/CP-04 groups):
- **Login.** `Rebowitz` is admitted and another login is refused (self-checked). An empty or multi-line reply is refused by the exact-equality rule (`loginProblem`, source inspection; not separately self-checked).
- **Variable.** The reply `<name>\t<64 lower-case hex>` is admitted. A missing variable, another name, or a value that is not exactly one digest is refused.
- **Environment.** `GH_TOKEN` or `GITHUB_TOKEN` in the caller environment is refused, so Option B's token cannot arrive through the environment.

These outcomes depend only on the reply text, not on the token type, which is why Option B needs no code change. They
were re-run as part of SelfCheck on the D4-45 head (see the D4-45 report).

## 5. Recommendation (builder; the decision is the owner's)

- **Admission-only stage.** Option A suffices if the owner operates the host alone and establishes exclusive custody. This matches the accepted model.
- **Evidence-bearing recording, export and especially retention approval for destructive cleanup.** Prefer Option B, on a host holding no write-capable owner credential, verified at trust procedure items 6 and 12.
- **Option C.** Only if B cannot be operated. It is a trust-model change requiring a separate decision.

Whichever option is chosen, the owner records it as `statement_12` in the trust-boundary evidence (§2 of the
procedure) before the affected stage.
