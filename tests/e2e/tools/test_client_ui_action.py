"""e2e tests for client_ui_action (kind: action).

The e2e EDT has no running infobase, so what a caller can reach here is the refusal contract: the arguments
are checked first, then a client must be running. The actions are proven live, against started 1C clients.
"""

from harness import assert_error, assert_error_quality, assert_no_diff, call, e2e_test


@e2e_test(tool="client_ui_action", kind="action")
def test_without_a_client_the_refusal_points_at_launch():
    error = assert_error(call("client_ui_action", {"action": "click", "title": "OK"}))
    assert_error_quality(error, names=["client"], suggests=["launch"])
    assert_no_diff()


@e2e_test(tool="client_ui_action", kind="action")
def test_arguments_that_do_not_fit_the_action_are_refused():
    for args, name, hint in (
        ({"action": "click"}, "click", "title"),
        ({"action": "input", "element": "Price"}, "input", "value"),
        ({"action": "open", "link": "https://example.com"}, "link", "e1cib/"),
    ):
        error = assert_error(call("client_ui_action", args))
        assert_error_quality(error, names=[name], suggests=[hint])
    assert_no_diff()
