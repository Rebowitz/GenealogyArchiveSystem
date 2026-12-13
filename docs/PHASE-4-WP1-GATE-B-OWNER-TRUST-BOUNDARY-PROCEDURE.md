# Phase 4 WP1 Gate B — owner trust-boundary verification procedure (D4-44 CP-05 §53–§54; refined by D4-45 CP-08 §42)

**Status: PREPARED — NOT PERFORMED. Read-only.**
- Nothing in this document has been executed against the live repository, account or host.
- The live trust boundary is **not verified** because this procedure exists.
- It authorizes nothing. In particular, it does not authorize any of the following:
  - a change to a GitHub variable, permission, credential or host security setting;
  - an operative digest;
  - guest enrolment;
  - an authority medium;
  - persistent authority.
- AU-9 NOT AUTHORIZED. Gate B UNACCEPTED. Gate C NOT AUTHORIZED. WP2 HOLD.

**Revision (D4-45 CP-08).**
- The D4-44 version is retrievable as `git show d993004:docs/PHASE-4-WP1-GATE-B-OWNER-TRUST-BOUNDARY-PROCEDURE.md`.
- This revision addresses the fourteen observations of the D4-44 independent review ("Owner trust procedure, all 14 items"). §6 maps each observation to the change.
- The credential position of item 12 is prepared separately in
  `docs/PHASE-4-WP1-GATE-B-CREDENTIAL-SEPARATION-DECISION-NOTE.md`.
- Builder-corrected, pending independent review.

**What it verifies.** The procedure lets the owner independently check the assumptions of the existing host authority
channel:
- `gateb/src/gateb/guard/OwnerDigestChannel.java`: the D4-43 §24/§25 trust boundary;
- `gateb/vm/README.md`, "Authority trust boundary".

That channel admits the following:
- the persistent-preparation record digest from the repository variable `GAS_GATEB_PV_APPROVED`;
- since D4-44 CP-02, the retention-receipt digest from `GAS_GATEB_RETENTION_APPROVED`.

It reads both variables of `Rebowitz/GenealogyArchiveSystem` on `github.com`, through the fixed client
`C:\Program Files\GitHub CLI\gh.exe`, and only when the client is authenticated as `Rebowitz`.

The guard reads the client configuration only from `<user.home>\AppData\Roaming\GitHub CLI\config.yml`, and it
refuses when `APPDATA` is not `<user.home>\AppData\Roaming`. It refuses, at every use:
- an unadmitted client chain;
- the caller overrides of `OwnerDigestChannel.OVERRIDES`;
- a transport-redirecting configuration;
- a login other than `Rebowitz`;
- a variable reply that is not exactly one digest.

The guard **cannot** establish any of the following:
- who else can write the variables;
- whether the owner's credential on the host can write them;
- whether the host and its operators are the approved ones.

This procedure is how the owner establishes those facts. **No single GitHub API query identifies every principal that
can write a repository variable.** The writer population is assembled from several sources (item 3). If it cannot be
completed, the result is NOT ESTABLISHED, never an assumed empty set.

**Rules for the whole procedure:**
- **Where to run.** Run every command from an ordinary PowerShell window on the approved host, unless the step says owner device or web UI.
- **Order of checks.** Items 8 and 9 (client image and chain) are performed **before** any command invokes `gh.exe`, including `gh --version`. If either is not ESTABLISHED, no later `gh` command is run.
- **Capture only sanitized output.**
  - Every command below is written to print only the named fields.
  - **Do not** redirect whole command output (`*>`, `Tee-Object`, `Start-Transcript`) into the evidence file. A blanket capture can carry a credential in a remote URL, a configuration value or an error message.
  - Copy each sanitized line into the evidence file by hand, or by redirecting only the sanitized pipeline shown.
- **Never** run any of the following:
  - `gh auth token`;
  - `gh auth status --show-token`;
  - `gh config get` for a key not named here;
  - `git config --list`;
  - `git credential fill`.
- **Never** print `hosts.yml`.
- **Never** paste a token, password, recovery code, credential content or an unredacted credential-bearing URL into evidence.
- **Refusal.** A step whose expected observation is not obtained is a **refusal condition** (§3). Record it, and do not proceed to any persistent stage.
- **NOT APPLICABLE.** Use it only for a conditional check whose condition is recorded as absent, with the attributable reason (for example, item 4's organization checks when item 1 records `owner_type=User`).

Abbreviations used in the commands below:
- `$gh = 'C:\Program Files\GitHub CLI\gh.exe'`;
- `$R = 'Rebowitz/GenealogyArchiveSystem'`;
- `$RID = <numeric repository id recorded at item 1>`.

## 1. Checklist (14 items)

| # | What | Command or interface | Expected observation | Kind |
|---|---|---|---|---|
| 1 | Exact repository: name, numeric id, owner type; sanitized remotes | (a) `& $gh api --hostname github.com repos/$R --jq '[.full_name,.id,.owner.login,.owner.id,.owner.type,.visibility] \| @tsv'`; (b) `& $gh api --hostname github.com repositories/$RID --jq .full_name` (the id resolves to the same repository); (c) remotes, credentials stripped: `git -C <clone> remote -v \| ForEach-Object { $_ -replace '://[^/@\s]+@', '://<redacted>@' }` | **Pinned values:** `full_name`, the numeric repository `id`, `owner.login`, the numeric `owner.id` and `owner.type` (`User` or `Organization`) are recorded and compared with the values recorded at the first observation. The id survives renames and transfers; a name match with a different id is a refusal. Every remote names the same repository, and no userinfo is printed. | read-only |
| 2 | Authoritative variable channel | `& $gh api --hostname github.com repos/$R/actions/variables --paginate --jq '.variables[] \| [.name,.updated_at] \| @tsv'` | Names and timestamps only (values are not needed here). `GAS_GATEB_PV_APPROVED` and `GAS_GATEB_RETENTION_APPROVED` are either absent (no authority exists; the expected state now) or present with an `updated_at` the owner recognises. The guard reads only this repository-level endpoint. Organization and environment variables of the same name are not consulted and do not substitute for it. A later value is associated with an approved digest only by the owner, independently (§5 step 4). | read-only |
| 3 | Every principal that can write the variables | Assembled; **no single query is complete**. (a) the access requirement: the current GitHub REST documentation for repository variables ([docs](https://docs.github.com/en/rest/actions/variables)), recorded with the URL and the date read: the role required, and for fine-grained tokens and GitHub Apps the **Variables** repository permission (write to create or update; read only to read); (b) direct and team access: `& $gh api --hostname github.com repos/$R/collaborators --paginate --jq '.[] \| [.login,.id,.role_name] \| @tsv'` with `affiliation` `direct` and `outside`; `repos/$R/teams` (organization only), each team expanded through `orgs/<org>/teams/<slug>/members --paginate` including child teams; (c) `repos/$R/invitations --jq '.[] \| [.invitee.login,.permissions] \| @tsv'`; (d) custom and inherited roles (organization only): organization custom repository roles and base permission, from **Organization → Settings → Roles / Member privileges**; (e) app and token grants: **Repository → Settings → GitHub Apps** (installed apps with repository access and their Variables permission); account **Settings → Applications** (Installed GitHub Apps, Authorized GitHub Apps, Authorized OAuth Apps); **Settings → Developer settings → Personal access tokens** (classic: any `repo` scope can write variables; fine-grained: Variables write on this repository); (f) deploy keys (**Repository → Settings → Deploy keys**) recorded as not variable-capable; (g) Actions: whether a workflow's `GITHUB_TOKEN` (or any secret a workflow holds) can write repository variables, confirmed by the owner from the current documentation and the repository's workflow permission settings, with URL and date. | The owner lists every collaborator, team member (expanded), invitation, custom-role holder, organization owner, app installation, OAuth grant and token that meets (a). Each is known to and approved by the owner. Anything not enumerable to the owner's satisfaction makes item 3 **NOT ESTABLISHED**. | owner UI, documentation and read-only API |
| 4 | Administration, by owner type | **If `owner_type=User`:** there is no organization layer. The account security pages are **Settings → Password and authentication** (two-factor enabled, recovery codes held offline) and **Settings → Sessions** (active sessions recognised). Organization items are then NOT APPLICABLE, with that reason. **If `owner_type=Organization`:** `& $gh api --hostname github.com orgs/<org>/members?role=admin --paginate --jq '.[] \| [.login,.id] \| @tsv'`; `orgs/<org>/outside_collaborators --paginate`; security managers and custom organization roles; **Organization → Settings → Member privileges, Roles, Third-party access** (the OAuth app access policy and the GitHub App installation policy: [docs](https://docs.github.com/en/organizations/managing-programmatic-access-to-your-organization/limiting-oauth-app-and-github-app-access-requests-and-installations)); **Personal access tokens** policy and the pending requests; any enterprise owner of the organization. | Every person or app with administrative, delegated or inherited administration is known and approved. Organization evidence requires organization-owner UI access. Without it item 4 is **NOT ESTABLISHED**. | owner UI |
| 5 | Independent owner approval: controlled device and named host operators | Owner statement in the evidence file, naming: (a) the approval device (a device the owner controls, not the approved host), recorded by a non-secret label and the web session or credential it uses; (b) the credential used there to set a variable, and that it is not stored on the host; (c) each named host operator (person and Windows account SID), and that none can use the approval credential. | The statement is supported by items 3, 6 and 12. A written statement alone does not remove a credential capability: if item 12 finds that the host credential can write variables, item 5 records the boundary as owner-operated (decision note option A) and not as independent approval. | owner statement, corroborated |
| 6 | Authenticated account, observed as the guard observes it | In a fresh PowerShell process whose environment passes item 11, with `APPDATA` equal to `$env:USERPROFILE\AppData\Roaming`: `& $gh api --hostname github.com user --jq '[.login,.id] \| @tsv'` (the guard's own query), then `& $gh auth status --hostname github.com 2>&1 \| Select-String -Pattern 'Logged in to\|account\|Token scopes\|Active account' \| ForEach-Object { $_.Line -replace '(gh[opsur]_\|github_pat_)[A-Za-z0-9_]+', '<redacted>' }` (no `--show-token`) | Exactly one `github.com` account, `Rebowitz`, with the numeric user id recorded. For a classic or OAuth token the scopes are shown. A fine-grained token shows none, so the owner records its repository selection and permissions from that token's UI page (owner device). | read-only, plus owner UI |
| 7 | Approved host and operators, groups resolved | `hostname`; `(Get-CimInstance Win32_ComputerSystemProduct).UUID`; `whoami /user`; membership with nesting resolved: `foreach ($g in 'S-1-5-32-544','S-1-5-32-578') { ([ADSI]"WinNT://./$((New-Object Security.Principal.SecurityIdentifier $g).Translate([Security.Principal.NTAccount)).Value.Split('\')[-1]),group").Invoke('Members') \| ForEach-Object { $p = [ADSI]$_; '{0}\t{1}\t{2}' -f $g, $p.Path, (New-Object Security.Principal.SecurityIdentifier($p.objectSid.Value, 0)).Value } }`; for every member that is a group (local or domain), its members recursively (domain: `Get-ADGroupMember -Recursive`, or the domain administrator's export); `(Get-CimInstance Win32_ComputerSystem).PartOfDomain`; delegated rights: `secedit /export /areas USER_RIGHTS /cfg <owner-held path>` lines `SeBackupPrivilege`, `SeRestorePrivilege`, `SeTakeOwnershipPrivilege`, `SeDebugPrivilege`, `SeImpersonatePrivilege`, `SeLoadDriverPrivilege`, `SeSecurityPrivilege` (SIDs only) | Host name and hardware UUID approved by the owner. Every resolved member of Administrators (S-1-5-32-544) and Hyper-V Administrators (S-1-5-32-578), and every holder of those rights, is an approved host operator, recorded by SID. A domain-joined host whose domain groups cannot be resolved is NOT ESTABLISHED. | read-only |
| 8 | Exact protected client image: signature and digest **before execution** | `Get-FileHash -Algorithm SHA256 -LiteralPath 'C:\Program Files\GitHub CLI\gh.exe'`; `Get-AuthenticodeSignature -LiteralPath 'C:\Program Files\GitHub CLI\gh.exe' \| Format-List Status,StatusMessage,@{n='Signer';e={$_.SignerCertificate.Subject}},@{n='Thumbprint';e={$_.SignerCertificate.Thumbprint}},@{n='Timestamp';e={$_.TimeStamperCertificate.Subject}}`; `(Get-Item -LiteralPath 'C:\Program Files\GitHub CLI\gh.exe').VersionInfo.ProductVersion` (read from the file, without executing it). Only after items 8 and 9 hold: `& $gh --version`. Upstream comparison, where possible: on the owner device, download the release archive of that version, verify it against the release `checksums.txt`, extract `gh.exe` and compare its SHA-256. | Signature `Valid`; the signer subject identifies GitHub, Inc.; thumbprint, digest and version recorded. The recorded digest pins this host's binary from now on; a later change needs an owner-recorded update. The upstream comparison is recorded as MATCHES, DIFFERS or NOT PERFORMED (the MSI-installed image may not be byte-comparable to the archive member). | read-only |
| 9 | Protected origin and parent chain | `foreach ($p in 'C:\Program Files\GitHub CLI\gh.exe','C:\Program Files\GitHub CLI','C:\Program Files','C:\') { $i = Get-Item -LiteralPath $p -Force; $a = Get-Acl -LiteralPath $p; "$p`t$($a.GetOwner([Security.Principal.SecurityIdentifier]).Value)`t$($a.Sddl)`t$($i.Attributes)`t$($i.LinkType)" }`; also `(Get-Item -LiteralPath 'C:\Program Files\GitHub CLI\gh.exe').FullName` and `fsutil fsinfo volumeinfo C:` (volume, not a substituted or mapped drive) | Every owner is SYSTEM, Administrators or TrustedInstaller. No other principal holds write, append, delete, delete-child, change-permission or take-ownership rights, directly or by inheritance (each inherited ACE is read from the SDDL). The one exception: `C:\` may allow Authenticated Users to add subdirectories (create, without replacement or delete). There is no `ReparsePoint` attribute and no link type. The path is the exact one the guard fixes. This is the guard's own rule, recorded independently. | read-only |
| 10 | Client configuration root and endpoint restrictions | Root: `"$env:USERPROFILE\AppData\Roaming\GitHub CLI"` (the guard's root) and `$env:APPDATA` (must equal `$env:USERPROFILE\AppData\Roaming`). Selected safe settings only: `foreach ($k in 'git_protocol','http_unix_socket','prompt','editor') { "$k=$(& $gh config get $k --host github.com)" }` (values of these keys only). Host names only: `Select-String -LiteralPath "$env:USERPROFILE\AppData\Roaming\GitHub CLI\hosts.yml" -Pattern '^(\S+):' \| ForEach-Object { $_.Matches[0].Groups[1].Value }`. Credential presence as a Boolean: `Select-String -Quiet -LiteralPath "<same>\hosts.yml" -Pattern 'oauth_token'`. No other key, value or file content is read. | The configuration root is the guard's. `http_unix_socket` is empty. The only configured host is `github.com`. The token-location Boolean is recorded (`False` when the token is in the Windows credential store). | read-only |
| 11 | Overrides, and the process that performs the observation | Names only: `$o = 'GH_HOST','GH_TOKEN','GITHUB_TOKEN','GH_ENTERPRISE_TOKEN','GITHUB_ENTERPRISE_TOKEN','GH_CONFIG_DIR','XDG_CONFIG_HOME','GH_REPO','GH_PATH','GH_DEBUG','DEBUG','GODEBUG','HTTP_PROXY','HTTPS_PROXY','ALL_PROXY','NO_PROXY','SSL_CERT_FILE','SSL_CERT_DIR'; foreach ($s in 'Process','User','Machine') { foreach ($k in $o) { if ([Environment]::GetEnvironmentVariable($k,$s)) { "$s $k SET" } } }`; compare `$o` with `OwnerDigestChannel.OVERRIDES` at the commit to be used (`git show <commit>:gateb/src/gateb/guard/OwnerDigestChannel.java`, the `OVERRIDES` list) and record the commit; process provenance: `$PID`, `(Get-Process -Id $PID).Path`, its signature, and the parent `(Get-CimInstance Win32_Process -Filter "ProcessId=$PID").ParentProcessId` with that process's image path | No output from the names check. The list equals the guard's list at the recorded commit (any difference is resolved before use). The observing shell is the signed system PowerShell started by the recorded operator. Values are never printed. | read-only |
| 12 | Separation between authority creation and invocation | Decision note (`PHASE-4-WP1-GATE-B-CREDENTIAL-SEPARATION-DECISION-NOTE.md`). Read and write ability of the host credential: item 6's scopes or fine-grained permissions against item 3(a). Who can obtain the host credential: item 7's operators (an administrator of the host can read the logged-on user's credential store), plus every other owner credential present on the host (`cmdkey /list` target names only, recorded as names; Git Credential Manager entries by target name; `git config --get-all credential.helper` per clone and globally). | The owner records which option of the decision note applies and its evidence. If any credential obtainable on the host can write repository variables, creation and invocation are separated **by procedure only**: the boundary is owner-operated (option A) and requires demonstrated exclusive custody. Retention approval for destructive cleanup is then not treated as independent. A receipt approval must be made by the owner through the owner's own authenticated session. | owner statement, corroborated |
| 13 | Evidence: sanitized, external, digested | §2 format | The evidence file contains logins, numeric ids, digests, SIDs, SDDL, timestamps, documentation URLs and dates, and Booleans only. It contains no token, password, recovery code, `hosts.yml` content, credential-bearing URL, `gh auth token` output or arbitrary configuration value. It is stored outside the repository and the guest, and its SHA-256 is recorded by the owner on the owner device. | owner |
| 14 | Refusal and unresolved status | §3 | Every item 1–13 is ESTABLISHED, or NOT APPLICABLE with its attributable condition. Otherwise the stage does not proceed. Incomplete principal, writer or operator enumeration is **UNRESOLVED** (recorded as NOT ESTABLISHED), never ESTABLISHED by default. | owner |

## 2. Evidence format

Create one UTF-8 text file per observation, named `OWNER-TRUST-<yyyymmddThhmmssZ>.txt`. Store it outside the
repository and outside every guest, with the owner's records. Record its SHA-256 on the owner device. The later
authorization record cites that digest if the owner relies on the file.

```
OWNER-TRUST-OBSERVATION/2
observed_utc=<ISO-8601 UTC>
observer=<owner login> owner_user_id=<numeric>; host_operators=<name=SID, ...>
approval_device=<non-secret label>
repository=Rebowitz/GenealogyArchiveSystem id=<numeric id> owner_login=<login> owner_id=<numeric> owner_type=<User|Organization>
guard_commit=<commit whose OwnerDigestChannel was compared at item 11>
gh_sha256=<digest> gh_signer_thumbprint=<thumbprint> gh_version=<version>
item=<1..14> result=<ESTABLISHED|NOT ESTABLISHED|NOT APPLICABLE> reason=<text; mandatory for NOT APPLICABLE>
  command=<exact command, or UI path such as "Settings > Collaborators and teams">
  observation=<sanitized output only, or a description of the UI page with the date>
  documentation=<URL and date read, where used>
...
statement_5=<owner text>
statement_12=<owner text: the option of the decision note that applies, and its evidence>
writer_population=<COMPLETE|UNRESOLVED>
operator_population=<COMPLETE|UNRESOLVED>
credentials_disclosed=none
classification=OWNER TRUST-BOUNDARY OBSERVATION — NOT GATE B EVIDENCE — AUTHORIZES NOTHING
```

## 3. Refusal conditions

Do not proceed to any persistent stage, and record NOT ESTABLISHED, when any of the following holds:
- **Repository.** The repository name, numeric id, owner id or owner type differs from the recorded values.
- **Writers.** The writer population (item 3) or the operator population (item 7) is UNRESOLVED.
- **Approval.** A principal, team member, custom-role holder, app installation, OAuth grant or token that can write repository variables is not known to and approved by the owner.
- **Missing evidence.** The owner cannot obtain the organization or account evidence of items 3 and 4.
- **Account.** The host client is authenticated as anyone but `Rebowitz`, or more than one `github.com` account is configured.
- **Client.** The `gh.exe` signature is not valid, its digest changed without an owner-recorded update, or its chain fails item 9. Items 8 and 9 must pass before any `gh` invocation.
- **Configuration.** The configuration root is not the guard's, any override variable of item 11 is set at any level, the override list differs from the guard's, or the configuration redirects the transport.
- **Host.** The host, a resolved administrator, a Hyper-V administrator or a holder of a listed right is not approved.
- **Disclosure.** The evidence would require disclosing a credential or capturing an unsanitized output.
- **Separation.** Item 12 records independent approval while a credential obtainable on the host can write repository variables.
- **Variables.** Any approval variable exists that the owner did not set, or has an `updated_at` the owner does not recognise.

## 4. Read-only now versus a future owner observation

| Readable now, read-only (commands in §1) | Needs the owner's own UI, documentation or statement |
|---|---|
| Items 1, 2, 7, 8, 9, 10, 11, the login and id of item 6, and the API parts of items 3 and 4 | Item 3's documentation, custom roles, app, OAuth and token grants; item 4's organization or account pages; item 5; the fine-grained token settings of item 6; item 12; item 13 signoff |

The builder has not performed any item. These items were not run because they observe the owner's live account and
host security, and recording them as evidence is the owner's decision. Manufactured-data verification of the
sanitizing patterns is recorded in §7.

## 5. Minimum remaining owner actions before a separately authorized admission-only persistent stage

1. Perform items 1–14 and keep the evidence file (§2). Every item must be ESTABLISHED or attributably NOT APPLICABLE.
2. Decide and record the item-12 credential position (decision note, option A, B or C).
3. Record the separate owner authorization naming the admission-only stage. Its prerequisites include:
   - the D4-45 builder corrections independently reviewed;
   - the protected application directory, strict resource admission and schedule binding of the Revision 5 D item 8;
   - the approved media identities;
   - the enrolment receipt procedure (`docs/PHASE-4-WP1-GATE-B-ENROLMENT-EVIDENCE-PROCEDURE.md`).
4. Only then, under that authorization:
   - prepare the record bytes and the companion schedule;
   - compute their digests on the owner device;
   - set `GAS_GATEB_PV_APPROVED` from the approval device.

   That stage is not commissioned or performed here.

## 6. D4-44 independent observations and their disposition (D4-45 CP-08)

| Item | Independent observation (summary) | Change in this revision |
|---|---|---|
| 1 | Pin numeric repository id and owner type; redact credential-bearing remotes | Numeric repository and owner ids pinned, with resolution by id; remotes printed through a userinfo-redacting filter |
| 2 | Names and timestamps suffice; owner associates values independently | Values not read here; association stated in §5 step 4 |
| 3 | Expand groups, custom roles, inherited rights, app installations and token grants; no single query is complete | Teams expanded with child teams; invitations, custom and base roles, repository apps, account apps, OAuth and tokens, deploy keys and `GITHUB_TOKEN` addressed; explicit "no single query"; UNRESOLVED rule |
| 4 | Distinguish personal and organization ownership; paginate; delegated administration and policy | Split by owner type; NOT APPLICABLE with reason for User; organization admins, outside collaborators, security managers, custom roles, app/OAuth/PAT policies and enterprise owners |
| 5 | Record independently controlled approval device and named host operators; a statement does not remove capability | Approval device, approval credential and operators by SID named; tied to item 12's finding |
| 6 | Same sanitized process context as the guard; fine-grained UI supplements scopes | Fresh process passing item 11 with the guard's `APPDATA`; the guard's own `user` query; scope lines token-redacted |
| 7 | Resolve nested or domain groups and delegated rights | Recursive membership by SID, domain resolution, security-relevant user rights |
| 8 | Check image, signature and digest before invoking even the version command; upstream comparison where applicable | Version read from file metadata; `gh --version` only after items 8–9; upstream archive comparison recorded |
| 9 | Native owner/DACL/reparse; inherited mutation, delete-child, replacement; actual path | Owner by SID, full SDDL including inherited ACEs, link type, volume check; enumerated rights |
| 10 | Selected safe settings and host names only; credential presence as a Boolean; confirm guard config root | Root fixed to the guard's; four named keys only; host names; Boolean |
| 11 | Compare with the guard's options; include process provenance | Compared with `OVERRIDES` at a recorded commit; shell image, signature and parent recorded |
| 12 | Determine Variables read/write and who can obtain the host credential; owner's own authenticated receipt approval | Decision note; credential capability and custody evidence; receipt approval only from the owner's own session |
| 13 | Sanitized external storage with digest; blanket redirection can leak | Blanket capture forbidden; external storage, owner-device digest |
| 14 | Incomplete enumeration stays unresolved; NOT APPLICABLE only with an attributable reason | UNRESOLVED fields in §2; refusal in §3; NOT APPLICABLE rule in the general rules |

## 7. Manufactured-data verification (D4-45 CP-08)

The sanitizing expressions of items 1 and 6 were checked against manufactured strings only:
- **Item 1.** `https://x-access-token:ghs_FAKE@github.com/o/r.git (fetch)` becomes `https://<redacted>@github.com/o/r.git (fetch)`.
  A remote without userinfo is unchanged.
- **Item 6.** Manufactured status lines containing `gho_FAKE0123` and `github_pat_FAKE_01` print `<redacted>`; the login line is unchanged.

No live command, account, credential, variable or host setting was observed or changed.
