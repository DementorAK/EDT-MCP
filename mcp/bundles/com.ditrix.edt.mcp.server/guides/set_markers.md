Sets a bookmark with a text on a line of a BSL module, or removes it. The bookmark is an EDT mark next to the line: the module text is not changed, and the user sees it in the editor and in the Bookmarks view.

## When to use
- To leave the user a place to look at: a finding of a review, a line that needs a decision.
- To mark places you return to later in the same task. List them with `get_markers` (`markerKind=bookmark`).
- Not for TODO comments: they are part of the module text, write them with `write_module_source`.

## Parameter details
- `projectName` (required) - EDT project name.
- `fqn` (required) - the object that owns the module, e.g. `CommonModule.Prices` or `Catalog.Goods.Form.ItemForm`.
- `moduleType` - the module kind (`ObjectModule`, `ManagerModule`, ...; Russian names accepted). Omit it when the object has only one module.
- `lineNumber` (required) - 1-based line of the module.
- `action` - `set` (default) or `remove`.
- `text` - what the bookmark says; required for `set`, refused for `remove`.

## What you get
JSON: `action` - `created`, `updated` (the line had a bookmark, its text is replaced), `removed` or `unchanged` (there was nothing to do); the module address, `lineNumber`, `text` and `changed` - how many bookmarks were created, updated or removed.

## Examples
- `{projectName: "MyProject", fqn: "CommonModule.Prices", lineNumber: 42, text: "Discount is applied twice"}`
- `{projectName: "MyProject", fqn: "CommonModule.Prices", lineNumber: 42, action: "remove"}`

## Notes & gotchas
- One line holds one bookmark: setting it again replaces the text. `remove` deletes every bookmark of the line, also one the user set.
- EDT moves a bookmark together with its line while the module is edited in the editor. After a change of the file from outside the editor, check the lines with `get_markers`.
- Bookmarks live in the EDT workspace. They are not stored in the project and do not get into git.
