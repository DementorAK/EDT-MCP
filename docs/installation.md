# Installation

This is the fork's own update site. If the original EDT-MCP (2.x) is installed, uninstall it first: both contain the same
plugin, `com.ditrix.edt.mcp.server`, and only one of them can be installed. In EDT: **Help → About → Installation Details**, select
**EDT MCP Server** → **Uninstall**. Your MCP settings stay in the workspace.

## From Update Site

1. In EDT: **Help → Install New Software...**
2. Add update site URL: `https://dementorak.github.io/EDT-MCP/`
3. Select **AIDA MCP - AI Dev Automation for EDT**
4. Restart EDT

## Update from 1.2.5 and earlier

Since 1.3 the installed component has its own id, `com.dementorak.edt.mcp.server.feature`, and the name **AIDA MCP**. It replaces
the former component **EDT MCP Server** of this fork: in **Help → About → Installation Details** select it and choose **Update**.
Settings are kept.

The former id was also the id of the original project, whose version numbers are higher. That is why EDT could replace the fork
with the original when it knew the original's update site. This still applies to this last update: if EDT offers
**EDT MCP Server 2.x**, cancel, turn off `https://ditrixnew.github.io/EDT-MCP/` in **Window → Preferences → Install/Update →
Available Software Sites** and repeat. After the update to 1.3 the original is no longer offered.

## Signature

Since 1.3 the plugin and the feature are signed with the maintainer's PGP key. At the first installation EDT shows the window
**Trust Artifacts** with the key. Its **Name** column is empty; select the line to see the owner below. Compare the fingerprints with
those below, then choose **Trust Selected**. With **Remember selected signers** on, EDT does not ask about this key again.

| Key | Fingerprint |
|---|---|
| Primary key, `Kinash Dmitry <dv.kinash@gmail.com>` | `B26E 76F4 A0CA C98B 38F6 7C9A E303 2D2B 1DBD 308E` |
| Signing key, valid until 2027-06-26 | `C2A5 5E50 63D0 836B 19F9 4942 31F0 B903 54AA 07C4` |

The public key itself: [public-key.asc](public-key.asc).

EDT refuses a file that was changed after signing: `The signature is invalid for current content`.

## From Windows command line - "one shot" very fast install

Close your EDT (!) and run:

```cmd
"<path-to-EDT>\1cedt.exe" -nosplash ^
    -application org.eclipse.equinox.p2.director ^
    -repository https://dementorak.github.io/EDT-MCP/ ^
	-installIU com.dementorak.edt.mcp.server.feature.feature.group ^
	-profileProperties org.eclipse.update.reconcile=true
```

## Installation Result

<details>
Once the installation has been completed successfully, we will see the following:

![AIDA MCP After Install](../img/AfterInstall.png)
</details>

After that, EDT will automatically monitor the update site and install available updates when detected.

As well, we can also manually check via **Help → About → Installation Details → Select MCP → Update**

After publishing a stable release, the [release workflow](../.github/workflows/release.yml)
automatically runs [Deploy Update Site](../.github/workflows/deploy-update-site.yml).
It verifies the triggering tag, commit and archive attestation before unpacking the
ZIP for GitHub Pages. An older version cannot replace a newer stable release.

If deployment fails after the release is available, use **Actions → Deploy Update Site
→ Run workflow** on `master` to retry the highest stable version. This requires an
attested archive. The existing site stays online if verification fails.

## Verify release downloads

For a release with a `SHA256SUMS` asset, download the plugin ZIP, proxy JAR and
checksum file into an empty directory. With GitHub CLI authenticated, set `tag`
to the release tag you selected and run the following in Bash. Archives of 1.3.3 and
earlier are named `MCP-EDT.<tag>.zip`.

```bash
set -euo pipefail
repo=DementorAK/EDT-MCP
sha256sum --check --strict SHA256SUMS
for asset in "AIDA-MCP.$tag.zip" "edt-mcp-proxy-$tag.jar"; do
  gh attestation verify "$asset" --repo "$repo" \
    --signer-workflow "$repo/.github/workflows/release.yml" \
    --source-ref "refs/tags/$tag"
done
```

Stop if any check fails. The checksums detect damaged downloads. The
[GitHub CLI verification](https://cli.github.com/manual/gh_attestation_verify)
checks each file against the release workflow and tag. These attestations cover
the published files. EDT does not run these commands during automatic updates.

## Required JVM flag for form screenshots

On EDT 2027.1 `get_form_screenshot` needs no JVM flag and works on Windows only. The buffered flag has no effect. The tool is **disabled by default**: enable it in **Window > Preferences > AIDA MCP > Tools**. For element bounds disable native rendering in form preferences, or restart with `-DnativeFormLayoutRender=false` if overridden.

### EDT 2026.2 only

**ATTENTION:** `get_form_screenshot` is **disabled by default**. Enable it in
**Window > Preferences > AIDA MCP > Tools**. On **Windows**, it works only when EDT starts
with this option after `-vmargs` in `1cedt.ini`:

```
-DnativeFormBufferedLayoutRender=true
```

`get_form_layout_snapshot` does not need this flag. Linux and macOS already use buffered native rendering, so the flag changes nothing there.

On Windows, with this flag, EDT's own form designer shows a **grey rectangle instead of the form** for the **whole session**. This is EDT behaviour. Changing the flag requires an **EDT restart**. EDT builds the buffer path as `<java.io.tmpdir>dtgraphics-form.bin`, without inserting a separator; if EDT cannot create that file, screenshots fail. Even with a usable buffer path, this mode can distort the designer on a scaled display: elements are drawn larger, and a click in the designer selects a different element in the element tree. Add the flag only while you need form screenshots, and remove it for everyday designer work.

**How to add it:**

1. Close EDT.
2. Open `1cedt.ini` (next to `1cedt.exe`, e.g. `C:\Program Files\1C\1CE\components\1c-edt-2025.2.6+4-x86_64\1cedt.ini`).
3. After the `-vmargs` line, add:

   ```
   -DnativeFormBufferedLayoutRender=true
   ```
4. Start EDT.

**How to add it (one-shot, no install changes):**

```cmd
"<path-to-EDT>\1cedt.exe" -data "<workspace>" -vmargs -DnativeFormBufferedLayoutRender=true
```

If a screenshot is blank or gray, check the EDT log for `AccessDeniedException` on `dtgraphics-form.bin`. A typical cause is `-Djava.io.tmpdir=C:\edt_tmp` without a trailing separator: EDT tries `C:\edt_tmpdtgraphics-form.bin`. Change the line to `-Djava.io.tmpdir=C:\edt_tmp\` and fully restart EDT. Also verify that `-vmargs` precedes the JVM options. If nothing helps, remove the buffered-render flag and restart EDT.

## Optional JVM flag for diagnosing exceptions

After about five thousand throws of the same exception in one place, HotSpot may replace it with a preallocated
instance that has no message and no stack trace (`NullPointerException` with an empty trace in the EDT log). The e2e/CI
runs start EDT with `-XX:-OmitStackTraceInFastThrow` after `-vmargs`, so such errors keep their full stack. Besides
complete traces in the EDT log, the kept stack lets the plugin recognise a transient error of a restarting project (its
top frame) and retry the read instead of reporting a failure, so a read that would otherwise fail may succeed. Add it to
`1cedt.ini` if you want that, or complete traces when reporting a problem. Without the flag, the plugin recognises a
stackless NPE as a restart only when a recent lifecycle event exists for the requested project or its captured base
project. The event that admitted the first attempt still counts for that call's single retry, even if it has since
left the 15-second window; its WARNING then labels the event age as measured at the first attempt.
WARNING retains the original exception, whose trace may be empty. Recorded events survive
orchestrator service replacement within the same plugin lifetime.

## Starting HTTP

HTTP auto-start is **off by default**. For HTTP clients, click the status-bar indicator and choose **Start**, or use **Start** in **Window → Preferences → AIDA MCP → General**. Select **Auto-start** there to start HTTP on future EDT launches. The default endpoint is `http://localhost:8765/mcp`.

The stdio bootstrap starts EDT when needed on Windows; on Linux it attaches only to an already running EDT. It does not require starting HTTP. See [client setup](clients.md) and [status-bar controls](status-bar.md).

## Configuration

Go to **Window → Preferences → AIDA MCP**. The settings page has General, Protection, Tools, Skills and History tabs:

> [!NOTE]
> **Display language.** The settings page is bilingual (Russian / English) and follows the Eclipse/EDT display language — the same `-nl` launch argument (or OS locale) that localizes the rest of EDT. Launch EDT with `-nl ru` for Russian or `-nl en` for English; any other locale falls back to English. The MCP tool surface itself (tool names, descriptions and errors) stays English regardless, as it is the AI wire contract.

### General Tab

The tab has four groups:

- **Connection**: MCP over HTTP, transport status and the connection configuration button.
- **Safety**: UI navigation, allowed roots, the consent level of destructive operations and the confirmation wait. See [Security](security.md).
- **Updates**: how often to check for a new release, and **Check now**.
- **Advanced**: plain text mode and the check descriptions folder.

The settings in detail:

- **Enable MCP over HTTP**: On by default. The **MCP over HTTP** group contains the port (default: 8765), auto-start, remote access, auth token, HTTP status, Start/Stop/Restart, endpoint and **Copy URL**. Clearing the checkbox hides these controls; Apply stops HTTP. Enabling it and applying starts HTTP only when auto-start is selected; otherwise use Start. No EDT restart is needed. IPC remains independent.
- **Check descriptions folder**: Optional override for the check descriptions that ship with the plugin. Leave it empty to use the bundled ones; point it at a folder to replace or translate individual checks (a file found there wins, per check)
- **Auto-start** (HTTP group): Off by default. Start HTTP on EDT launch when HTTP is enabled. `EDT_MCP_AUTO_START=true` overrides both saved switches for CI; a launch with `-Dedt.mcp.stdioOnly=true` still suppresses HTTP auto-start without changing preferences.
- **Plain text mode (legacy)**: Default delivery for HTTP and stdio; stays visible when HTTP is off. `/mcp/plaintext` overrides it for that HTTP client. Stdio launcher arguments `-resultMode plaintext` or `-resultMode structured` override it for that bridge. Plaintext puts the complete payload in `content[0].text`; JSON results also retain `structuredContent`. No override changes the preference or another client.
- **Connection configuration**: One button outside the HTTP group reads **Copy HTTP config** or **Copy stdio .mcp.json**. It switches immediately with the checkbox: HTTP off selects stdio; a stdio-only launch also selects stdio while HTTP is stopped; otherwise it selects HTTP. The HTTP entry uses the running port (or the pending port when stopped) and the saved auth token, never an unsaved token. It uses the `mcpServers` + `type`/`url` shape (Cursor, VS Code, Claude Code); **Cline** and **Antigravity** need the shapes in [client setup](clients.md). A saved token is included as an `Authorization` header, so treat the copied text as a secret.
- **Transport status**: An always-visible **stdio: ready/unavailable** line reports the local IPC listener, matching `get_server_status.transports.ipc`. HTTP status stays inside its group. A stdio-only launch shows a note there while HTTP is stopped. The status-bar indicator is green when either listener is serving, and its tooltip reports both transports. Restore Defaults re-enables and reveals HTTP without saving until Apply.

![AIDA MCP General tab](../img/Settings.png)

### Protection Tab

Keeps the data of chosen infobases from the AI until they are anonymized. It is off by default. The tab lists the infobases of the open projects with their state, and has the buttons for the anonymization, its rules and the mark. See [Protection of infobase data](anonymization.md).

![AIDA MCP Protection tab](../img/SettingsProtection.png)

### Tools Tab

Manage which tools are available to AI assistants. Tools are organized into ten sections that can be enabled or disabled together. See [Tool Management](tool-management.md#tool-management) for details.

The **Progressive disclosure** checkbox below the tool tree (off by default) lists only the **Projects & Server** section until the client reveals more. See [Progressive Tool Disclosure](tool-management.md#progressive-tool-disclosure-dynamic-toolsets) for which clients gain from it.

![AIDA MCP Tools tab](../img/SettingsTools.png)

See [status-bar controls](status-bar.md) for execution status and user signals.
