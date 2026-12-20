# 20a — Gesture stack audit (read-only)

Scope: `core/gesture/GestureEngine.kt`, `core/gesture/GestureView.kt`,
`core/gesture/GestureContract.kt`, `core/model/Gesture.kt`,
`app/src/test/kotlin/com/zupp/gestures/GestureEngineTest.kt`.
Ground rule "do not run Gradle" respected; results are from line-by-line trace of the
normative algorithm and all 35 unit tests.

## Verdict

`GestureEngine` matches the normative algorithm on every checked point:

- Double-tap arming/consumption/staleness (`> doubleTapTimeoutMs`, inclusive boundary),
  double-tap slop (inclusive), tap slop/duration (inclusive), swipe thresholds (inclusive),
  horizontal-vs-vertical tie rules, and `DOUBLE_TAP_SWIPE_*` vs horizontal swipe priority.
- Swipes and double-tap-swipes clear any pending tap; a new tap replaces it; `reset()`
  and `CANCEL` clear all state.
- Two-finger priority pinch → rotation → vertical swipe; inclusive scale/angle/centroid
  thresholds; shortest-arc rotation normalization into `(-180, 180]`; positive screen
  `atan2` (y-down) mapped to `ROTATE_CLOCKWISE`.
- Pointer-lift semantics: first `UP` with `< 2` pointers resolves from the last complete
  pair; remaining single-finger movement is suppressed (`AwaitingFinalLift`) until the
  final empty `UP`; a second pointer during an armed tap disarms without emitting.
- `GestureView` mapping is exact: `ACTION_POINTER_DOWN` sends all pointers as `DOWN`,
  `ACTION_POINTER_UP` excludes `actionIndex`, `ACTION_UP`/`CANCEL` send empty lists,
  `eventTime` is used, `getPointerId/getX/getY` are view-local. Trail is bounded
  (`MAX_FRAMES = 32`), time-pruned in `onDraw`, and only redraws while frames remain.
  No UIKit/Compose host issue found inside these files.
- `GestureId`/`GestureContract` match the frozen model contract (13 + 4, order, categories).

## Findings

### 1. LOW–MEDIUM — Tracked pair is positional, so a 3-finger lift swaps physical fingers
**File:** `app/src/main/kotlin/com/zupp/gestures/core/gesture/GestureEngine.kt:53-60`
(also `:64-66`)

`TwoFinger` stores `lastFirst/lastSecond` from `points[0]/points[1]` on **every** sample
with `>= 2` pointers, including an `UP` sample left after one of three fingers lifts.
When pointer index 0 lifts, `GestureView` produces `UP` with the remaining
`[p1, p2]`; the engine overwrites `lastFirst=p1, lastSecond=p2` while `first/second`
were `(p0, p1)`. The next lift then resolves a phantom gesture against a mismatched pair.

Repro (stationary 3-finger touch): `p0=(300,400)`, `p1=(500,400)`, `p2=(300,600)`.
Start pair is `(p0,p1)` (angle 0°, dist 200). Lift `p0` (`UP [p1,p2]`), then lift `p1`
(`UP [p2]`): last pair `(p1,p2)` has dist 282.8 → scale 1.414 ≥ 1.25 → spurious
`PINCH_OUT`. Lifting `p1` first gives remaining `(p0,p2)` angle 90° → spurious
`ROTATE_CLOCKWISE`.

Note: the contract's "only the first two entries in `pointers` are used" makes this
partly contract-sanctioned, but pointer identity should be the first two *tracked*
pointers; the current behavior is a real runtime bug for 3-finger input.

**Fix:** In `TwoFinger`, store the initial `PointerSample.id`s (e.g. `firstId`,
`secondId`) and update `lastFirst/lastSecond` only from matching ids (or track a
`Map<Int, PointerSample>` of the two ids and drop/ignore a finger that lifts). If a
tracked finger lifts while `>=2` pointers remain, resolve or ignore that pair
instead of adopting the shifted indices. Add a test: 3-finger down, lift pointer
index 0, move/lift remaining, assert `null` (and no pinch/rotate/swipe).

### 2. INFO — Armed double tap bypasses tap duration/slop (matches contract literally)
**File:** `app/src/main/kotlin/com/zupp/gestures/core/gesture/GestureEngine.kt:101-113`

After the first tap, a second single-pointer press that lands within
`doubleTapSlopPx` but is held longer than `tapMaxDurationMs` or moves between
`tapSlopPx` and `swipeMinDistancePx` still emits `DOUBLE_TAP` on lift
(`if (touch.doubleTapArmed) return GestureId.DOUBLE_TAP` runs before the tap
duration/slop check). This is exactly what the normative text specifies
("Else → DOUBLE_TAP"), so it is not a code deviation; flagging as a product/UX
decision in case the contract should also require the second session to satisfy
the tap rule (or treat a long hold as a cancelled double tap).

### 3. INFO — Test coverage gap for finding #1
**File:** `app/src/test/kotlin/com/zupp/gestures/GestureEngineTest.kt:252-262`

`thirdPointerDoesNotAffectPairOrResolveOnItsLift` only lifts the third pointer
(index 2), which keeps `[p0, p1]` in slots 0/1 and therefore passes. Add a case
lifting pointer index 0 (or 1) of a 3-pointer stream to catch the positional swap.
