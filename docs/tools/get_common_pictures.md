# get_common_pictures

Inventory the common pictures of a 1C configuration, or inspect one and extract its image. Parameters and examples: get_tool_guide('get_common_pictures').

## Parameters
| Parameter | Required | Type | Description |
| --- | --- | --- | --- |
| projectName | yes | string | EDT project name (required) |
| fqn | — | string | Inspect this picture, e.g. 'CommonPicture.МояКартинка' (Russian type token ОбщаяКартинка accepted); omit to list the pictures |
| variant | — | string | With fqn: which variant to decode to PNG: 'best' (the best raster variant), 'svg' (the vector variant, rasterized), or an exact variant/entry name from the 'variants' list. Omit it to return the inventory only (no image bytes). |
| language | — | string | List: synonym language code, e.g. 'en'/'ru' (default: configuration default) |
| limit | — | integer | List: max pictures listed (default 100, max 1000) |

## Guide
Lists the common pictures of a configuration with the variants each one carries, or, with `fqn`, inspects one picture and returns its image as PNG. A CommonPicture often holds several variants in a `Picture.zip`: different density, theme, interface variant, direction and glyph size, plus a vector (SVG) one.

## When to use
- Without `fqn`: an overview (Markdown, no image bytes) of all pictures. It shows at a glance a picture that ships only a legacy 8.2 raster or misses a theme or DPI variant its neighbours have.
- With `fqn`: the variants of one picture (JSON), and with `variant` the image itself.

To load or remove an image, use the `content` property of `modify_metadata`.

## Parameter details
- `projectName` (required) - EDT project name.
- `fqn` - `CommonPicture.<Name>`; the type token is bilingual, so `ОбщаяКартинка.<Имя>` is accepted too. The `<Name>` is the programmatic Name, not the synonym.
- `variant` - only with `fqn`; omit it to get the inventory without image bytes:
  - `best` - the best raster variant the picture provides;
  - `svg` - the vector variant, rasterized to PNG;
  - an exact name from `variants[].name` of a previous call.
- List only, refused together with `fqn`:
  - `language` - language **code** of the synonym next to each Name; default: the configuration's default language. A language that is not configured gives an empty synonym, not an error.
  - `limit` - pictures shown; default 100, at most 1000. **Total** still reports the full count. The limit caps pictures, not their variant rows.

## The list
A table of variants per picture:
- `Name` - the Picture.zip entry name for this variant (e.g. `Picture.png`, `400.png`, an SVG master).
- `Dpi` - the screen-density bucket (e.g. `ldpi` / `mdpi` / `hdpi`), or `-` when not set.
- `Theme` - the theme name this variant targets, or `-` for the default theme.
- `InterfaceVariant` - the interface version the variant targets (e.g. 8.5 / 8.2 / 8.2 ordinary application), or `-`.
- `Template` - `Yes` when the variant is a recolorable template picture, else `-`.
- `Glyph` - the declared glyph size as `WxH`, or `-` when no glyph size is set.
- `PictureDirection` - the layout direction the variant is for (e.g. left-to-right / right-to-left), or `-`.
- `Size` - the byte size of the variant's entry inside the Picture.zip.

An ordinary **single-image** picture (one image next to the `.mdo`, without a variant container) has one row, `Picture.png` or `Picture.svg`, with `-` in the variant columns. An empty picture gets a No picture content note. A read failure names the picture. If the reader cannot start, the entire call fails.

## One picture
```json
{
  "fqn": "CommonPicture.МояКартинка",
  "variants": [
    {
      "name": "<variant/entry name>",
      "dpi": "<density literal or '-'>",
      "theme": "<theme variant literal or '-'>",
      "interfaceVariant": "<interface variant literal or '-'>",
      "pictureDirection": "<direction literal or '-'>",
      "template": false,
      "glyphWidth": 0,
      "glyphHeight": 0,
      "contentType": "image/png",
      "sizeBytes": 1234
    }
  ],
  "selected": {
    "name": "<the chosen variant name>",
    "contentType": "image/png",
    "sizeBytes": 2048,
    "pngBase64": "<base64 PNG>"
  }
}
```
- `variants` is always present. Each entry describes one picture variant; nullable 1C enums (density / theme / interface variant / direction) are rendered as stable literal strings or `-`. An ordinary **single-image** CommonPicture (one raster/vector image, no variant container - its image is stored as a loose `Picture.png`/`.svg` next to the `.mdo`, not inside a `Picture.zip`) yields **exactly one** variant named `Picture.png` (or `Picture.svg` for a vector single image), with `-` for every variant enum; it exports like any other picture (`best`, the exact name, or `svg` for a vector single image). An **empty** `variants` array means the picture has no readable image content at all.
- `variants[].contentType` is always `image/png` (it reflects the tool's uniform PNG output format, since a requested variant is *always* emitted as PNG), but **`variants[].sizeBytes` is the RAW size of that variant's source entry inside `Picture.zip`** - for a vector variant it is the **SVG source bytes**, not the size of any rasterized PNG. Do **not** treat `variants[].sizeBytes` as a PNG byte count. Only `selected.sizeBytes` (below) is the byte size of the actually emitted PNG.
- `selected` is present **only** when a `variant` was requested **and** resolved. When you omit `variant`, `selected` is absent and **no base64 image bytes are returned** - the call is a cheap inventory read.
- `selected.contentType` is always `image/png`: every variant (raster or SVG) is emitted as PNG, and `selected.sizeBytes` is that emitted PNG's byte size.

If you request a `variant` that cannot be resolved against a picture that **does** have variants (an unknown exact name, or `svg` on a picture with no vector variant), the call **errors**: `"Unknown variant '<variant>' for CommonPicture '<fqn>'. Available: <names> (or the keywords 'best'/'svg')."`. The message lists the valid entry names so you can pick one; the error carries no `selected`/`variants` payload. A single-image picture exposes its one `Picture.png` (or `Picture.svg`) entry, so `best`, that exact name, or (for a vector single image) `svg` all resolve; an unknown name still errors with `Picture.png`/`Picture.svg` named as the available entry.

Raw SVG is never returned: a vector variant is rasterized with the platform's own rasterizer, so `selected.pngBase64` is always a viewable bitmap.

## Examples
- All pictures: `{projectName: "MyProject"}`.
- First 20 with Russian synonyms: `{projectName: "MyProject", language: "ru", limit: 20}`.
- Variants of one picture: `{projectName: "MyProject", fqn: "CommonPicture.МояКартинка"}`.
- Its best raster variant: `{projectName: "MyProject", fqn: "ОбщаяКартинка.Логотип", variant: "best"}`.
- A variant by its exact name: `{projectName: "MyProject", fqn: "CommonPicture.Logo", variant: "<name from variants>"}`.

## Notes & gotchas
- A wrong name returns "Cannot resolve CommonPicture '<fqn>'. ..."; an FQN of another object returns "'<fqn>' is not a CommonPicture (it resolves to a <EClass>).". Take the exact name from the list.
- The model is only read. The project's BM model must be available: open the project in EDT.

## Attribution
The manifest model this tool reads and its decode / rasterize approach were informed by e1c's edt-bridge `edt_picture_export` tool, licensed under Apache-2.0. No source was copied: the reader works over the public EDT picture API.

---
*Generated from the live MCP server (`get_tool_guide`) by `docs/generate_tool_docs.py`. Do not edit this file. Edit the tool's description/schema in its Java source and its guide body in `mcp/bundles/com.ditrix.edt.mcp.server/guides/<tool>.md`.*
