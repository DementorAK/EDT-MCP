"""e2e tests for get_client_screenshot (kind: read).

The e2e EDT has no running infobase, so what a caller can reach here is the refusal contract: a client
must be running, and the answer says how to start one. The picture itself is proven live, against a
started client.
"""

from harness import assert_error, assert_error_quality, assert_no_diff, call, e2e_test


@e2e_test(tool="get_client_screenshot", kind="read")
def test_without_a_client_the_refusal_points_at_launch():
    for args in ({}, {"applicationId": "missing_e2e"}, {"launchConfigurationName": "missing_e2e", "windowId": "1"}):
        error = assert_error(call("get_client_screenshot", args))
        assert_error_quality(error, names=["client"], suggests=["launch"])
    assert_no_diff()
