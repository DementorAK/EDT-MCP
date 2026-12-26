"""Black-box contract tests for capability-aware confirm-preview job cancellation.

Committed jobs remain alreadyCommitted unless their owner declared a destructive
cancellation handler at start. The outcomes of a real job are checked with its
owner: test_compare_configurations.py, test_clean_project.py and test_rename_preview_job.py.
"""

from harness import (
    assert_error,
    assert_error_quality,
    assert_no_diff,
    call,
    e2e_test,
)


@e2e_test(tool="cancel_job", kind="action")
def test_cancel_job_unknown_id_is_actionable_without_confirm():
    unknown = "e2e-expired-cancellable-job"
    result = call("cancel_job", {"jobId": unknown})
    error = assert_error(result, "unknown cancellation preview")
    assert_error_quality(
        error,
        names=["jobId", unknown],
        suggests=["may have changed the project", "tool that originally created it", "new jobId", "cancel_job"],
    )
    assert_no_diff()


@e2e_test(tool="cancel_job", kind="action")
def test_cancel_job_missing_id_is_actionable():
    result = call("cancel_job", {"confirm": True})
    error = assert_error(result, "missing cancellation target")
    assert_error_quality(
        error,
        names=["jobId"],
        suggests=["tool that started the job"],
    )
    assert_no_diff()
