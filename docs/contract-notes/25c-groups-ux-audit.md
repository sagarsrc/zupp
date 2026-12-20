# 25c — Groups pane UX audit (iOS-like folder editing)

## 1. Current state
- **Groups pane** (`AppLibraryPage.kt`): 3-column grid of compact cards capped at 12; overflow built-ins merge into "Other" via `cappedGroups()` (custom sections win slots, then "Other", then built-ins). Header chip toggles local `editMode` (`remember`, lost on process death); in edit mode shows `＋ Section`, a hint line, and a red X **only on custom sections** (dialog confirms removal). Built-in folders and "Other" cannot be reordered, hidden, or removed.
- **Folder modal**: tap card opens a `Dialog` with a 4-column reorderable grid. Long-press app → drag reorder (persisted via `sectionOrder`, section→List<pkg>); long-press-release without move opens `SectionPickerDialog` ("Automatic"/sections → `setSection` override). Tap opens app. No remove-app action.
- **Data** (`AppSectionRepository`): `zupp_prefs`, keys `app_section_overrides_v1` (pkg=section), `app_custom_sections_v1` (newline), `app_section_order_v1` (section=pkg|pkg). Group order is derived from `builtInSectionNames + customSections + "Other"` — no folder-order or hidden key. `setSection(null)` deletes override; `removeCustomSection` strips overrides/order.
- **Strip** (`HomeScreen.kt`): single Row translated by draw-phase `translationX`; Groups root `pointerInput` tracks horizontal drag after slop (1.5× vertical bias) and forwards dx to `onPaneDrag`; cards forward horizontal drags, vertical bails. Release: flick ≥420px/s or >50%; endpoints rubber-band.
- **Plumbing**: `AppRoot` constructs HomeScreen with section callbacks; HomeScreen passes them to AppLibraryPage.

## 2. Gaps vs iOS-style editing
1. No hold-on-empty to enter edit mode; entry only via "Edit sections" chip.
2. No folder reorder (no `folderOrder` state/model).
3. Built-in folders cannot be hidden/removed individually; "Other" can't be hidden.
4. No "remove app from folder": no per-app removal → Other/override semantics.
5. No jiggle animation, no Done affordance on card level, no Reset-to-default.
6. No undo/snackbar after remove/hide/reorder; custom removal dialog is abrupt.
7. editMode not hoisted → strip swipe/Back/settings can leave stale state.
8. Accessibility: cards lack contentDescription/custom actions; drag reorder has no TalkBack alternative; hint not announced.

## 3. Proposed interaction + state model
- **Ownership**: hoist `groupsEditMode` into `HomeScreen` (survives pane swipes, passed to AppLibraryPage for rendering; reset to false on pane change away, back press, and any modal open). Keep transient drag state (`dragFrom`, hover, offset) local.
- **Entry/exit**: long-press on Groups empty area/card (not dragging) → edit mode + haptic + jiggle. Exit: Done chip, tap empty, pane swipe away, or Back. In edit mode disable horizontal strip drags on Groups (root `pointerInput` ignores when `groupsEditMode`); card drag starts on hold and must consume events before root sees them — add a `groupsDragActive` flag checked in root drag loop.
- **Folder order**: new `folderOrder: List<String>` (incl. custom + "Other"). Persist `app_group_order_v1` (newline). `cappedGroups` takes order + hidden; unlisted built-ins follow in default order. Reorder by card drag with placeholder highlight; release persists.
- **Hide vs delete**: built-in/"Other" → `hiddenSections` keyed `app_group_hidden_v1`, excluded from output; apps keep classification and restore on unhide. Custom → existing `removeCustomSection`. Edit-mode "−" badge: custom confirms delete; built-in toggles hidden. Offer unhide via Reset or hidden-folders row.
- **Remove app from folder**: per-app `×` inside modal in edit mode (or long-press context). Mapping: custom → `setSection(pkg, "Other")` (explicit override to Other); built-in → also `setSection(pkg, "Other")`, removing from `sectionOrder` list for that section. "Other" removal: `setSection(pkg, customOrOther?)` impossible → offer "Restore automatic" (`setSection(pkg,null)`) or move picker; removing from Other should mean clear override → automatic (may return to Other if unclassified; document).
- **Reset**: `resetAll()` clears overrides, customSections, sectionOrder, group order, hidden. Call from edit-mode overflow "Reset arrangement" + confirm.
- **Cap 12**: apply hidden exclusion before cap; order determines which built-ins survive; if custom+Other>12, cap still drops lowest-order built-ins into Other; hidden folders don't consume slots. Keep `cappedGroups(groups, custom, folderOrder, hidden)`.
- **Plumbing**: AppRoot passes `groupOrder`, `hiddenSections`, `onReorderGroups(List<String>)`, `onHideSection(String)`, `onUnhideSection(String)`, `onResetSections()`; HomeScreen forwards and owns `groupsEditMode`, passes `onOpenSection` unchanged. AppSectionRepository new StateFlows + setters with SharedPreferences keys, atomic-ish batch for remove/reset.

## 4. Ranked edge cases & risks
1. Long-press vs horizontal pane drag: competing gesture detectors on card/empty; test slow hold then drag, hold then swipe, drag card past edge.
2. Drag near screen edges: no auto-scroll/margin in card reorder; dropping outside grid, off-pane, or during strip rubber-band.
3. Jiggle + drag: zIndex/animation stutter; release without move must not open modal accidentally.
4. Hidden folder then Reset: ensure hidden set cleared and order restored; hidden+override apps reappear.
5. Removing apps from "Other": Other disappears if empty; ensure it's recreated when needed and hidden state doesn't hide a recreated empty Other.
6. Folder becomes empty: custom empty section stays visible in edit mode (existing behavior); built-in empty section should not render (current behavior) — order entry stale, prune safely.
7. Modal stays in sync: openGroup computed from `groups`; after remove/reorder/hide while modal open, openGroup null/empty handling; remember keys per group.
8. Persistence/process death: editMode local lost; partial prefs writes on removeCustomSection (order/overrides/custom not atomic) can leave dangling names.
9. TalkBack: announce folder + count + edit state; custom actions Move up/down, Hide/Remove; drag reorder needs accessible move actions; Done reachable.
10. `pagingEnabled` disabled by bound gestures: edit lock must not block card taps; GestureView long-press could fire under Groups.
