"""e2e tests for get_client_ui (kind: read).

The e2e EDT has no running infobase, so what a caller can reach here is the refusal contract. Reading
itself is proven live, against started 1C clients.
"""

from harness import assert_error, assert_error_quality, assert_no_diff, call, e2e_test


@e2e_test(tool="get_client_ui", kind="read")
def test_without_a_client_the_refusal_points_at_launch():
    for args in ({}, {"applicationId": "missing_e2e"}, {"table": "List", "columns": ["Description"], "limit": 5}):
        error = assert_error(call("get_client_ui", args))
        assert_error_quality(error, names=["client"], suggests=["launch"])
    assert_no_diff()


@e2e_test(tool="get_client_ui", kind="read")
def test_columns_without_a_table_are_refused():
    error = assert_error(call("get_client_ui", {"columns": ["Description"]}))
    assert_error_quality(error, names=["columns"], suggests=["table"])
    assert_no_diff()
