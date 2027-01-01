# Changelog

## [0.18.0] - Unreleased

### Added

- Added a shared animation clock and eased values for mods that animate blocks, items and cameras, so their movement stays smooth when the server lags or corrects the time.

## [0.17.0] - Unreleased

### Added

- Added text fields on the nodes of a canvas, typed in place like the numbers.
- Added a way to offer another node when a wire is dropped on a pin that does not take it.
- Added a way to open a large graph at a size that can be read, instead of always showing all of it; tidying up does the same.

## [0.16.0] - 2026-12-31

### Added

- Added context menus with icons, shortcut hints, submenus, keyboard control and a reason on items that are turned off.
- Added popovers that stay beside their control and turn to another side when the screen ends.
- Added keyboard shortcuts for screens, which stay silent while you type.
- Added screens that choose their own scale, whatever the GUI scale of the game.
- Added zoomed content that is cut and clicked in the right place, and a faster way to draw many shapes at once.
- Added a node canvas: cards with pins joined by wires, frames, values and fields on the node, and zoom that keeps text sharp.
- Added editing to the node canvas: selecting several, copying, deleting, frames around a selection, notes and a search of nodes, all with the keyboard too.
- Added `UndoStack` for undo and redo of any state, and `SidePanels` for columns that fold and change width.
- Added `GraphLayout` and Shift+Alt+T to tidy up the nodes of a canvas, a map of the graph in its corner, and wires that fade after they run.
- Added Overlays and Flow editor examples to the development playground.

## [0.15.0] - 2026-12-24

### Added

- Added screens with real inventory slots, so mods can let you take items out, shift-click them and drop them on the same screen as their settings.
- Added dragging content between controls, with Escape to cancel, scrolling near the edges of a list and tabs that open when you rest on them.
- Added a way for screens with several Redstone Link frequency pairs to choose which one a shift-click fills.
- Added a slider callback that waits until you let go of the handle.
- Added an automatic layout check that mod authors can run to find covered buttons and cut text.

### Fixed

- Fixed the scrollbar covering the right edge of lists and taking clicks meant for the buttons there.
- Fixed text fields hiding their hint in every theme but Workshop.
- Fixed item counts showing through an open dialog.

## [0.14.1] - 2026-12-12

### Fixed

- Fixed JEI not showing on library screens opened directly, and not following a screen whose size or contents changed.

## [0.14.0] - 2026-12-09

### Added

- Added a red and blue Redstone Link frequency slot pair that mods can show when Create is installed, while the library and its mods still load without Create.
- Added filling the frequency slots by dragging, clicking, or shift-clicking an inventory item, or by dragging an item from JEI, with a green highlight on the target slots.
- Added a Create example to the development playground, shown only when Create is installed.

## [0.13.0] - 2026-12-07

### Added

- Added semantic button emphasis variants (`DEFAULT`, `PRIMARY`, `SUCCESS`, `DANGER`, and `GHOST`) and optional leading icons for buttons.
- Added a compact `Badge` status pill component with translucent semantic tinting and configurable text style.
- Added inner-edge accent stripes (`AccentEdge`) for panels and cards, clipped cleanly to rounded corners.
- Added leading icon rendering and sizing for top-strip tabs.
- Added built-in `HOME`, `REFRESH`, and `TRANSFER` pixel icons.
- Added an `accentText` palette role (with source-compatible constructor defaults) across the Workshop, Dark, and Light themes, plus optional `UiSkin` painter hooks for variant-aware buttons, cards, and tab segments.

### Changed

- Changed selected button text and active top-strip tab labels in non-pixelated themes to use the theme's accent contrast colors (`accentText` and `accent`).

## [0.12.0] - 2026-12-05

### Added

- Added a way for custom components to show the vanilla tooltip of the item under the pointer.

### Fixed

- Fixed tooltips of clicked controls staying on screen after the pointer left them; focus tooltips now follow keyboard navigation only.
- Fixed item cards, item slots and inventory grids showing the item tooltip and their own tooltip at the same time.
- Fixed Workshop steppers hiding their value at their natural size.

## [0.11.0] - 2026-11-27

### Added

- Added the Workshop theme with pixel frames, inset controls, native Minecraft text, and olive selection.
- Added side tabs, reusable pixel icons, and selectable icon buttons.
- Added raised, inset and title surfaces, plus clipping, ellipsis and wrapping for styled text.
- Added help tooltips for disabled controls and keyboard focus.
- Added Workshop reference pages and style controls in the playground.

### Fixed

- Fixed keyboard focus being lost after closing dialogs.
- Fixed notifications being hidden behind dialog backdrops.

## [0.10.0] - 2026-11-08

### Added

- Added interactive curve charts with draggable control points and tangent handles, point editing, axes, grid, and customizable tooltips.

### Fixed

- Fixed option steppers that start with no value crashing on the first step.
- Fixed stepper arrows and label-only tooltips not responding until the stepper had been drawn once.

## [0.9.0] - 2026-11-06

### Added

- Added default spacing around horizontal and vertical dividers, keeping them clear of neighboring content.

## [0.8.0] - 2026-10-28

### Added

- Added radio buttons and vertical radio groups with hints, disabled options and keyboard navigation.
- Added steppers for bounded numbers and option lists, with arrows, mouse wheel and keyboard.
- Added compact information boxes that display help tooltips.
- Added position-aware tooltips, so a component can show its tooltip on part of its area.

## [0.7.0] - 2026-10-26

### Added

- Added selectable cards with independent child controls and keyboard focus.
- Added segmented selection with disabled options and keyboard navigation.
- Added built-in open and closed lock icons.

### Fixed

- Fixed custom tooltips on color swatches.

## [0.6.0] - 2026-10-26

### Added

- Added scalable item previews and selectable color swatches.
- Added an RGB and hexadecimal color picker with preview, apply and cancel.
- Added horizontal scrolling and optional local panel backgrounds.

### Fixed

- Fixed item previews appearing over modal dialogs.

## [0.5.0] - 2026-10-14

### Added

- Added Forge 1.20.1 support alongside NeoForge 1.21.1, with the same component API and development playground.
- Added a ready-to-load reference layout for every playground component category, available even before saving a layout.

### Fixed

- Fixed text selection by dragging and cursor timing in text fields across both supported loaders.

## [0.4.0] - 2026-10-09

### Added

- Added dropdown selection with option descriptions, keyboard navigation, mouse-wheel scrolling, and menus that stay visible outside scrolling panels.
- Added customizable slider readouts for percentages and other units.
- Added centered tab alignment and helpers for updating buttons and item pickers.

### Fixed

- Added a small gap between toast text lines for easier reading.

## [0.3.0] - 2026-10-07

### Added

- Added optional two-handle slider selection for ordered ranges, with mouse, scroll, keyboard, and playground editing support.
- Added optional interactive actions in modal headers.

### Changed

- Added more spacing between toast content and the left accent strip.
- Translated all documentation into US English and added a project README that clearly identifies the library as alpha and under construction.

### Fixed

- Fixed flickering at the end of toast and text fades, and kept toast accent strips inside rounded borders.
- Fixed text-field vertical alignment and clicks within field padding.
- Fixed internal tab corners so adjacent tabs form a continuous strip.
- Fixed themed tooltip layering over rendered items.
- Fixed row and column alignment and allowed screens to reserve their visible panel bounds for JEI.

## [0.2.0] - 2026-10-06

### Added

- Added `InventoryGrid` for rendering generic containers or the local player's main inventory and hotbar, with a picker mode that copies items into `ItemSlot` without changing the source inventory.
- Added custom interaction callbacks, configurable grid dimensions, and subtle hotbar highlighting for the player inventory layout.
- Added configurable `ItemSlot` backgrounds with named theme colors and arbitrary ARGB values, including playground inspector controls.
- Added a development example screen for testing inventory and JEI item drops into ghost slots.
