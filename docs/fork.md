# About this fork

This repository is a fork of [DitriXNew/EDT-MCP](https://github.com/DitriXNew/EDT-MCP), an MCP server plugin for
1C:EDT by DitriX, Diversus23, Jimmo910 and contributors. The fork is maintained by
Kinash Dmitry at [DementorAK/EDT-MCP](https://github.com/DementorAK/EDT-MCP).

## Why it exists

The goal is a **self-sufficient development loop**: with an AI agent, the 1C:Enterprise platform and 1C:EDT installed,
this plugin alone must be enough to change a configuration, open an infobase, work in it as a user does and check
the result.

- **No extra testing frameworks.** Forms are driven by the platform's own test client, without Vanessa Automation or testpilot.
- **Nothing left in the infobase.** Production and shared infobases must not collect extensions or other service
  objects that a tool installed for itself.
- **A narrower focus.** Integrations with other products and Navigator add-ons that do not serve this loop are
  planned to be removed.

The original project handles user-interface control in a separate product,
[MCP-DB-Client](https://github.com/DitriXNew/MCP-DB-Client). The two aims differ enough to need their own releases.

## Name

The full name is **AIDA MCP - AI Dev Automation for EDT**, in short **AIDA MCP**; EDT and the documentation use the short one. Up to version
1.2.5 the fork kept the name of the original, EDT MCP Server. The repository, the update site, the release files, log messages and the data
folder keep the name EDT-MCP: existing links, installations and scripts depend on it.

## Version numbers

The fork has its own `MAJOR.MINOR.PATCH` numbers. They are **not comparable** with the original's 2.x numbers.

| Version | Content |
|---|---|
| 1.0.0 | The original project at commit [`e3b437c2`](https://github.com/DitriXNew/EDT-MCP/commit/e3b437c2cdec50649356e37249ede75b1d38a714) of 2026-12-24 (59 commits after its v2.33.0), with the fork's supplier, update site, version numbers and documentation |
| 1.1.0 | Working in a running test client: `get_client_ui`, `client_ui_action`, `get_client_screenshot` and the `edt-test-client` skill. The preference group **Debugging** became **Testing & Debugging** and holds every testing tool; **Applications** holds only launch configurations, applications and infobases. The Development preset keeps the testing tools on |
| 1.1.1 | Merge of the original project up to commit [`4c58241f`](https://github.com/DitriXNew/EDT-MCP/commit/4c58241f) (22 commits) |
| 1.2.5 | Merge of the original project up to commit [`eb107e4e`](https://github.com/DitriXNew/EDT-MCP/commit/eb107e4e) (22 commits), which adds `move_methods`. 102 tools instead of 123 in one division into sections, revised preferences, presets and skills: see [Merged and renamed tools](removed-functionality.md#merged-and-renamed-tools). Removal of integrations with other products, semantic search, Navigator add-ons and the Privacy section: see [Functionality removed from this fork](removed-functionality.md) |
| 1.3.1 | New name, **AIDA MCP - AI Dev Automation for EDT**, and an own id of the installed component, `com.dementorak.edt.mcp.server.feature`: EDT no longer takes the original project for an update of the fork. The preferences page **MCP Server** is now **AIDA MCP**. The component replaces the former one of versions 1.x. Releases are signed with the maintainer's PGP key: see [Signature](installation.md#signature) |
| 1.3.2 | Merge of the original project up to commit [`3a8ea331`](https://github.com/DitriXNew/EDT-MCP/commit/3a8ea331) (8 commits): a search field on the **Tools** tab, `git` refuses a file-changing command while a module editor holds unsaved text, property and reference names in `get_metadata_details` and `get_subsystems` can be passed to `modify_metadata` as printed. Changes of 1C:Workmate and semantic search are left out |
| 1.3.3 | Two Java tests expect the new plugin name in the message of a cancelled background job. The plugin itself does not change. |
| 1.3.4 | `get_form_screenshot` with `showElement` puts the form editor back on EDT 2026.2.2, where a repeated render keeps the switched page. |
| 1.3.5 | Releases on GitHub are named **AIDA MCP**, and their archive `AIDA-MCP.v<version>.zip`. |
| 1.4.0 | Protection of infobase data, off until the user turns it on: **Window > Preferences > AIDA MCP > Protection** lists the infobases of the open projects, and the tools do not return data of a ticked one until the user marks it as anonymized. `get_applications` shows the state in `dataAccess`. |
| 1.4.1 | Rules of anonymization: **Window > Preferences > AIDA MCP > Protection > Anonymization rules**. A draft is drawn from the metadata of the configuration and its extensions: names, tax and account numbers, addresses, phones, and the registers and documents that repeat them. The table corrects it: a text with a number, clear, leave, or delete the records of a register. The rules are saved in the workspace; the anonymization itself is not in this version |
| 1.4.2 | Anonymization of an infobase by its rules: the **Anonymize** button on the **Protection** tab. The user confirms in a window that names the infobase; an AI cannot start it. A 1C client runs an external data processor, so nothing is added to the infobase. It changes only the fields with a rule, deletes their data history and the event log and, unless the user unticks it, the changes registered for exchange. The infobase is marked as anonymized only when all of it succeeded |
| 1.4.3 | A check that an infobase marked as anonymized still has the anonymized data. On every read the server compares the start of the event log of a file infobase with the start saved with the mark. Before the first read of each started client a short 1C client compares one reference of each anonymized type with its saved text; a mark set by hand has no such references. When other data is found, the mark is gone and the data is closed. For a protected infobase without the mark, the text of the platform about a failed database update is hidden from the AI and stays in the EDT Error Log. The anonymization also clears the full-text search index |
| 1.4.4 | The draft of the rules no longer uses lists of words: configurations are written in many languages. The user marks the catalogs with people and companies (**People and companies...** in the rules window), and the draft follows the types: the marked catalogs, the catalogs subordinate to them and the information registers kept by a reference to them get rules. Texts next to a reference in other objects are listed as related fields without a rule. The user can choose whose number a text takes. An infobase marked by hand (**Already anonymized...**) gets control references too when its configuration has saved rules |
| 1.4.5 | Documentation of version 1.4: [Protection of infobase data](anonymization.md). The message for a configuration without saved rules says to mark the catalogs first |
| 1.4.6 | `compare_configurations` refuses a revision without the project's `.project` file. Before, such a comparison failed and the next one hung EDT |
| 1.4.7 | The server tells a client its new name: `aida-mcp` with the title **AIDA MCP**, before `edt-mcp-server`; the Multi-EDT proxy is `aida-mcp-proxy` with the title **AIDA MCP Proxy**. The server instructions name AIDA MCP too. Client settings do not change |
| 1.4.8 | Merge of the original project up to commit [`c438bac9`](https://github.com/DitriXNew/EDT-MCP/commit/c438bac9) (6 commits): the module tools see unsaved text in an editor whose clone was closed; after a `showElement` screenshot the form editor returns to its earlier page on Linux too |
| 1.5.0 | Every read-only tool states `destructiveHint: false` in `tools/list`. Before, the hint was absent, MCP reads that as `true`, and a client in a read-only mode refused all `get_*`, `list_*` and other reading tools: see [Tool annotations](output-formats.md#tool-annotations) |
| 1.5.1 | `template_content` writes the text of a spreadsheet cell by language: `text:{en:'Invoice'}` changes only the languages it names. Reading a cell shows `translations` when its languages hold different texts |
| 1.5.2 | `modify_metadata` adds and removes the content of a functional option one member at a time through `content`: objects, attributes, tabular sections, dimensions, resources and commands. Before, only the whole list could be replaced |
| 1.5.3 | `modify_metadata` sets the `id` of a form item, attribute, attribute column or command. The id must be positive and free; a taken one is refused, naming its holder |
| 1.5.4 | `dcs` removes one field, calculated field or parameter of a dynamic list. The refusal of a wrong `savedData` value points to `settingsSavedData` |
| 1.5.5 | A form attribute, its column and a form parameter take a defined type. `validate_form_model` no longer reports such a type as invalid |
| 1.5.6 | An empty `rls` removes the restriction of a role's right; before it answered success and kept the old condition. Denying a right and granting it again still keeps the condition |
| 1.5.7 | `modify_metadata` loads the image of a common picture from a file inside an Allowed root (`content`: PNG, SVG, JPEG, GIF, BMP, ICO or a `Picture.zip` set) and removes it |
| 1.5.8 | Documentation for 1.5: the new **Protection** tab, and current pictures of the **General** and **Tools** tabs, the installed plugin and the status bar menu |
| 1.5.9 | The live test of a failed `create_infobase` no longer creates an infobase on a computer that has the 1C platform |
| 1.5.10 | The Java test of membership lists follows 1.5.2: a functional option takes the tables and fields of an external data source, the other lists refuse them. The architecture check is back on its own ArchUnit version |

The third number grows by one with every meaningful commit, in that same commit. A release takes the number its sources have
reached, so released numbers may skip some.

The version in the sources is the version being developed, and a local build carries it. The release workflow sets the
same number from the tag `vMAJOR.MINOR.PATCH`.

## What the fork keeps from the original

- **License.** GNU AGPL v3.0 or later. Copyright lines of the original authors stay in their files.
- **Identifiers.** Packages, bundles and preference keys keep the `com.ditrix.edt.mcp` prefix. Renaming them
  would make every merge from the original a conflict and would drop users' saved settings. Only the installed component (the
  feature) has the fork's own id, `com.dementorak.edt.mcp.server.feature`.

Because the plugin inside keeps its id, the fork and the original cannot be installed together. See
[installation](installation.md).

## For the maintainer

GitHub does not copy these repository settings to a fork:

1. **Settings → Pages → Source: GitHub Actions.** The update site `https://dementorak.github.io/EDT-MCP/` exists only after this
   and the first release.
2. **Settings → General → Features → Issues.** The plugin offers users to file issues here.
3. **Actions** enabled, a `release` environment with the signing key and your approval, and a ruleset that protects `v*` tags.

The fork is developed on GitHub, and `master` holds the released state plus finished work:

- **Development.** Each item of the version plan gets its own branch from `master`. It is pushed to GitHub and
  returns to `master` through a pull request of this repository.
- **Updates from the original.** Each merge of the original project gets its own update branch and its own pull
  request, never mixed with development.

The original repository is not configured as a remote; an update names it directly:

```bash
git switch -c <update-branch> master
git fetch --no-tags https://github.com/DitriXNew/EDT-MCP.git master
git merge FETCH_HEAD
# resolve conflicts, then run the check from removed-functionality.md
git push -u origin <update-branch>
```

[Functionality removed from this fork](removed-functionality.md#merging-from-the-original) tells which changes of the original to
take and which to leave out.

Merge an update pull request with a merge commit, not a squash: otherwise the next update meets the same changes again.

Do not push the original's `v2.*` tags to the fork: the release workflow, the update site and the plugin's update check all pick
the highest version number.
