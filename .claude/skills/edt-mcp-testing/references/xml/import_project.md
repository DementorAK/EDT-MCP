# import_project — how to test

**Purpose.** Bring a project into the workspace. What `path` names decides how:

| `path` | What happens |
|---|---|
| a `.cf`, `.cfe`, `.epf` or `.erf` file | the platform converts it to XML, EDT imports the XML into a NEW project |
| a folder of XML files (`export_configuration_to_xml`, `DumpConfigToFiles`) | EDT imports it into a NEW project |
| an EDT project folder (`.project`, `DT-INF/PROJECT.PMF`) | it is registered in the workspace in place; nothing is copied |

**It creates a workspace project and has no preview.** Use a throwaway name and a temporary folder. Never import over a real project.

**Preconditions.**
- Live EDT workbench; `list_projects` answers. No infobase is needed.
- `path` and `location` are `<root>/<relative path>` of an Allowed root (`get_server_status` lists the names).
- A binary file needs an installed 1C:Enterprise platform with the thick client.
- XML and binary files need `projectName` of a project that does not exist yet.

**Call: a round trip on a throwaway name.**

```
export_configuration_to_xml(projectName="TestConfiguration", outputPath="<root>/tc_xml_export")
import_project(path="<root>/tc_xml_export", projectName="TC_ImportProbe")
list_projects()                                      # TC_ImportProbe, ready
get_metadata_objects(projectName="TC_ImportProbe")   # the same objects as TestConfiguration
delete_project(projectName="TC_ImportProbe", deleteContent=true)   # preview, then confirm=true
```

If the answer has a `jobId`, poll `get_job_status`; do not repeat the import. For `tests/ImportFiles/*.cf` pass the file as `path`;
`converterVersion` picks the platform. For an EDT project folder copy a fixture first, give the copy its own name in `.project`,
and remove it with `delete_project` without `deleteContent`.

**Result.** Markdown with front matter: `status`, `project`, `path`, `state` (`ready` or `importing`), `projectReady`, `placement`,
and `dumpKind` (`configuration`, `extension`, `externalObjects`) for XML. Paths are printed in the root form.

**Refusals to check.** Each comes before anything is created and names the value:
- `path` missing, not in the root form, or absent on disk;
- a file with another extension; a folder that is neither an EDT project nor an XML dump;
- a taken `projectName`; a `.cfe` without `baseProjectName`;
- a parameter of another kind of import: `platformVersion` with a binary file, `converterVersion` with XML, `projectName` with an EDT
  project folder.

**Gotchas.**
- The CLI import API leaves the project not started; the tool starts it and waits. `state: importing` means EDT is still working:
  poll `list_projects`.
- A failure of the CLI API itself (`IImportConfigurationFilesApi is not available`) means the plugin `com._1c.g5.v8.dt.cli.api` is
  missing in this EDT.
- After a real success a repeated call is refused with `already exists`. Check `list_projects` before repeating.
