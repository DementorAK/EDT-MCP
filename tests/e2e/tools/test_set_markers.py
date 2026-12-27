"""
e2e tests for set_markers (kind: action): a bookmark on a module line, seen through get_markers.

A bookmark is a workspace marker, not a file, so the project on disk never changes. Every test removes what it set.
"""

from harness import (
    call, assert_ok, assert_error, assert_error_quality, assert_contains, assert_not_contains,
    assert_no_diff, e2e_test, PROJECT,
)

_MODULE = {"projectName": PROJECT, "fqn": "CommonModule.Calc"}
_LINE = 2


def _set(**arguments):
    return call("set_markers", {**_MODULE, **arguments})


def _bookmarks():
    result = call("get_markers", {"projectName": PROJECT, "markerKind": "bookmark"})
    assert_ok(result, "list the bookmarks")
    return result.text


def _done(result, action, changed, ctx):
    assert_ok(result, ctx)
    data = result.structured
    assert (data["action"], data["changed"], data["lineNumber"]) == (action, changed, _LINE), (ctx, data)
    assert data["fqn"] == "CommonModule.Calc", (ctx, data)


@e2e_test(tool="set_markers", kind="action")
def test_a_bookmark_is_created_updated_and_removed():
    first, second = "e2e set_markers first", "e2e set_markers second"
    _set(lineNumber=_LINE, action="remove")
    try:
        _done(_set(lineNumber=_LINE, text=first), "created", 1, "set a bookmark")
        listed = _bookmarks()
        assert_contains(listed, first, "get_markers lists the new bookmark")
        assert_contains(listed, "| CommonModule.Calc | Module | %d |" % _LINE, "at its module and line")
        _done(_set(lineNumber=_LINE, text=first), "unchanged", 0, "the same text again")
        _done(_set(lineNumber=_LINE, text=second), "updated", 1, "another text")
        listed = _bookmarks()
        assert_contains(listed, second, "the text is replaced")
        assert_not_contains(listed, first, "no second bookmark is left on the line")
        _done(_set(lineNumber=_LINE, action="remove"), "removed", 1, "remove it")
        assert_not_contains(_bookmarks(), second, "the bookmark is gone")
        _done(_set(lineNumber=_LINE, action="remove"), "unchanged", 0, "nothing left to remove")
    finally:
        _set(lineNumber=_LINE, action="remove")
    assert_no_diff("a bookmark is not part of the project files")


@e2e_test(tool="set_markers", kind="action")
def test_a_russian_address_reaches_the_same_module():
    text = "e2e set_markers bilingual"
    try:
        _done(_set(fqn="ОбщийМодуль.Calc", lineNumber=_LINE, text=text), "created", 1, "a Russian type token")
        assert_contains(_bookmarks(), text, "the bookmark is on the module")
    finally:
        _done(_set(lineNumber=_LINE, action="remove"), "removed", 1, "the English address removes it")
    assert_no_diff("a bookmark is not part of the project files")


@e2e_test(tool="set_markers", kind="action")
def test_bad_requests_name_the_problem_and_set_nothing():
    before = _bookmarks()
    for arguments, names, suggests in (
            ({"lineNumber": _LINE}, ["text"], ["action=set"]),
            ({"lineNumber": _LINE, "action": "remove", "text": "x"}, ["text"], ["Omit it"]),
            ({"lineNumber": 9999, "text": "x"}, ["9999"], ["1-based line"]),
            ({"lineNumber": 0, "text": "x"}, ["0"], ["1-based line"]),
            ({"lineNumber": _LINE, "text": "x", "projectName": "NoSuchProject_e2e"}, ["NoSuchProject_e2e"],
             ["list_projects"]),
            ({"lineNumber": _LINE, "text": "x", "fqn": "CommonModule.NoSuchModule_e2e"}, ["NoSuchModule_e2e"], [])):
        assert_error_quality(assert_error(_set(**arguments), str(arguments)), names=names, suggests=suggests,
                             ctx=str(arguments))
    assert _bookmarks() == before, "a refused call sets nothing"
    assert_no_diff("a refused call changes no file")
