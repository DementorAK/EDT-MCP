Lists the subsystems of a configuration, or, with `subsystemFqn`, shows one subsystem in depth: its properties, its metadata objects and its direct child subsystems. The answer is Markdown.

## When to use
- Without `subsystemFqn`: a map of all subsystems, or a search by a partial Name (`nameFilter`).
- With `subsystemFqn`: the objects assigned to one subsystem and its settings. Take the FQN from the list.

## Parameter details
- `projectName` (required) - EDT project name.
- `subsystemFqn` - the subsystem to show. Top level: `Subsystem.Sales`; a nested one repeats the segment: `Subsystem.Sales.Subsystem.Orders`.
- `recursive` - in the list the default is `true`: the whole tree; `false` lists only top-level subsystems. With `subsystemFqn` the default is `false`: only the objects assigned directly; `true` adds the objects of all nested subsystems without duplicates, and the Content header is marked `(recursive)`. To keep the answer small, read the children one by one.
- `language` - language code of the synonyms (e.g. `en`, `ru`); default: the configuration's default language. A language that is not configured gives empty synonyms, not an error.
- List only, refused together with `subsystemFqn`:
  - `nameFilter` - case-insensitive substring of the subsystem **Name**, not of its Synonym.
  - `limit` - rows shown; default from preferences (100), at most 1000.
  - `offset` - rows to skip (default 0). When more rows remain, the Total line gives the next offset; repeat with the same filters.

## The list
One row per subsystem: FQN, synonym, comment, the IncludeInCommandInterface flag, the number of objects and the number of direct child subsystems.

## One subsystem
- **Properties** - FQN, then model feature names, as `modify_metadata` takes them: `name`, `synonym`, optional `comment`, `includeInCommandInterface`, `includeHelpInContents`, `useOneCommand`, optional `explanation` and `parentSubsystem`.
- **Content** - one row per object (Type, Name, Synonym, FQN), sorted by Type then Name. The header shows the count; a subsystem without objects says *No objects in this subsystem.*
- **Child Subsystems** - direct children with FQN, Synonym and counts (omitted when there are none).

## Examples
- Whole tree: `{projectName: "MyProject"}`.
- Top level only: `{projectName: "MyProject", recursive: false}`.
- Filter by name: `{projectName: "MyProject", nameFilter: "Sales"}`.
- Content of one: `{projectName: "MyProject", subsystemFqn: "Subsystem.Sales"}`.
- Content with nested subsystems, Russian synonyms: `{projectName: "MyProject", subsystemFqn: "Subsystem.Sales", recursive: true, language: "ru"}`.
