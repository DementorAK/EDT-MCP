"""
e2e tests for toolsets action=enable and action=disable (kind: action).

toolsets reveals (or, with action=disable, hides) tool groups for progressive
tool disclosure. It is a JSON tool that mutates only the caller's in-memory toolset
state — NEVER the project tree — so every path asserts assert_no_diff.

The live e2e server runs with progressive disclosure OFF by default, so revealing a
toolset has no effect on tools/list here (all tools are already listed); these tests
verify the tool's CONTRACT (required-arg + invalid-value errors, the enable/disable
round-trip, projects-is-ignored), including harness catalogue refresh. With progressive
disclosure ON, the round-trip also checks that the hidden comparison tools disappear.

Each test restores the toolset state it changed (disable what it enabled) so the
suite leaves the server's disclosure state as it found it.
"""

from harness import (
    _output_schemas,
    call,
    close_raw_session,
    open_raw_session,
    raw_request,
    raw_tool_call,
    rpc_message,
    assert_ok,
    assert_error,
    assert_error_quality,
    assert_no_diff,
    e2e_test,
)

# A toolset id that is real but rarely needed, used for the enable/disable round-trip
# so the test perturbs an unobtrusive group.
ROUNDTRIP_TOOLSET = "comparison"


@e2e_test(tool="toolsets", kind="action")
def test_missing_toolsets_errors_actionably():
    """No toolsets arg -> a clear required-arg error that names the parameter and
    lists the valid ids."""
    r = call("toolsets", {"action": "enable"})
    err = assert_error(r, "missing toolsets")
    assert_error_quality(
        err,
        names=["toolsets"],
        suggests=["Valid ids", "comparison"],
        ctx="missing toolsets names the param and lists the valid ids",
    )
    assert_no_diff("a rejected call must not touch the project on disk")


@e2e_test(tool="toolsets", kind="action")
def test_all_invalid_ids_error_and_name_value():
    """A toolset id that does not exist -> an error that echoes the bad value and
    lists the valid ids (no silent no-op)."""
    bad = "no_such_toolset_zzz"
    r = call("toolsets", {"action": "enable", "toolsets": bad})
    err = assert_error(r, "invalid toolset id")
    assert_error_quality(
        err,
        names=[bad],
        suggests=["Valid ids", "comparison"],
        ctx="invalid toolset id is named with the valid ids",
    )
    assert_no_diff("a rejected call must not touch the project on disk")


@e2e_test(tool="toolsets", kind="action")
def test_enable_then_disable_roundtrip_does_not_mutate_disk():
    """Enabling a valid toolset succeeds (action=enable, id in applied) and changes
    no files; disabling it again succeeds (action=disable) — which also restores the
    server state so the suite leaves disclosure as it found it."""
    before = _output_schemas()
    r = call("toolsets", {"action": "enable", "toolsets": ROUNDTRIP_TOOLSET})
    assert_ok(r, "enable a valid toolset")
    sc = r.structured or {}
    if sc.get("action") != "enable":
        raise AssertionError("action must be 'enable': %r" % sc)
    if ROUNDTRIP_TOOLSET not in (sc.get("applied") or []):
        raise AssertionError("applied must list the enabled toolset: %r" % sc)
    if "visibleToolsets" not in sc:
        raise AssertionError("envelope must report visibleToolsets: %r" % sc)
    enabled = _output_schemas()
    assert enabled is not before, "enabling must refresh the harness catalogue"
    assert "get_comparison_node" in enabled, "the revealed tool must be advertised even without an outputSchema"
    assert_no_diff("enabling a toolset must not touch the project on disk")

    # Disable again: verifies the disable path AND restores the prior state.
    r2 = call("toolsets", {"action": "disable", "toolsets": ROUNDTRIP_TOOLSET})
    assert_ok(r2, "disable the toolset again")
    if (r2.structured or {}).get("action") != "disable":
        raise AssertionError("action must be 'disable': %r" % r2.structured)
    disabled = _output_schemas()
    assert disabled is not enabled, "disabling must refresh the harness catalogue"
    assert ("get_comparison_node" in disabled) == (not sc["progressiveDisclosure"]), disabled
    assert_no_diff("disabling a toolset must not touch the project on disk")


def _listed(session):
    """The tool names tools/list gives this raw session."""
    answer = raw_request(rpc_message("tools/list", {}, "list"), session=session)
    assert answer.status == 200, answer.body
    return {tool["name"] for tool in answer.body["result"]["tools"]}


@e2e_test(tool="toolsets", kind="action")
def test_a_revealed_toolset_belongs_to_its_session():
    """What one session reveals is not listed for another; with disclosure off both list every tool."""
    opened = []
    try:
        one = open_raw_session("e2e-toolsets-one", opened=opened)
        other = open_raw_session("e2e-toolsets-other", opened=opened)
        answer = raw_tool_call(1, "toolsets", {"action": "enable", "toolsets": [ROUNDTRIP_TOOLSET]}, session=one)
        assert answer.status == 200, answer.body
        result = answer.body["result"]
        assert not result.get("isError"), result
        payload = result["structuredContent"]
        assert payload["applied"] == [ROUNDTRIP_TOOLSET], payload
        assert "get_comparison_node" in _listed(one), "the session that revealed the toolset must list its tools"
        later = open_raw_session("e2e-toolsets-later", opened=opened)
        for session in (other, later):
            listed = _listed(session)
            assert "toolsets" in listed, listed
            assert ("get_comparison_node" in listed) == (not payload["progressiveDisclosure"]), listed
    finally:
        for session in opened:
            close_raw_session(session)
    assert_no_diff("revealing a toolset must not touch the project on disk")


@e2e_test(tool="toolsets", kind="action")
def test_the_always_visible_toolset_is_ignored_not_an_error():
    """Toggling the always visible toolset is meaningless but not an error: it comes
    back in 'ignored', not 'applied', with success=true."""
    r = call("toolsets", {"action": "enable", "toolsets": "projects"})
    assert_ok(r, "toggling projects is a benign no-op")
    sc = r.structured or {}
    if "projects" not in (sc.get("ignored") or []):
        raise AssertionError("projects must be reported in 'ignored': %r" % sc)
    if "projects" in (sc.get("applied") or []):
        raise AssertionError("projects must NOT be in 'applied': %r" % sc)
    assert_no_diff("a no-op call must not touch the project on disk")
