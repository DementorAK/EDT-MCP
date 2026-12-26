# import_project

Bring a project into the workspace; path decides how. A .cf/.cfe/.epf/.erf file is converted by an installed 1C:Enterprise platform, a folder of exported configuration XML is imported: both create a NEW project. A folder with .project (for example in a git clone) is added in place, nothing is copied. Runs in background: an unfinished call returns a jobId - poll get_job_status, do not call again. Parameters and examples: get_tool_guide('import_project').

## Parameters
| Parameter | Required | Type | Description |
| --- | --- | --- | --- |
| path | yes | string | The .cf, .cfe, .epf or .erf file, the folder of XML files, or the EDT project folder that directly contains .project. As '<root>/<path>' (headless EDT: any path); root names: get_server_status. |
| projectName | — | string | Name of the NEW EDT project (must not already exist): required for a file or XML, refused for an EDT project folder. |
| location | — | string | Project folder; its last folder is the project name. Default: <projectName> in the workspace folder. As '<root>/<path>' (headless EDT: any path); root names: get_server_status. |
| baseProjectName | — | string | Open configuration project the new one depends on: required for an extension, optional for external objects, refused for a configuration. |
| platformVersion | — | string | XML: runtime version of the NEW project, e.g. '8.3.24'; empty = derive from the XML dump; refused with baseProjectName, whose runtime is inherited. |
| converterVersion | — | string | File: installed platform version or mask that converts the file, e.g. '8.3.24'; default: the best match. |
| projectNature | — | string | XML: check the dump's EDT nature ID, e.g. 'com._1c.g5.v8.dt.core.V8ConfigurationNature'; mismatch is refused; empty = auto-detect. |
| waitSeconds | — | integer | Seconds this call may wait before returning the job; default 30 for a file, otherwise 20; accepts 0 to 45. Expiry does not cancel the import. |

## Guide
Brings a project into the workspace. `path` decides how:

| `path` is | What happens | Result |
|---|---|---|
| a `.cf`, `.cfe`, `.epf` or `.erf` file | an installed 1C:Enterprise platform converts it to XML, which is then imported ([details](#a-1c-binary-file)) | a NEW project |
| a folder of XML files (`export_configuration_to_xml` output, a Designer dump) | the XML is imported ([details](#a-folder-of-xml-files)) | a NEW project |
| a folder with `.project` (for example in a git clone) | the folder is added to the workspace where it lies ([details](#an-existing-edt-project-folder)) | nothing is copied, moved or deleted |

A new project must not exist yet: nothing is compared, merged or updated in an existing one. To create an empty project use `create_project`.

In windowed EDT, use `<root>/<path>` with a root name from `get_server_status.allowedRoots`. Headless EDT also accepts plain paths.

## Parameter details

A parameter that the kind of `path` has no use for is refused, not ignored.

| Parameter | File | XML | EDT project folder |
|---|---|---|---|
| `path` | required | required | required |
| `projectName` | required | required | refused: the name is read from `.project` |
| `location` | optional | optional | refused |
| `baseProjectName` | `.cfe`: required; `.epf`/`.erf`: optional; `.cf`: refused | extension: required; external objects: optional; configuration: refused | refused: `PROJECT.PMF` declares it |
| `converterVersion` | optional | refused | refused |
| `platformVersion` | refused | optional without a base | refused |
| `projectNature` | refused | optional | refused |
| `waitSeconds` | optional, default 30 | optional, default 20 | optional, default 20 |

- **path**: a path outside the EDT workspace is allowed and flagged in the answer (`outsideWorkspace`); see docs/security.md.
- **projectName**: name of the new project. It must be unused, case variants included on a case-insensitive file system.
- **location**: `<root>/<path>` of a new or empty directory with no workspace overlap. Its last folder must exactly match `projectName`. Default: the workspace folder of that name, which must be absent.
- **baseProjectName**: an open CONFIGURATION project (not an extension, not an external-objects project); find it with `list_projects`. The new project is linked to it and inherits its runtime version. If the base runtime cannot be read yet, the import is refused; retry when `list_projects` shows the base `ready`.
- **converterVersion**: a version (`8.3.24.1691`) or mask (`8.3.24`) of an installed platform that converts the file. Omitted, EDT picks the best installed one, compatible with the base project when there is one.
- **platformVersion**: the NEW project's runtime version in `DT-INF/PROJECT.PMF`, three numeric components, e.g. `8.3.24`; the same meaning as `create_project.version`. Omit it to derive the runtime from the dump: EDT selects the highest runtime mapped to the XML format. Malformed values are refused, and unsupported ones with the supported list. With a base it is refused: the runtime is inherited.
- **projectNature**: an assertion about the dump, never an override; a mismatch is refused before importing. Main configurations use `com._1c.g5.v8.dt.core.V8ConfigurationNature`, extensions `com._1c.g5.v8.dt.core.V8ExtensionNature`, external objects `com._1c.g5.v8.dt.core.V8ExternalObjectsNature`.
- **waitSeconds**: how long this call waits for the background job, 0 to 45. Expiry does not cancel anything.

## Examples

```json
{"path": "workspace-parent/supplier/Trade.cf", "projectName": "Trade", "location": "workspace-parent/projects/Trade"}
{"path": "workspace-parent/supplier/Fixes.cfe", "projectName": "Trade.Fixes", "baseProjectName": "Trade"}
{"path": "workspace-parent/tools/Loader.epf", "projectName": "Loader"}
{"path": "workspace-parent/dumps/MyConfig", "projectName": "MyConfig", "platformVersion": "8.3.24"}
{"path": "workspace-parent/dumps/MyExtension", "projectName": "MyExtension", "baseProjectName": "MyConfig"}
{"path": "workspace-parent/trade-repo/Trade"}
```

## The background job

Cheap checks (arguments, the path, the project name, the base project) answer at once, before any job starts. The rest runs as a background job, because a large configuration takes minutes.

- **Finished within `waitSeconds`:** the call answers with the result.
- **Not finished:** the call answers with a `jobId`. Poll `get_job_status` with that id until it is `done` or `failed`, and do not call `import_project` again for the same project meanwhile: a second import of the same name is refused.
- **`done` is not `ready`.** A finished job means the import and the start request completed; its result names the project state. While EDT is still starting the project, poll `list_projects` until it reports `ready`, and do not repeat the import.
- **`cancel_job` works only until the project is created.** Before that no project exists afterwards. Once the import is entered it cannot be taken back.
- **Failures keep their markers.** `mutationCommitted`: the project exists; remove it with `delete_project` before trying again. `mutationOutcomeUnknown`: the outcome is not known; check `list_projects` first. A failure without a marker changed nothing, and retrying is safe.

`ready` is about the project context: `list_projects` can still report `building` for a short while. Wait for `ready` there before calling model tools.

## A 1C binary file

EDT cannot read these files itself, so an installed 1C:Enterprise platform **with the thick client** is needed.

| File | Holds | New project |
| --- | --- | --- |
| `.cf` | a configuration | configuration project |
| `.cfe` | a configuration extension | extension project linked to the base |
| `.epf` | an external data processor | external-objects project |
| `.erf` | an external report | external-objects project |

The kind is taken from the extension and then checked against what the platform really dumped: a `.cf` that holds an extension, or a `.cfe` that holds a configuration, is refused before any project is created. So is an `.epf`/`.erf` named `Configuration`: import a copy under another name.

1. **Convert.** A `.cf` is loaded into a throw-away file infobase and dumped to XML; a `.cfe` is loaded as an extension into an empty throw-away infobase and dumped; an `.epf`/`.erf` is dumped directly. Each step is one 1cv8 designer process. The conversion gets 2 hours in total; a step still running then is stopped and its 1cv8 process killed.
2. **Check** that the dump holds what the extension promised.
3. **Create** the project from the XML. Up to here nothing exists in the workspace, and a failure or a `cancel_job` leaves nothing behind. From here the job cannot be cancelled.
4. **Start** the project and wait for it up to 300 seconds.

The scratch infobase and XML are deleted when the job ends.

The answer reports `Placement` (`workspace` or `external`), the project state (`ready` or `starting`), the source file, the conversion platform, and the kind, configuration name, base and external objects as EDT makes them available.

- **No installed platform** (or none matching `converterVersion`) is also refused at once. Install the 1C:Enterprise platform and register it in EDT (Window -> Preferences -> 1C:Enterprise -> Installed Installations); without one, dump the file to XML in Designer and import the XML folder.
- A conversion failure (a damaged file, a file of another kind, a platform too old for the file) fails the job with the designer's own log text. No project was created.
- An import failure deletes nothing: whatever EDT created is left in place, because no check can prove a project of that name is this import's own rather than another operation's. The error says what the workspace holds afterwards - a project or a workspace folder to check before deleting it (`delete_project`, `deleteContent=true`) or removing it, or nothing ("No project was created") - and carries `mutationOutcomeUnknown` when something is there. A leftover project may still hold EDT's import start latch, and while it does EDT starts no project on its own until that project is deleted, closed or started (or EDT restarts). The tool does not release it: the latch belongs to the project, not to one import, so releasing it could let EDT start another importer's project before that import is done. The error names the project and what clears the latch.
- **A `.cf`/`.cfe` conversion creates its temporary infobase under `java.io.tmpdir`**, and EDT's infobase command splits that path at spaces. A path holding two spaces in a row (on Windows) or any space (elsewhere) is refused at once; start EDT with `-Djava.io.tmpdir=<a path without spaces>` after `-vmargs` in `1cedt.ini`.
- **The platform must be able to open the file.** A file saved by a newer platform than any installed one fails the conversion; pick an installed version with `converterVersion`, or install a newer platform.

## A folder of XML files

The inverse of `export_configuration_to_xml`. `path` is the DIRECTORY that holds the files, not one `.xml` file.

- `Configuration.xml` with `ObjectBelonging=Adopted` identifies an extension; other readable configuration roots identify main configurations.
- An absent `Configuration.xml` identifies external objects: EDT imports the `.xml` files that lie directly in the folder, one object each, and does not look into subdirectories. A folder with no such file is refused; for the root `export_configuration_to_xml` writes for an external-objects project, pass `<root>/ExternalDataProcessors` or `<root>/ExternalReports`, one folder per import.
- If `Configuration.xml` exists but cannot be parsed, a requested `projectNature` or `baseProjectName` is refused, because the kind cannot be checked. Without either, EDT decides whether it can import the dump.
- It needs the EDT plugin `com._1c.g5.v8.dt.cli.api`; without it the tool returns an error.
- The import itself is not time-bounded and cannot be cancelled: a hung one leaves the job `running` with the phase "Importing XML files..." until EDT restarts. The job's own budget (10 minutes) covers only the queue and the checks before the import.

The answer includes the project's `placement` (`workspace` or `external`), `dumpKind` (`configuration`, `extension` or `externalObjects`) and `state`:

- `state: ready` with `projectReady: true` - EDT started the project.
- `state: importing` with `projectReady: false` and `startWaitSeconds: 300` - the import finished and the files are on disk, but EDT had not finished starting the project within 300 seconds. The body says which step is still running: the workspace refresh of the imported files, the start request, or the start itself. All of them continue in EDT after the call returns.

EDT's import API leaves a new project blocked from starting, so the tool refreshes the project and asks EDT to start it. If that step fails, the answer is an error with `mutationCommitted`, and the block is released so that EDT can recover on its own.

## An existing EDT project folder

Like File -> Import -> Existing Projects into Workspace: git is not touched, so the project keeps living in its git clone and edits land in the working tree.

- `path` is the folder that directly contains `.project` (not its parent, not `src`). There is no way to rename on import, because `Base-Project` of dependent projects refers to that name.
- One folder per call, **base first**: an extension that declares `Base-Project` is refused until that base is open in the workspace.

### Checks before anything is created

Each refusal names the cause and what to do; the workspace is untouched when one is returned.

- the path lies inside its Allowed root, exists and is a directory;
- the folder has `.project` (readable, with a `<name>`) and a complete `DT-INF/PROJECT.PMF`;
- `.project` declares a configuration, extension or external-objects nature;
- no workspace project has that name (a case variant counts on a case-insensitive file system). If that project already points at this folder the answer says it is already imported and what state it is in; if it is closed, it is simply opened;
- no workspace project already uses this folder under another name;
- the folder is a valid place for the project: not directly inside the workspace folder under a name other than the project's, not inside the folder of another workspace project, and not containing one;
- a configuration's `Runtime-Version` is one this EDT supports;
- when PROJECT.PMF declares `Base-Project`, that project is open in the workspace and is a configuration;
- no import of the same name is running.

### The answer

Markdown with front matter: `project`, `location`, `kind` (`configuration`, `extension` or `external objects`), `baseProject` (when declared), `state`, `projectReady`, and `outsideWorkspace: true` when the folder lies outside the EDT workspace (the usual case for a git clone; the server logs a warning, see docs/security.md).

- `state: ready` - EDT has started the project. `list_projects` can still report `building` for a short while; poll it before calling model tools.
- `state: importing` - the project is registered and open but EDT had not finished starting it within 300 seconds (`startWaitSeconds`). It keeps starting in the background: poll `list_projects`, do not import again.

When the job has not ended within `waitSeconds`, the answer has `status: running`, `jobId` and `projectRegistered`:

- `projectRegistered: true` - the project IS registered and stays registered; EDT is still starting it. Poll `get_job_status` with the `jobId` for the final answer above, or `list_projects` until it reports `ready`. Do not import it again.
- `projectRegistered: false` - the job had not registered it yet when the answer was made. Poll `get_job_status`; do not import the folder again while the job runs.

`cancel_job` before the registration leaves the workspace unchanged. After it, `cancel_job` stops only the wait: the project stays registered, EDT keeps starting it, and the job's answer says so (`startWaitCancelled: true`). Unregister it with `delete_project` (`deleteContent=false`) if it is not wanted.

### Undo

`delete_project` with `deleteContent=false` unregisters the project and leaves the files. With `deleteContent=true` the folder - your git clone, if that is where the project lives - is erased; its preview names the exact folder, warns whenever it is not the project's default workspace folder and says when it contains `.git`.

- A project over a folder whose sources are broken still imports; read `get_project_errors` after it is `ready`.
- The import waits at most 30 s for the workspace lock. If EDT stays busy the answer has `reason: workspaceBusy`, names what holds the lock in `busyWith`, and nothing was imported; retry once EDT has finished.

## Undo

`delete_project` with `deleteContent=true` removes a project. For one outside the workspace folder, erasing the files also needs `deleteExternalContent=true`.

---
*Generated from the live MCP server (`get_tool_guide`) by `docs/generate_tool_docs.py`. Do not edit this file. Edit the tool's description/schema in its Java source and its guide body in `mcp/bundles/com.ditrix.edt.mcp.server/guides/<tool>.md`.*
