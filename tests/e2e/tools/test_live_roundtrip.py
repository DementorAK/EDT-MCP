"""
ATTENDED live-infobase ROUND-TRIP suite - the part of the debug/profiling coverage that a
headless run cannot reach.

Every OTHER e2e file asserts the realistic *no-infobase* contract: in CI there is no running
infobase and no debug session, so the genuine happy path of those runtime tools is an actionable
SENTINEL (see test_wait_for_break, test_terminate_launch, ...). This file covers what they
cannot, end to end against a live infobase:
  1. a real breakpoint SUSPEND, or a debug_pause of running code -> inspect
     (get_variables / evaluate_expression) -> RESUME;
  2. a launch id MINTED by launch and CONSUMED by its siblings (debug_status /
     terminate_launch; profiling start -> get_profiling_results -> profiling stop).

The code that runs is the fixture's own OnStart handler (the managed application module of
TestConfiguration): every client start executes it, so no test extension is needed in the infobase.

Each test is GATED behind requires_live_infobase(): it SKIPS (E2ESkip, NOT a failure) unless
EDT_MCP_LIVE_INFOBASE=1. An attended operator runs them explicitly:

    EDT_MCP_LIVE_INFOBASE=1 python tests/e2e/run_all.py --project TestConfiguration \
        --filter test_live_

Preconditions for the live run (the attended operator owns these):
  - EDT open on the TestConfiguration workspace, MCP up on :8765;
  - a runtime-client launch config named LIVE_LAUNCH_CONFIG ("TestConfiguration Thin Client"
    by default) pointing at the infobase.

Isolation: every test, at BOTH ends, terminates its own launch config (targeted by name - not a
blanket all=true kill, which can disturb EDT's shared infobase-connection registry) and waits for
the infobase to go quiet. Each debug test passes the launch's applicationId EXPLICITLY to
wait_for_break, so an async-starting launch is awaited, not missed. A live EDT may incidentally
re-touch a metadata .mdo with a CRLF normalization while updating the infobase, so each test ends
with assert_no_substantive_diff() (tolerant of a line-ending-only touch, but still failing a real
content change or a new/deleted file).
"""

import os
import time

from harness import (
    E2ECallTimeout,
    call,
    assert_contains,
    assert_ok,
    assert_no_substantive_diff,
    e2e_test,
    follow_pending,
    requires_live_infobase,
    wait_until_no_running_launch,
    wait_for_project_ready,
    _fail,
    PROJECT,
    PROJECT_DIR,
    LIVE_LAUNCH_CONFIG,
)

# The breakpoint target: the last statement of OnStart, located at run time so the tests survive
# edits above it. Sum is 42 there.
START_MODULE = {"fqn": "Configuration", "moduleType": "ManagedApplicationModule"}
START_STATEMENT = "Message(Greeting"


def _quiet_infobase():
    """Setup + teardown: terminate OUR launch config and wait for it to go down. Run at
    BOTH ends of each test so a lingering client from a prior run cannot leak a
    connection into the next launch.

    Targeted on LIVE_LAUNCH_CONFIG by name — NOT a blanket terminate_all_live_launches
    (all=true). A blanket kill would also tear down unrelated launches (e.g. IRP) and
    can disturb EDT's shared infobase-connection registry, after which a fresh debug
    launch fails with "Connection is not registered for infobase …" / "project is on
    'closing' phase". Terminating only our own config keeps the blast radius minimal."""
    try:
        call("terminate_launch", {"launchConfigurationName": LIVE_LAUNCH_CONFIG})
    except E2ECallTimeout:
        # A timeout here means the server is STILL running that call; swallowing it would let the
        # run continue against state it is changing. The orchestrator aborts on it.
        raise
    except Exception:
        pass
    wait_until_no_running_launch(config_name=LIVE_LAUNCH_CONFIG, timeout=60)


def _ready_for_launch():
    """Setup: quiet the infobase AND wait for every project to be fully indexed (state
    'ready', not 'building'/'not_available'). A debug launch or breakpoint against a
    project whose derived data is still being computed fails with "Project build in
    progress" (or the breakpoint silently never binds), so block until the index has
    settled. Relevant when a heavy preceding run (e.g. the full headless suite) left
    EDT re-indexing, or when EDT was only just opened."""
    _quiet_infobase()
    wait_for_project_ready(timeout=180)


def _start_line():
    """The 1-based line of START_STATEMENT in the fixture's managed application module."""
    path = os.path.join(PROJECT_DIR, "src", "Configuration", "ManagedApplicationModule.bsl")
    with open(path, encoding="utf-8-sig") as f:
        for number, line in enumerate(f, start=1):
            if START_STATEMENT in line:
                return number
    _fail("the fixture's OnStart has no '%s' statement" % START_STATEMENT)


def _debug_launch(ctx):
    """Start LIVE_LAUNCH_CONFIG under the debugger and return its applicationId."""
    launch = follow_pending(call("launch", {"launchConfigurationName": LIVE_LAUNCH_CONFIG, "mode": "debug"}), ctx)
    assert_ok(launch, ctx)
    app_id = (launch.structured or {}).get("applicationId")
    if not app_id:
        _fail("the debug launch answer carried no applicationId: %r" % (launch.structured,))
    _wait_until_running(app_id)
    return app_id


def _wait_until_running(app_id, timeout=90):
    """launch answers before the client starts. Until it runs, the siblings may still see an ended
    launch of the same application, so poll debug_status first, as the launch answer asks."""
    deadline = time.time() + timeout
    state = None
    while time.time() < deadline:
        launches = (call("debug_status", {"applicationId": app_id}).structured or {}).get("launches") or []
        state = [lp.get("state") for lp in launches if lp.get("applicationId") == app_id]
        if any(s in ("running", "suspended") for s in state):
            return
        time.sleep(0.5)
    _fail("the debug launch of %r did not start within %ss, last state %r" % (app_id, timeout, state))


# ──────────────────────────────────────────────────────────────────────────────
# 1. Debug round-trip — set_breakpoint -> debug launch -> SUSPEND -> inspect -> RESUME
# ──────────────────────────────────────────────────────────────────────────────
@e2e_test(tool="wait_for_break", kind="read")
def test_live_debug_breakpoint_suspend_inspect_resume():
    """The full interactive-debug chain against a live infobase:

        set_breakpoint (the last statement of OnStart)
          -> launch(mode=debug)                                      [DEBUG launch]
          -> wait_for_break                                          [SUSPEND observed]
          -> evaluate_expression("Sum + 1") == "43"                  [live frame eval]
          -> get_variables                                           [frame readable]
          -> resume                                                  [thread released]

    Asserts the observable suspend (hit:true with a frameRef on the expected module/
    line) AND a real evaluation in that frame. This is the crown-jewel round-trip:
    none of it is reachable headlessly. A tool that never suspended, returned a
    phantom frame, or evaluated against no frame would fail.
    """
    requires_live_infobase("drives a real breakpoint suspend/resume")
    bp_id = None
    try:
        _ready_for_launch()  # quiet the infobase + wait for the index to be fully built
        line = _start_line()
        bset = call("set_breakpoint", {
            "projectName": PROJECT,
            **START_MODULE,
            "lineNumber": line,
        })
        assert_ok(bset, "set breakpoint on the last statement of OnStart")
        bp_id = (bset.structured or {}).get("breakpointId")

        app_id = _debug_launch("debug launch that stops in OnStart")

        # Block until the breakpoint trips. Pass the minted applicationId EXPLICITLY:
        # auto-resolution errors out fast if the async launch is not yet 'active', while
        # an explicit id makes wait_for_break WAIT (up to timeout) for THAT launch to
        # suspend.
        brk = call("wait_for_break",
                   {"applicationId": app_id, "timeout": 150})
        sc = brk.structured or {}
        if sc.get("hit") is not True:
            _fail("expected a breakpoint SUSPEND (hit:true), got structured=%r" % (sc,))
        frames = sc.get("frames") or []
        if not frames:
            _fail("suspend snapshot carried no stack frames: %r" % (sc,))
        frame_ref = sc.get("topFrameRef") or frames[0].get("frameRef")
        if not frame_ref:
            _fail("no usable frameRef in the suspend snapshot: %r" % (sc,))
        # The top frame should be the managed application module — proves the right breakpoint tripped — named by the
        # pair set_breakpoint takes, in the project it lives in.
        top = frames[0]
        if top.get("fqn") != START_MODULE["fqn"] or top.get("moduleType") != START_MODULE["moduleType"] \
                or top.get("project") != PROJECT:
            _fail("top frame is not the managed application module by its address: %r" % (top,))
        if "modulePath" in top or any(".bsl" in str(v) for v in top.values()):
            _fail("a frame must not carry a module path: %r" % (top,))

        # Evaluate a BSL expression in the SUSPENDED frame: Sum is 42 there.
        ev = call("evaluate_expression", {"frameRef": frame_ref, "expression": "Sum + 1"})
        assert_ok(ev, "evaluate Sum + 1 in the suspended frame")
        val = str((ev.structured or {}).get("value", "")).strip()
        if val != "43":
            _fail("evaluate_expression('Sum + 1') must be 43 in the live frame, got %r (%r)"
                  % (val, ev.structured))

        # Variables must be readable in that frame (success, even if the count is small).
        gv = call("get_variables", {"frameRef": frame_ref})
        assert_ok(gv, "read variables from the suspended frame")
        if (gv.structured or {}).get("success") is not True:
            _fail("get_variables must succeed on a live frame, got %r" % (gv.structured,))
        if (gv.structured or {}).get("pending"):
            _fail("the locals of a suspended frame must not stay pending, got %r" % (gv.structured,))

        # Release via the NO-ARGUMENT convenience path (the tool resolves the single
        # active launch and resumes its target). For a 1C target this exercises the
        # thread-granularity fallback: target.canResume() is false while a thread is
        # suspended, so resume must release the suspended thread(s) rather than
        # dead-end at "debug target cannot resume". (test_live_profiling covers the
        # explicit threadId path.)
        rz = call("resume", {})
        assert_ok(rz, "resume the single active launch via the no-argument convenience")
        if (rz.structured or {}).get("resumed") is not True:
            _fail("no-arg resume must report resumed:true, got %r" % (rz.structured,))
    finally:
        if bp_id:
            try:
                call("remove_breakpoint", {"breakpointId": bp_id})
            except E2ECallTimeout:
                raise  # see _quiet_infobase: a timed-out call is never best-effort
            except Exception:
                pass
        _quiet_infobase()
    assert_no_substantive_diff("a debug round-trip must not touch the project on disk")


@e2e_test(tool="debug_pause", kind="read")
def test_live_debug_pause_running_session_inspect_resume():
    """Pausing running code with NO breakpoint set:

        launch(mode=debug)                        [DEBUG launch, no breakpoint]
          -> debug_pause(applicationId)           [suspend requested AND observed]
          -> wait_for_break                       [the same stop, already suspended]
          -> evaluate_expression / get_variables  [the returned frame is live]
          -> debug_pause again                    [answers from the existing stop]
          -> resume                               [released]

    1C pauses at the next BSL statement the session runs; a client that has just started
    runs its startup handlers at once, so the pause lands well inside the window.
    """
    requires_live_infobase("pauses a real running debug session")
    try:
        _ready_for_launch()
        app_id = _debug_launch("debug launch to pause")

        # The launch registers its debug target asynchronously; until it does, debug_pause
        # refuses with "still starting" and sends no request.
        deadline = time.time() + 90
        while True:
            p = call("debug_pause", {"applicationId": app_id, "timeout": 60})
            if (p.is_error and "still starting" in (p.error_text() or "")
                    and time.time() < deadline):
                time.sleep(0.5)
                continue
            break
        assert_ok(p, "pause the running debug session")
        sc = p.structured or {}
        if sc.get("paused") is not True or sc.get("state") != "suspended":
            _fail("expected paused:true, state:'suspended', got %r" % (sc,))
        if sc.get("alreadySuspended") is not False:
            _fail("nothing was suspended before the call, so this pause must be fresh: %r" % (sc,))
        frames = sc.get("frames") or []
        frame_ref = sc.get("topFrameRef")
        if not frames or not frame_ref or frames[0].get("frameRef") != frame_ref:
            _fail("the pause must return the stack with topFrameRef = frames[0]: %r" % (sc,))
        if not frames[0].get("fqn") or not frames[0].get("moduleType") or not frames[0].get("line"):
            _fail("the top frame must locate the BSL line it paused on: %r" % (frames[0],))

        # wait_for_break reads the same stop. Compare the stop, not the id: a SUSPEND event
        # dispatched after the poll mints a second threadId for it, and both must address it.
        def _stop(s):
            top = (s.get("frames") or [{}])[0]
            return (s.get("threadName"), top.get("fqn"), top.get("moduleType"), top.get("name"), top.get("line"))

        w = call("wait_for_break", {"applicationId": app_id, "timeout": 5})
        ws = w.structured or {}
        if ws.get("hit") is not True or _stop(ws) != _stop(sc):
            _fail("wait_for_break must report the paused stop %r, got %r" % (_stop(sc), ws))
        for tid in (sc.get("threadId"), ws.get("threadId")):
            assert_ok(call("get_variables", {"threadId": tid, "frameIndex": 0}),
                      "threadId %r handed out for this stop must still address it" % (tid,))

        ev = call("evaluate_expression", {"frameRef": frame_ref, "expression": "2 + 2"})
        assert_ok(ev, "evaluate in the paused frame")
        val = str((ev.structured or {}).get("value", "")).strip()
        if val != "4":
            _fail("evaluate_expression('2 + 2') must be 4 in the paused frame, got %r (%r)"
                  % (val, ev.structured))
        gv = call("get_variables", {"frameRef": frame_ref})
        assert_ok(gv, "read variables from the paused frame")

        # A second pause of a paused session sends nothing and returns the same stop.
        p2 = call("debug_pause", {"applicationId": app_id, "timeout": 5})
        s2 = p2.structured or {}
        if (s2.get("paused") is not True or s2.get("alreadySuspended") is not True
                or _stop(s2) != _stop(sc)):
            _fail("a second pause must return the existing stop (alreadySuspended:true, "
                  "same thread and frame); first %r, second %r" % (sc, s2))

        rz = call("resume", {"applicationId": app_id})
        assert_ok(rz, "resume the paused session")
        if (rz.structured or {}).get("resumed") is not True:
            _fail("resume must report resumed:true, got %r" % (rz.structured,))
    finally:
        _quiet_infobase()
    assert_no_substantive_diff("a pause round-trip must not touch the project on disk")


# ──────────────────────────────────────────────────────────────────────────────
# 2. Launch-id round-trip — id minted by debug launch, consumed by status + terminate
# ──────────────────────────────────────────────────────────────────────────────
@e2e_test(tool="debug_status", kind="read")
def test_live_launch_id_consumed_by_status_and_terminate():
    """The applicationId a DEBUG launch mints must round-trip through its siblings:

        debug launch -> handle carries applicationId
          -> debug_status lists THAT applicationId as a live debug launch
          -> terminate_launch(projectName+applicationId) kills exactly that launch

    Proves the id is a real, consumable handle (not a cosmetic string) and that the
    sibling tools agree on it. We launch in debug mode WITHOUT a breakpoint, so the
    client simply runs while we observe the live session.
    """
    requires_live_infobase("mints and consumes a real launch applicationId")
    app_id = None
    try:
        _ready_for_launch()  # quiet the infobase + wait for the index to be fully built
        app_id = _debug_launch("debug-mode launch to mint an applicationId")

        # debug_status must report the same id among the live launches.
        found = False
        deadline = time.time() + 60
        while time.time() < deadline and not found:
            st = call("debug_status", {"applicationId": app_id})
            for lp in (st.structured or {}).get("launches", []) or []:
                if lp.get("applicationId") == app_id:
                    found = True
                    break
            if not found:
                time.sleep(2)
        if not found:
            _fail("debug_status did not list the minted applicationId %r" % (app_id,))

        # Consume the id from the OTHER end: terminate exactly that launch. debug_status
        # just proved this launch is LIVE, so terminate must REALLY kill it — assert a
        # real-kill result code ('terminated'/'force_terminated'/'already_terminated'/
        # 'detached') and NOT the 'not_found' sentinel (which would mean the id round-trip
        # silently matched nothing — a regression). assert_ok already caught a rejected
        # selection (validateSelection -> ToolResult.error).
        term = call("terminate_launch", {"projectName": PROJECT, "applicationId": app_id})
        assert_ok(term, "terminate the launch by its minted applicationId")
        term_text = (term.text or "").lower()
        if "not_found" in term_text:
            _fail("terminate_launch found no live launch for the minted id (debug_status "
                  "proved it live, so a real kill was expected): %s" % ((term.text or "")[:300]))
        if "terminated" not in term_text and "detached" not in term_text:
            _fail("terminate_launch did not report a real-kill result for the live launch: %s"
                  % ((term.text or "")[:300]))
    finally:
        _quiet_infobase()
    assert_no_substantive_diff("a launch/status round-trip must not touch the project on disk")


# ──────────────────────────────────────────────────────────────────────────────
# 3. Profiling round-trip — start -> (run) -> results -> stop, keyed by applicationId
# ──────────────────────────────────────────────────────────────────────────────
@e2e_test(tool="get_profiling_results", kind="read")
def test_live_profiling_start_results_stop_roundtrip():
    """Performance-measurement round-trip on a live debug session:

        debug launch -> wait_for_break -> profiling(start, appId)
          -> resume -> get_profiling_results -> profiling(stop, appId)

    Asserts start/stop accept the applicationId and report active/stopped state, and
    that get_profiling_results returns cleanly (either real per-line data or the
    explicit 'no results' shape — both are valid; a crash/leak is not). Keyed on the
    same applicationId the launch minted, proving the id threads the whole chain.
    """
    requires_live_infobase("drives line-level profiling on a live session")
    app_id = None
    bp_id = None
    try:
        _ready_for_launch()  # quiet the infobase + wait for the index to be fully built
        line = _start_line()
        bset = call("set_breakpoint", {
            "projectName": PROJECT, **START_MODULE, "lineNumber": line,
        })
        assert_ok(bset, "breakpoint so the session pauses while we enable profiling")
        bp_id = (bset.structured or {}).get("breakpointId")

        app_id = _debug_launch("debug-mode launch for profiling")

        # Explicit applicationId (see the debug round-trip note): wait for THIS launch.
        brk = call("wait_for_break", {"applicationId": app_id, "timeout": 150})
        brk_sc = brk.structured or {}
        if brk_sc.get("hit") is not True:
            _fail("profiling round-trip never suspended: %r" % (brk_sc,))
        thread_id = brk_sc.get("threadId")

        started = call("profiling", {"action": "start", "applicationId": app_id})
        assert_ok(started, "start profiling on the live session")
        if (started.structured or {}).get("active") is not True:
            _fail("profiling start must report active:true, got %r" % (started.structured,))

        # Let the profiled code run to completion (resume by the precise thread id).
        call("resume", {"threadId": thread_id} if thread_id else {})
        time.sleep(3)

        results = call("get_profiling_results", {})
        assert_ok(results, "get_profiling_results returns cleanly")
        assert_contains(results.text, "Measurement:", "profiling read names the measurement or none")
        assert_contains(results.text, "Time unit: ms", "profiling timings have explicit units")

        stopped = call("profiling", {"action": "stop", "applicationId": app_id})
        assert_ok(stopped, "stop profiling on the session")
        if (stopped.structured or {}).get("stopped") is not True:
            _fail("profiling stop must report stopped:true, got %r" % (stopped.structured,))
    finally:
        if bp_id:
            try:
                call("remove_breakpoint", {"breakpointId": bp_id})
            except E2ECallTimeout:
                raise  # see _quiet_infobase: a timed-out call is never best-effort
            except Exception:
                pass
        _quiet_infobase()
    assert_no_substantive_diff("a profiling round-trip must not touch the project on disk")
