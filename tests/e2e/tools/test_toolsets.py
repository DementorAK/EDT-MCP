"""
e2e tests for toolsets (kind: read).

toolsets reports the tool groups (toolsets) that drive progressive tool
disclosure: each toolset's id, title, description, member tools, toolCount, whether
it is currently visible in tools/list, and whether it is the always visible group.
It is a JSON tool (data in r.structured); action=list is read-only — it must
never touch the project tree (assert_no_diff on every path).

The live e2e server runs with progressive disclosure OFF by default, so every
toolset reports visible=true and progressiveDisclosure=false here; the ON-mode
filtering (only the projects group + revealed groups appear in tools/list) is exercised in the
live redeploy loop with EDT_MCP_PROGRESSIVE_DISCLOSURE=true, not by this suite.
"""

from harness import (
    call,
    assert_ok,
    assert_error,
    assert_error_quality,
    assert_no_diff,
    e2e_test,
)

# Toolset entry fields that are part of the contract.
_ENTRY_FIELDS = ("id", "title", "description", "tools", "toolCount", "visible", "alwaysVisible")


@e2e_test(tool="toolsets", kind="read")
def test_returns_wellformed_toolset_catalogue():
    """The catalogue must be a well-formed JSON envelope: a list of toolsets, a
    count that matches it, the disclosure flag, and the always visible group that
    carries this tool. Structural invariants only (the exact set of groups
    is environment-independent but asserting it verbatim would be brittle)."""
    r = call("toolsets", {})
    assert_ok(r, "toolsets happy path")

    sc = r.structured
    if not isinstance(sc, dict):
        raise AssertionError("toolsets must populate structuredContent: %r" % sc)
    if "progressiveDisclosure" not in sc:
        raise AssertionError("envelope must carry progressiveDisclosure: %r" % sc)
    toolsets = sc.get("toolsets")
    if not isinstance(toolsets, list) or not toolsets:
        raise AssertionError("'toolsets' must be a non-empty list: %r" % toolsets)
    if sc.get("count") != len(toolsets):
        raise AssertionError("count(%r) must equal len(toolsets)(%d)" % (sc.get("count"), len(toolsets)))

    for entry in toolsets:
        if not isinstance(entry, dict):
            raise AssertionError("each toolset entry must be an object: %r" % entry)
        for field in _ENTRY_FIELDS:
            if field not in entry:
                raise AssertionError("toolset entry missing %r: %r" % (field, entry))
        if entry["toolCount"] != len(entry["tools"]):
            raise AssertionError("toolCount must equal len(tools): %r" % entry)

    always = [t for t in toolsets if t["alwaysVisible"]]
    if [t["id"] for t in always] != ["projects"]:
        raise AssertionError("exactly the projects toolset is always visible: %r" % toolsets)
    if "toolsets" not in always[0]["tools"]:
        raise AssertionError("the always visible toolset must contain the toolsets tool: %r" % always)

    assert_no_diff("a read tool must not touch the project on disk")


@e2e_test(tool="toolsets", kind="read")
def test_the_projects_toolset_is_always_visible():
    """It is visible regardless of the disclosure mode: a client can always reach the toolsets tool."""
    r = call("toolsets", {"action": "list"})
    assert_ok(r, "toolsets")
    projects = [t for t in (r.structured or {}).get("toolsets", []) if t.get("id") == "projects"]
    if not projects or projects[0].get("visible") is not True:
        raise AssertionError("the projects toolset must be visible: %r" % projects)
    assert_no_diff("a read tool must not touch the project on disk")


@e2e_test(tool="toolsets", kind="read")
def test_an_unknown_argument_is_refused():
    """toolsets can change what tools/list gives, so an argument it does not declare is refused (#1137)."""
    e = assert_error(call("toolsets", {"bogusParam": "x"}), "toolsets with an unknown param")
    assert_error_quality(e, names=["bogusParam"], suggests=["action", "toolsets"], ctx="unknown argument")
    assert_no_diff("a refused call must not touch the project on disk")
