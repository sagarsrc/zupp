# 25a — iOS Folder Editing Research → Zupp Groups Pane Spec

Sources: Apple Support 108307/108324/iph385473442; Engadget & MacRumors iOS 18 guides; vocab.design, interfacelineage.com, StackOverflow 6604356, Kinetiq (jiggle reconstructions).

## A. Findings (iOS model)

1. **Entry.** Hold icon or empty wallpaper ~0.5 s → grid enters edit ("jiggle") mode. Quick-action menu appears on release (contains "Edit Home Screen"); holding while dragging skips the menu.
2. **What jiggles.** All reorderable tiles (apps, folders, widgets), not Dock background. Taps don't launch; tap empty space exits.
3. **Jiggle (reverse-engineered, no Apple numbers).** Z-rotation ±1–2° at ~2–5 Hz (typical 2°, 0.14 s half-cycle ≈3.5 Hz), random per-item phase 0–0.25 s; optional ≤2 px translate. Snap to identity on stop.
4. **Remove badge.** ⊖ top-left overlapping icon corner (~24 dp visual, ≥44 dp target), on every app including inside folders. Tap removes with no confirm today (iOS 4–13 confirmed); "Remove from Home Screen" keeps app in App Library, never uninstalls.
5. **Folders.** Draggable as one tile; ⊖ deletes folder, returning apps to Home Screen; auto-disappears when empty. Tap folder in edit mode → zooms open, apps inside jiggle and carry badges; drag out removes, drag onto app creates sub-folder. Rename via context menu or title field; Done commits.
6. **Exit.** "Done" pill top-right (iPhone X+), tap empty space, swipe down wallpaper, Home button. Animates jiggle→rest, commits; no Save button.
7. **App Library (iOS 14–18).** Categories automatic, cannot be reordered/renamed/deleted/reassigned. iOS 18 added hidden pages and app lock/hide, not category editing. Zupp's override+custom model is already richer; borrow iOS's edit grammar only.
8. **Context menu vs edit.** Menu = single-item verbs (Remove, Rename, Edit Home Screen). Edit mode = spatial verbs (reorder, drag out). Long-press-drag enters edit; long-press-release opens menu.
9. **Motion.** Lift scales ~1.1–1.2× + shadow, 1:1 under finger; others reflow spring (~300 ms); drop settles ~200 ms. Haptics: medium on lift, light per slot, rigid on drop.
10. **iOS folder panel.** Small centered rounded panel over dim+blurred wallpaper on iPhone, not full-screen. Zupp's centered dialog matches; adopt blur scrim + scale-fade from card bounds.

## B. Zupp spec — Groups pane edit mode

Model reminder: folders = sections (built-ins + `customSections`), apps auto-classified by `categoryFor`, per-app override wins, `sectionOrder: Map<section, List<pkg>>` is *inside-folder* app order.

11. **Enter edit mode.** Long-press-hold (≥500 ms, drag accepts after long-press) on any card or pane background. Haptic LongPress. Release without drag → card action sheet. In edit mode taps open folders, not apps.
12. **Edit-mode visuals.** All cards jiggle: `rotationZ = ±2°`, period 280 ms half-cycle (~3.5 Hz), per-card phase = index * 73 ms, `active` only while edit mode is on and app is resumed; stop → animate to 0° in 120 ms. Cards lift slightly (scale 1.03, elevation +2 dp). Show ⊖ badge (top-left, 22 dp visual inside 48 dp touch) on every card: built-ins get *hide* (eye-off), custom get *delete* (trash), never destructive without undo snackbar.
13. **Reorder folders.** Drag card to reorder within the 3×4 grid; others reflow with spring (300 ms); persist an explicit order list. **New key** `groups_order` = JSON/pipe list of section ids including built-ins and customs; missing ids append in default order. (Do not overload `sectionOrder`, which is per-section app order.) Keep "Other" always last and un-draggable, not hideable (it is the overflow bucket).
14. **Hide built-ins / delete customs.** `hidden_sections` set persisted; hidden built-ins disappear from Groups and their apps fall through to `Other`; custom deletion removes from `customSections`, clears its overrides to that section (apps reclassify), removes its `sectionOrder`/`groups_order` entries. Reset: "Reset folders" in `⋮`/overflow restores `groups_order=default`, `hidden_sections=∅`, clears overrides+customs after confirm dialog ("Reset folders to automatic?").
15. **Folder modal in edit mode.** Tapping a card while in edit mode opens the modal still in edit mode: apps jiggle (1.5°, 2.5 Hz, same phase stagger), each app gets a ⊖ "Remove from folder" badge. Removing writes an override: prefer `Other` (`overrides[pkg]="Other"`) so the app stays reachable and never silently vanishes; if already `Other`, use a persisted `hidden_from_groups` set (shown greyed in Other, restorable). Long-press-drag still reorders apps (`setSectionOrder`); drop on card edge moves between sections only via existing "Move to section" release dialog.
16. **Rename.** Custom sections: tap title in modal or card context sheet → inline TextField, IME Done commits, rename migrates `customSections`, overrides values, and both order maps. Built-ins immutable.
17. **Done / Reset / Undo.** Top bar in edit mode: "Done" pill (right) exits and commits; "Reset" text button (left) with confirm; snackbar "Folder hidden — Undo | Reset" for 5 s. Exit also on tap empty grid area or swipe down on pane; never on Back while a drag is active.
18. **Haptics.** LongPress on enter; light on badge/slot tick; Medium on lift; Rigid on drop; Confirm on Done.
19. **Accessibility.** Card description "Agents folder, 6 apps"; custom actions Move up/down, Hide/Delete; badge 48 dp. Reorder possible without drag. If animator scale is 0, replace jiggle with 1.02 scale + badges. Announce "Edit mode on".
20. **Persistence keys (SharedPreferences `zupp_prefs`).** `groups_order` (list of section names), `hidden_sections` (set), `groups_edit_version=1` for migration; existing `customSections`, `overrides`, `sectionOrder` unchanged.

## C. Edge cases

- Hidden built-in with later-overridden apps → apps route to Other.
- Deleting last custom folder with modal open → close modal, snackbar Undo.
- Empty built-in: visible in edit mode (so it can be unhidden); hidden in normal mode. Custom always visible.
- Dragging near pane-strip edge clamps; never switches panes in edit mode (v1).
- Uninstalled app in override/order → prune lazily on read.
- **Rotation/process death mid-edit** → edit mode is ephemeral; order commits per drop.
- **Reset with customs** → confirm names count.
- **"Other"** never hideable/deletable/reorderable; custom name "Other" rejected.
