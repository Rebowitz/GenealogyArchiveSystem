# Phase 4 WP1 Gate B — owner trust-boundary verification procedure (D4-44 CP-05 §53–§54)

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

**What it verifies.** The procedure lets the owner independently check the assumptions of the existing host authority
channel:
- `gateb/src/gateb/guard/OwnerDigestChannel.java`: the D4-43 §24/§25 trust boundary;
- `gateb/vm/README.md`, "Authority trust boundary".

That channel admits the following:
- the persistent-preparation record digest from the repository variable `GAS_GATEB_PV_APPROVED`;
- since D4-44 CP-02, the retention-receipt digest from `GAS_GATEB_RETENTION_APPROVED`.

It reads both variables of `Rebowitz/GenealogyArchiveSystem` on `github.com`, through the fixed client
`C:\Program Files\GitHub CLI\gh.exe`, and only when the client is authenticated as `Rebowitz`. The guard already
refuses, at every use, the following:
- an unadmitted client chain;
- caller endpoint, credential, configuration, transport or debug overrides;
- a transport-redirecting configuration;
- a login other than `Rebowitz`;
- a variable reply that is not exactly one digest.

The guard **cannot** establish who else can write the variables, whether the owner's credential on the host can write
them, or whether the host and its operators are the approved ones. This procedure is how the owner establishes those
facts.

**Rules for the whole procedure:**
- Run every command from an ordinary PowerShell window on the approved host, unless the step says owner device or web UI.
- Write the evidence file by hand or by redirecting the named command outputs.
- **Never** run `gh auth token` or `gh auth status --show-token`.
- **Never** print `hosts.yml`.
- **Never** paste a token, password, recovery code or credential content into evidence.
- A step whose expected observation is not obtained is a **refusal condition** (§3). Record it, and do not proceed to any
  persistent stage.

Abbreviations used in the commands below: `$gh = 'C:\Program Files\GitHub CLI\gh.exe'`, `$R = 'Rebowitz/GenealogyArchiveSystem'`.

## 1. Checklist (14 items)

| # | What | Command or interface | Expected observation | Kind |
|---|---|---|---|---|
| 1 | Exact repository | `& $gh api --hostname github.com repos/$R --jq '[.full_name,.id,.owner.login,.owner.type,.visibility,.html_url] \| @tsv'` and `git -C <clone> remote -v` | `full_name` = `Rebowitz/GenealogyArchiveSystem`; the numeric repository id recorded (it survives renames); owner type recorded (`User` or `Organization`); the clone's remotes point to the same repository | read-only |
| 2 | Authoritative variable channel | `& $gh api --hostname github.com repos/$R/actions/variables --paginate --jq '.variables[] \| [.name,.updated_at] \| @tsv'` | Lists the repository-level variables. `GAS_GATEB_PV_APPROVED` and `GAS_GATEB_RETENTION_APPROVED` are either absent (no authority exists; the expected state now) or present with an `updated_at` the owner recognises. The guard reads only this repository-level endpoint. Organization and environment variables of the same name are not consulted by the guard and do not substitute for it. | read-only |
| 3 | Principals who can modify the variable | (a) `& $gh api --hostname github.com repos/$R/collaborators --paginate --jq '.[] \| [.login,.role_name] \| @tsv'`; (b) `& $gh api --hostname github.com repos/$R/invitations --jq '.[].invitee.login'`; (c) web UI: repository **Settings → Collaborators and teams**; account **Settings → Applications** (Installed GitHub Apps, Authorized OAuth Apps); **Settings → Developer settings → Personal access tokens** (classic and fine-grained) | The owner's own login and, where present, other principals with their roles. This is **not** a complete writer list. GitHub's REST documentation for repository variables states the access level required to create or update them. The owner records that requirement **from the current GitHub documentation, with its URL and the date read**. The owner then lists every collaborator, app installation and token that meets it. No API call here enumerates every authorized writer: apps, OAuth grants and tokens are inspected in the UI. | owner UI and documentation |
| 4 | Repository, organization or delegated administration | If item 1 shows `Organization`: `& $gh api --hostname github.com orgs/<org>/members?role=admin --jq '.[].login'`, plus the UI pages **Organization → Settings → Member privileges, Roles, Third-party access**. If `User`: there is no organization layer; account security is in **Settings → Password and authentication** (two-factor enabled, recovery codes held offline). | Every administrator is known to and approved by the owner. Organization administration evidence requires organization-owner UI access. If the owner cannot obtain it, item 4 is not established. | owner UI |
| 5 | Intended independent owner approval boundary | Owner's written statement in the evidence file. | One sentence naming who may approve a record digest (the owner only), from which device the owner sets the variable, and that no host operator acting alone may set it. | owner statement |
| 6 | Authenticated account of the admitted client | On the host: `& $gh auth status --hostname github.com` (no `--show-token`) and `& $gh api --hostname github.com user --jq .login` | Exactly one `github.com` account, logged in as `Rebowitz`; the token's scopes are shown where GitHub reports them (classic tokens). A fine-grained token may show no scopes; the owner then records its repository and permission settings from the token's UI page. | read-only, plus owner UI |
| 7 | Approved host and operators | `hostname`; `(Get-CimInstance Win32_ComputerSystemProduct).UUID`; `Get-LocalGroupMember Administrators`; `Get-LocalGroupMember 'Hyper-V Administrators'`; `whoami /user` | The host name and hardware UUID that the owner approves. Every listed administrator and Hyper-V administrator is an approved host operator. The current account is recorded by SID. | read-only |
| 8 | Exact approved GitHub CLI executable | `Get-FileHash -Algorithm SHA256 'C:\Program Files\GitHub CLI\gh.exe'`; `Get-AuthenticodeSignature 'C:\Program Files\GitHub CLI\gh.exe' \| Format-List Status,SignerCertificate`; `& $gh --version` | Signature `Valid`, signer subject identifying GitHub, Inc.; version and SHA-256 recorded. The release checksums file covers the published archives and installers, **not** the installed `gh.exe`. A direct digest comparison is possible only against the `gh.exe` inside a release archive whose own checksum was verified. Otherwise the signature is the evidence, and the recorded digest pins this host's binary from now on. | read-only |
| 9 | Protected origin and parent chain | `foreach ($p in 'C:\Program Files\GitHub CLI\gh.exe','C:\Program Files\GitHub CLI','C:\Program Files','C:\') { $a = Get-Acl -LiteralPath $p; "$p`t$($a.Owner)`t$($a.Sddl)" }` and `Get-Item -Force <each> \| Select FullName,Attributes` | Every owner is SYSTEM, Administrators or TrustedInstaller. No other principal holds write, delete, change-permission or take-ownership rights; `C:\` may allow Authenticated Users to add subdirectories. There are no `ReparsePoint` attributes. This is the same rule the guard enforces at every use; this step records it independently. | read-only |
| 10 | CLI configuration and endpoint restrictions | `& $gh config list --host github.com`; host names only: `Select-String -Path "$env:APPDATA\GitHub CLI\hosts.yml" -Pattern '^(\S+):' \| ForEach-Object { $_.Matches[0].Groups[1].Value }`; token location (True/False only): `Select-String -Quiet -Path "$env:APPDATA\GitHub CLI\hosts.yml" -Pattern 'oauth_token'` | `http_unix_socket` empty; the only configured host is `github.com`; the token-location check prints `False` when the token is in the system credential store (recorded either way). No value is ever printed. | read-only |
| 11 | Credential selection and environment | `$o = 'GH_HOST','GH_TOKEN','GITHUB_TOKEN','GH_ENTERPRISE_TOKEN','GITHUB_ENTERPRISE_TOKEN','GH_CONFIG_DIR','XDG_CONFIG_HOME','GH_REPO','GH_PATH','GH_DEBUG','DEBUG','GODEBUG','HTTP_PROXY','HTTPS_PROXY','ALL_PROXY','NO_PROXY','SSL_CERT_FILE','SSL_CERT_DIR'; foreach ($s in 'Process','User','Machine') { foreach ($k in $o) { if ([Environment]::GetEnvironmentVariable($k,$s)) { "$s $k SET" } } }` | No output: none of the guard's override variables is set at process, user or machine level. Only names are printed, never values. | read-only |
| 12 | Separation between authority creation and invocation | Owner statement, and item 6's scopes | The owner sets an approval variable only from the owner's own device or the web UI, after reading the record bytes and computing their digest there. Host scripts only read it. **Known limitation of the current boundary:** the guard requires the host client to be authenticated as the owner. If the owner's host credential can also write repository variables (item 3's documented requirement against item 6's scopes), creation and invocation are separated by procedure, not by credential. The owner records which applies. Changing the credential model is a trust-boundary change and is outside D4-44. | owner statement |
| 13 | Evidence without credentials | §2 format | The evidence file contains logins, ids, digests, SIDs, SDDL, timestamps and True/False results only. It contains no token, password, recovery code, `hosts.yml` content or `gh auth token` output. | owner |
| 14 | Refusal conditions | §3 | Every item 1–13 is established, or the stage does not proceed. | owner |

## 2. Evidence format

Create one UTF-8 text file per observation, named `OWNER-TRUST-<yyyymmddThhmmssZ>.txt`, stored outside the repository
with the owner's records. Record its SHA-256 in the later authorization record if the owner relies on it.

```
OWNER-TRUST-OBSERVATION/1
observed_utc=<ISO-8601 UTC>
observer=<owner login>; host_operator=<name, if different>
repository=Rebowitz/GenealogyArchiveSystem id=<numeric id> owner_type=<User|Organization>
item=<1..14> result=<ESTABLISHED|NOT ESTABLISHED|NOT APPLICABLE> reason=<text>
  command=<exact command, or UI path such as "Settings > Collaborators and teams">
  observation=<verbatim non-secret output, or a description of the UI page with the date>
  documentation=<URL and date read, for item 3>
...
statement_5=<owner text>
statement_12=<owner text, including which side of the item-12 limitation applies>
credentials_disclosed=none
classification=OWNER TRUST-BOUNDARY OBSERVATION — NOT GATE B EVIDENCE — AUTHORIZES NOTHING
```

## 3. Refusal conditions

Do not proceed to any persistent stage, and record NOT ESTABLISHED, when any of the following holds:
- the repository identity, owner type or numeric id differs from the recorded one;
- a principal, app installation, OAuth grant or token that can write repository variables is not known to and approved
  by the owner;
- the owner cannot obtain the organization or account evidence of items 3 and 4;
- the host client is authenticated as anyone but `Rebowitz`, or more than one `github.com` account is configured;
- the `gh.exe` signature is not valid, its digest changed without an owner-recorded update, or its chain fails item 9;
- any override variable of item 11 is set at any level, or the configuration redirects the transport;
- the host, an administrator or a Hyper-V administrator is not approved;
- the evidence would require disclosing a credential;
- any approval variable exists that the owner did not set, or has an `updated_at` the owner does not recognise.

## 4. Read-only now versus a future owner observation

| Readable now, read-only (commands in §1) | Needs the owner's own UI, documentation or statement |
|---|---|
| Items 1, 2, 7, 8, 9, 10, 11, and the login of item 6 | Item 3 (the complete writer set: apps, OAuth grants, tokens and the documented access requirement); item 4 (organization or account administration); item 5; the fine-grained token settings of item 6; item 12; item 13 signoff |

The builder has not performed any item. These items were not run because they observe the owner's live account and
host security, and recording them as evidence is the owner's decision.

## 5. Minimum remaining owner actions before a separately authorized admission-only persistent stage

1. Perform items 1–14 and keep the evidence file (§2). Every item must be ESTABLISHED.
2. Decide and record the item-12 credential position.
3. Record the separate owner authorization naming the admission-only stage. Its prerequisites include:
   - D4-44 builder corrections independently reviewed;
   - the protected application directory, strict resource admission and schedule binding of the Revision 5 D item 8;
   - the approved media identities.
4. Only then, under that authorization, prepare the record bytes and the companion schedule, compute their digests on
   the owner device, and set `GAS_GATEB_PV_APPROVED`. That stage is not commissioned or performed here.
