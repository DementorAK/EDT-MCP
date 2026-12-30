# Features

> [!IMPORTANT]
> **EDT version compatibility:**
> Supports 1C:EDT **2027.1.0** and **2026.2.2** (Ruby); CI runs the e2e and conformance suites on both.
> **Compatibility with earlier EDT versions is not guaranteed:** the plugin may work
> there, but nothing checks it and such a problem does not block a release.
> The plugin is COMPILED against the 2027.1 target platform but **to Java 17**
> (`release 17` plus `Bundle-RequiredExecutionEnvironment: JavaSE-17`).

## Features

- 🔧 **MCP Protocol 2026-07-28** - Discovery and Skills over Streamable HTTP, the Multi-EDT proxy and stdio, with legacy handshake support
- 📊 **Project Information** - List workspace projects and configuration properties
- 🔴 **Error Reporting** - Get errors and warnings with filters, or count them by check, module or object
- 📝 **Check Descriptions** - Get check documentation from markdown files
- 🔄 **Project Revalidation** - Trigger revalidation when validation gets stuck
- 🔖 **Bookmarks & Tasks** - Read bookmarks and TODO/FIXME markers, set and remove bookmarks
- 💡 **Content Assist** - Get type info, method hints and platform documentation at any code position
- 🧪 **Query Validation** - Validate query text or saved module/method query literals in project context, with syntax/semantic diagnostics and optional DCS mode
- 🧩 **BSL Code Analysis** - Browse modules, inspect structure, read/write methods, search code, and analyze call hierarchy
- 🖼️ **Form Inspection** - Get PNG screenshots and YAML layout snapshots from the form WYSIWYG editor
- 🚀 **Application Management** - Get applications, update database, launch in debug mode, terminate EDT-launched 1C clients
- 🖱️ **Test Client** - Work in a running 1C client as a user does: read forms, fill in fields, press buttons, take screenshots
- 🎯 **Status Bar** - Real-time server status with tool name, execution time, and interactive controls
- ⚡ **Interruptible Operations** - Cancel long-running operations and send signals to AI agent
- ✏️ **Metadata Refactoring** - Create objects/members and generate supported forms; rename resolved references across BSL and metadata; preview deletions and their cleanup scope. Container-only form/XDTO deletes have no cross-object cascade
- 🧭 **Command Interface** - Read and edit a subsystem section's (or the main section's) command interface: command visibility, common and per role, placement into panel groups, and order within a group
- 🛡️ **Protection of infobase data** - Keep an infobase closed to the AI until you have anonymized it by your rules, once and in the infobase itself: [how](anonymization.md)
- 🛠️ **Tool Management** - Enable/disable tools by section, presets (All Tools, Standard, Read Only), per-tool parameter defaults
