# About this fork

This repository is a fork of [DitriXNew/EDT-MCP](https://github.com/DitriXNew/EDT-MCP), an MCP server plugin for
1C:EDT by DitriX, Diversus23, Jimmo910 and contributors. The fork is maintained by
Kinash Dmitry <dv.kinash@gmail.com> at [DementorAK/EDT-MCP](https://github.com/DementorAK/EDT-MCP).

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

## Version numbers

The fork has its own `MAJOR.MINOR.PATCH` numbers. They are **not comparable** with the original's 2.x numbers.

| Version | Content |
|---|---|
| 1.0.0 | The original project at commit [`e3b437c2`](https://github.com/DitriXNew/EDT-MCP/commit/e3b437c2cdec50649356e37249ede75b1d38a714) of 2026-12-24 (59 commits after its v2.33.0), with the fork's supplier, update site, version numbers and documentation |
| 1.1.0 | Working in a running test client: `get_client_ui`, `client_ui_action`, `get_client_screenshot` and the `edt-test-client` skill. The preference group **Debugging** became **Testing & Debugging** and holds every testing tool; **Applications** holds only launch configurations, applications and infobases. The Development preset keeps the testing tools on |
| 1.1.1 | Merge of the original project up to commit [`4c58241f`](https://github.com/DitriXNew/EDT-MCP/commit/4c58241f) (22 commits) |
| 1.2.0 (planned) | Merge of the original project up to commit [`eb107e4e`](https://github.com/DitriXNew/EDT-MCP/commit/eb107e4e) (22 commits), which adds `move_methods`. 102 tools instead of 123 in one division into sections, revised preferences and skills: see the [plan](plan-1.2.md). Removal of integrations with other products, semantic search, Navigator add-ons and the Privacy section: see [Functionality removed from this fork](removed-functionality.md) |
| 1.3.0 (planned) | Anonymization of connected infobases: see [below](#planned-for-130) |

The third number grows by one for each release that only fixes errors or merges the original project.

The version in the sources is the version being developed, and a local build carries it. The release workflow sets the
same number from the tag `vMAJOR.MINOR.PATCH`.

### Planned for 1.3.0

The Privacy section of the original masks data on the way to the AI. Version 1.2.0 removes it, so **until 1.3.0 the tools return
the data of an infobase as it is**. Version 1.3.0 is to anonymize a connected infobase once instead:

- **A mark on the infobase.** The description of a connected infobase stores whether it is anonymized, and the tool that
  describes the infobase returns this mark.
- **Strict mode.** With it on, an infobase without the mark is closed to debugging, screenshots, the event log and every other
  way for confidential data to reach the AI. The answer names the anonymization to run first.
- **Control references.** Anonymization returns one reference for each metadata type. Before each read of data the server checks
  that these references still have anonymized presentations. If they do not, for example after a fresh copy of the
  production infobase was loaded, the infobase is closed to reading.
- **Rules in the preferences.** Rules for each metadata type of a configuration, shared by its infobases; the state of each
  infobase; a list of infobases excluded from the check, such as test and service ones.
- **A clear warning.** Anonymization cannot be undone. A large red warning and an explicit confirmation by a person come first.
- **Nothing left in the infobase.** The work is done by an external data processor, which the user allows at its first run. The
  alternative is running code through the debugger.
- **The event log is cleared**, because it keeps the original names.

## What the fork keeps from the original

- **License.** GNU AGPL v3.0 or later. Copyright lines of the original authors stay in their files.
- **Identifiers.** Packages, bundles, features and preference keys keep the `com.ditrix.edt.mcp` prefix. Renaming them
  would make every merge from the original a conflict and would drop users' saved settings.
- **Semantic search components**, until 1.2.0 removes semantic search. The embedding engine and models are still
  downloaded from the original project's releases, pinned by checksum.

Because the plugin ids are the same, the fork and the original cannot be installed together. See
[installation](installation.md).

## For the maintainer

GitHub does not copy these repository settings to a fork:

1. **Settings → Pages → Source: GitHub Actions.** The update site `https://dementorak.github.io/EDT-MCP/` exists only after this
   and the first release.
2. **Settings → General → Features → Issues.** The plugin offers users to file issues here.
3. **Actions** enabled, a `release` environment, and a ruleset that protects `v*` tags.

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
