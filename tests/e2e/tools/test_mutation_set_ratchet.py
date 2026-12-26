"""
Ratchet: every Java tool that WRITES the model must be listed in
harness.MODEL_MUTATION_TOOLS (kind: read, pseudo-tool: not an MCP tool, like
_markdown_table_parser).

WHY THIS FILE EXISTS
--------------------
MODEL_MUTATION_TOOLS is what the reset shortcut trusts. A successful call to any tool in
it forfeits the shortcut outright, and an UNRESOLVED call to one of them (a request that
died in flight) aborts the run instead of racing a cleanup against a write the server may
still be executing. Both guarantees are only as good as the set's membership.

And the membership was hand-maintained, on the far side of a language boundary from the
tools it names. It rotted exactly as you would expect: apply_quick_fix landed on master
extending AbstractMetadataWriteTool and executing a real fix, while this set - documented
as the tools that change the BM model - had never heard of it. Nothing failed. The
shortcut simply started skipping resets after a write, and an unresolved quick fix would
have been cleaned up on top of rather than aborted on.

So the set stops being a list somebody remembers to update. The Java side already says which
tools write - by extending AbstractMetadataWriteTool, or by calling BmTransactions.write /
forceExportToDisk - and this test reads that and requires the Python side to agree. All three
signals are needed: the base class is a statement of INTENT that a writer can simply not make
(build_external_objects implements IMcpTool directly and writes anyway), so a ratchet reading
only the base class certified a set that was already missing a tool.

The write-marker check is deliberately ONE-WAY because several real writers
(rename_metadata_object, update_database, clean_project and the project tools) do not share
those Java markers. Membership itself is checked in BOTH directions below: every discovered
writer must be classified, and every classified name must still be a published tool. A ghost
entry cannot protect a renamed replacement and makes an audit look broader than it is.

Pure source inspection - no live server, so it cannot flake and it fails at the same
moment the offending tool is written.
"""

import os
import re
from pathlib import Path

from harness import MODEL_MUTATION_TOOLS, SERVER_SOURCES, declared, e2e_test, java_type_file, _fail

_TOOLS_DIR = os.path.join(SERVER_SOURCES, "tools")

# How a tool declares, in Java, that it writes. THREE signals, because one was not enough: the
# base class is a statement of INTENT, and a tool can write without making it -
# BuildExternalObjectsTool `implements IMcpTool` directly and still calls BmTransactions.write +
# forceExportToDisk, so a base-class-only ratchet certified a set that was missing it. Reading the
# mutation CALLS as well catches a writer however it is declared.
#
# forceExportToDisk counts even without a write transaction: it puts bytes on disk, and the thing
# this set protects against is a cleanup racing work the server is still doing - which a disk
# export is just as much as a model change.
_WRITE_MARKERS = (
    "extends AbstractMetadataWriteTool",
    "BmTransactions.write(",
    "forceExportToDisk(",
)

# Each tool publishes its wire name as a NAME constant; that is the string the harness sees. The constant is a
# literal or a reference to another one (EdtDialogTool.NAME = McpConstants.TOOL_EDT_DIALOG), so it is evaluated, not
# matched: a literal-only scan reads no name at all for the second form.
_WIRE_NAME_RE = re.compile(r"[a-z_0-9]+")

# Tools whose mutation calls live in a delegate the scan does not follow: tool file -> the delegate files
# that carry the marker. Checked by test_the_ratchet_actually_reads_the_write_tools, so a stale pin fails.
_DELEGATED_WRITES = {
    "dcs/DcsTool.java": ("dcs/DcsSchemaMutation.java",),
    "impl/RenameMetadataObjectTool.java": ("rename/HeadlessRename.java",),
}


def _tool_files():
    root = Path(_TOOLS_DIR)
    paths = (path.relative_to(root) for path in root.rglob("*Tool.java"))
    return sorted(path.as_posix() for path in paths
                  if path.parts[0] != "base" and path.name != "IMcpTool.java")


def _tool_name(path):
    """The wire name the tool in `path` publishes as NAME, or None when it cannot be evaluated."""
    try:
        name = declared(path, "NAME")
    except AssertionError:
        return None
    return name if isinstance(name, str) and _WIRE_NAME_RE.fullmatch(name) else None


def _has_write_marker(path):
    source = path.read_text(encoding="utf-8")
    if any(marker in source for marker in _WRITE_MARKERS):
        return True
    superclass = re.search(r"\bclass\s+" + re.escape(path.stem) + r"\s+extends\s+(\w+)", source)
    if not superclass:
        return False
    parent = Path(java_type_file(path, source, superclass.group(1)))
    return parent.is_file() and _has_write_marker(parent)


def _delegates_write(entry):
    """Whether a pinned delegate of the tool in `entry` carries a write marker."""
    return any(Path(_TOOLS_DIR, delegate).is_file() and _has_write_marker(Path(_TOOLS_DIR, delegate))
               for delegate in _DELEGATED_WRITES.get(entry, ()))


def _unread(java_files):
    """Each tool file whose wire name `_tool_name` cannot read, with why: what declared() refused, or the value."""
    described = []
    for java in java_files:
        try:
            why = "NAME is %r, not a wire name" % (declared(os.path.join(_TOOLS_DIR, java), "NAME"),)
        except AssertionError as refusal:
            why = str(refusal)
        described.append("%s (%s)" % (java, why))
    return "; ".join(described)


def _write_tools():
    """(tool name, java file) for every tool declaring itself a metadata writer."""
    found = []
    for entry in _tool_files():
        path = Path(_TOOLS_DIR, entry)
        if not _has_write_marker(path) and not _delegates_write(entry):
            continue
        # A writer whose wire name cannot be read (None) is not a pass - it is a tool this
        # ratchet cannot vouch for, which is the state it exists to prevent.
        found.append((_tool_name(str(path)), entry))
    return found


def _published_tools():
    """Every Java tool wire name currently published by a NAME constant."""
    published, unread = set(), []
    for entry in _tool_files():
        name = _tool_name(os.path.join(_TOOLS_DIR, entry))
        if name is None:
            unread.append(entry)
        else:
            published.add(name)
    if unread:
        # Skipping a tool whose name cannot be read would report its classified name as a ghost, or hide a real one.
        _fail("cannot read the NAME constant of tool(s): %s. Without every published wire name this ratchet cannot "
              "tell a ghost entry from a live one, so it refuses to report a pass." % _unread(unread))
    return published


@e2e_test(tool="_mutation_set_ratchet", kind="read")
def test_every_metadata_write_tool_is_a_known_mutation():
    """A tool that writes the model but is missing from MODEL_MUTATION_TOOLS silently
    weakens the reset shortcut AND the unresolved-write abort. Fail here, at the moment
    it is added, rather than in whichever later test inherits the leaked state."""
    writers = _write_tools()
    if not writers:
        _fail("found no model-writing tools under %s - the ratchet is looking in the wrong place "
              "and would pass no matter what happened" % _TOOLS_DIR)

    unnamed = [java for name, java in writers if name is None]
    if unnamed:
        _fail("cannot read the NAME constant of metadata-write tool(s): %s. Without the wire "
              "name this ratchet cannot check them, so it refuses to report a pass."
              % _unread(sorted(unnamed)))

    missing = sorted("%s (%s)" % (name, java) for name, java in writers
                     if name not in MODEL_MUTATION_TOOLS)
    if missing:
        _fail("these tools write the model (they extend AbstractMetadataWriteTool, or call "
              "BmTransactions.write / forceExportToDisk) but are absent from "
              "harness.MODEL_MUTATION_TOOLS: %s. A successful call to one of them must forfeit "
              "the reset shortcut, and one that dies in flight must abort the run instead of "
              "being cleaned up on top of - neither happens while the set does not know the "
              "tool. Add it to MODEL_MUTATION_TOOLS (or to DEEP_MUTATION_TOOLS if merely CALLING "
              "it, refused or not, can move the model)." % "; ".join(missing))


@e2e_test(tool="_mutation_set_ratchet", kind="read")
def test_every_classified_mutation_is_still_a_published_tool():
    """A stale name is not harmless over-inclusion: it can conceal that the replacement name was
    never classified. Pin the whole set, not only the two reflective entries that happened to
    expose this failure shape first."""
    ghosts = sorted(name for name in MODEL_MUTATION_TOOLS if name not in _published_tools())
    if ghosts:
        _fail("harness.MODEL_MUTATION_TOOLS contains names no Java tool publishes: %s. Remove a "
              "truly deleted tool and classify its replacement if it was renamed; a ghost entry "
              "cannot protect the model." % ", ".join(ghosts))


@e2e_test(tool="_mutation_set_ratchet", kind="read")
def test_the_ratchet_actually_reads_the_write_tools():
    """Guards the guard: if the markers or the layout ever change, the scan above would quietly
    find nothing and pass. Pin writers that must always be found - including the one that is only
    visible through its mutation CALLS. build_external_objects implements IMcpTool directly, so it
    is exactly what a base-class-only scan misses, and pinning it means the detection cannot
    silently narrow back to what it was."""
    names = {name for name, _ in _write_tools()}
    stale = sorted(tool for tool, delegates in _DELEGATED_WRITES.items()
                   if not Path(_TOOLS_DIR, tool).is_file() or not _delegates_write(tool))
    if stale:
        _fail("the delegated-writer pins no longer match the sources: %s. Point each pin at the tool file and "
              "the delegate that now holds its mutation calls." % ", ".join(stale))
    for expected in ("create_metadata", "modify_metadata", "build_external_objects", "dcs",
                     "rename_metadata_object"):
        if expected not in names:
            _fail("the scan did not find %r among the model-writing tools - one of the markers %r "
                  "or the NAME convention changed, and this ratchet is no longer checking what it "
                  "claims to" % (expected, _WRITE_MARKERS))
