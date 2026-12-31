# Dock drag-and-drop and fixed four-slot layout (v1.0.39)

## Problem
- Dock icons could only be changed through Settings → Dock apps, where order was tap-order
  selection checkboxes (reordering meant deselecting and reselecting).
- The dock rendered `dockApps + Add` with equal weights, so adding/removing an app changed every
  tile's width and shifted icons.
- Long-pressing a dock icon only entered Home edit mode; there was no drag path to reorder or
  unpin, and apps dragged out of the drawer could only be dropped on the Home grid.

## Changes
- **Fixed 4-slot dock**: always four equal slots (apps, Add tile at the first empty slot, quiet
  empty slots after) so icons stay anchored when the dock isn't full.
- **Dock drag**: long-press a dock icon and drag horizontally to reorder; drag it above the dock
  to unpin (and drop on a free Home cell to move it there). Target slot highlights and a floating
  icon follows the finger; a top pill explains the remove/home move action.
- **Home edit mode**: dock icons show the same gray × remove badge as Home tiles and stay
  draggable; the stationary long-press still enters Home edit mode.
- **Drag into dock**: apps dragged from the App Drawer (drawer drag overlay now watches dock slot
  bounds and shows "Drop on dock to pin") or dragged from the Home grid onto the dock replace the
  target slot or append on empty slots. Existing dock icons are moved instead of duplicated.
- **Dock editor sheet**: added a fixed four-slot preview at the top with drag-to-reorder and
  one-tap × removal; list checkboxes remain for adding/removing apps.
- Pure ordering rules live in `DockLayout` (`dropNew`, `moveToSlot`, `move`, `remove`) with unit
  tests in `DockLayoutTest`.
- Reduced `HomeGestureLayer` long-press swipe guard from 450 ms to 300 ms and dock long-press to
  340 ms so a vertical drag started right after haptic feedback isn't stolen as a Home swipe.

## Verification
- `:app:assembleRelease :app:testDebugUnitTest :app:lintDebug` pass.
- On Pixel 10 (Wi-Fi adb): dock reorder (Chrome moved to slot 0), drag-out move to Home grid
  (ChatGPT unpinned to cell 12), fixed 4-slot layout with Add tile, long-press edit mode × badges,
  and Settings export confirmed the exact dock package order.
