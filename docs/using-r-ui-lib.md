# Using R-Ui Lib in another mod

R-Ui Lib is a Forge 1.20.1 or NeoForge 1.21.1 dependency installed as a separate mod. A mod that uses
its components compiles against the library JAR and declares the dependency
so the client loads both JARs. The library JAR is not embedded in the
consumer's JAR.

## Downloading and installing

Each release provides two files:

- `r_ui_lib-1.21.1-neoforge-<version>.jar`: library to install on the client.
- `r_ui_lib-1.21.1-neoforge-<version>-sources.jar`: source code for browsing in an IDE.

Install only the first file in the Minecraft instance's `mods` directory.
The sources JAR is not loaded by the game.

## Building a consuming mod

Copy the runtime JAR into a `libs/` directory in the consuming project and add
it to the Gradle classpath:

```groovy
dependencies {
    implementation files("libs/r-ui-lib-neoforge-0.5.0.jar")
}
```

The JAR contains `META-INF/neoforge.mods.toml`, so ModDevGradle also loads it
during development runs. Players install R-Ui Lib separately from the
consuming mod.

In the consuming mod's `META-INF/neoforge.mods.toml`, declare that the library
is required on the client:

```toml
[[dependencies.${mod_id}]]
modId="r_ui_lib"
type="required"
versionRange="[0.5.0,)"
ordering="AFTER"
side="CLIENT"
```

Public classes are in `com.radaeli.ruilib.ui`. Components that create or use
screens must be referenced only from the consuming mod's client-side code.

Choose the global appearance once in the mod's client-side initializer:

```java
UiThemes.setGlobalTheme(UiTheme.DARK); // or UiTheme.LIGHT
```

See [Themes and visual tokens](ui-theming.md) for the palette and token API,
as well as screen and component overrides.

## Dropdown selection

`Select<T>` chooses one value from a non-empty list. Each option can include a
tooltip explaining its value. `UiScreen` renders the open menu above the
component tree, including inside scroll views and modals, and keeps it within
the viewport by opening upwards when needed.

```java
Select<String> mode = new Select<>(List.of(
        new Select.Option<>("last", Component.literal("Last mode"),
                Tooltip.of(Component.literal("Resume the mode you last used."))),
        new Select.Option<>("free", Component.literal("Free flow"))
), "last", value -> saveMode(value));
```

Click to open and choose an option. Arrow keys, Home and End move the highlight;
Enter or Space confirms it. The mouse wheel moves through options. Escape or
an outside click dismisses the menu without changing the value; Tab closes it
and moves focus. `setValue(value)` updates selection without firing the callback.
The selected option's tooltip is also available when the menu is closed.
Use the select inside `UiScreen` to receive popup rendering and input routing.

## Slider with an optional range selection

For a percentage readout, use `slider.setValueFormatter(value -> Math.round(value) + "%")`.
This changes only the displayed text; callbacks still receive numeric values.

`Slider` constructors still create a single handle. `setValues(lower, upper)`
enables selection with two handles; `value()` returns the lower value, and
`upperValue()` returns the upper value, or `null` in single-handle mode.

```java
Slider slider = new Slider(0, 1000, 10, 1, lower -> { });
slider.setValues(10, 100);
slider.setOnRangeChange((lower, upper) -> {
    // Called when either endpoint changes; upper is null in single-handle mode.
    updateSelection(lower, upper);
});
slider.setUpperValue(150); // changes the upper value
slider.setUpperValue(null); // returns to a single handle
```

Values are clamped to the range and snapped to the step. `setValues` and
`setUpperValue` reject pairs with `upper <= lower` after snapping. During
dragging, scrolling, and keyboard input, handles stop before crossing.
Changing the range or step through the API adjusts both values and preserves
their order. The constructor callback receives lower-value changes;
`setOnRangeChange` receives changes to either endpoint.

Clicking or scrolling selects the nearest handle. While focused, Space switches
the active handle, and arrows, Home/End, and Page Up/Down adjust its value.

The change callback runs on every pixel of a drag. For work that should wait
until the player settles, such as sending a packet, use `setOnCommit(value -> ...)`
(since 0.15.0): it runs when a drag is released and on each key press or wheel notch.

## Screens with real slots

`UiContainerScreen<M>` (since 0.15.0) puts a component tree around a vanilla
menu. The slots are the menu's own: clicking takes the item out, shift-click,
the drop key and the hotbar keys work, and JEI sees them. Use it whenever the
player should move items; `ItemSlot` and `InventoryGrid` only handle references.

```java
public final class CrateScreen extends UiContainerScreen<CrateMenu> {
    public CrateScreen(CrateMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, content(), UiTheme.DARK, 176, 166);
    }
}
```

The menu decides the slot positions, relative to the panel. The screen paints a
themed frame under every active slot (`renderSlotFrame` changes it), so the tree
only has to leave that room free. `slotBounds(slot)` returns where a slot is on
screen. Vanilla titles are not drawn; use a `Label`.

The root fills the panel. A screen with plates beside it overrides `layoutRoot`
and returns their areas from `sideBounds()`, which keeps JEI clear of them and
stops a click there from throwing the held item. Dialogs, toasts, tooltips,
focus and text fields work as in `UiScreen`; while a text field has focus, the
inventory key types a letter instead of closing the screen.

Both screens implement `UiView`, the type to use in code that serves either.

## Dragging between components

A component that implements `DragSource` can be dragged onto any `DropTarget`
of the same screen (since 0.15.0). A press that does not move stays a click.

```java
final class BindingRow extends UiComponent implements DragSource, DropTarget {
    @Override
    public Object dragPayload(double mouseX, double mouseY) {
        return binding.isEmpty() ? null : id; // null: nothing to drag here
    }

    @Override
    public void renderDragged(UiContext context, double mouseX, double mouseY) {
        ItemRenderer.render(context, icon, (int) mouseX - 8, (int) mouseY - 8);
    }

    @Override
    public void dragMoved(Object payload, boolean over, double mouseX, double mouseY) {
        highlighted = over && payload != null && !payload.equals(id);
    }

    @Override
    public boolean drop(Object payload, double mouseX, double mouseY) {
        return payload instanceof String other && swap(other, id);
    }
}
```

Escape cancels. A `ScrollView` scrolls while the pointer rests near its top or
bottom edge, and `Tabs` opens the tab the pointer rests on. The tree may be
rebuilt during a drag, since the screen keeps the payload; read it with
`draggedPayload()`.

## Menus, popovers and shortcuts

`UiScreen` and `UiContainerScreen` stack overlays above the root and the dialog
(since 0.16.0). The top one has the keyboard, Escape closes it, and a click
outside closes them all. Nothing under an open overlay takes input.

```java
showOverlay(new ContextMenu(mouseX, mouseY, List.of(
        Item.action(Component.literal("Duplicate"), this::duplicate)
                .withIcon(UiIcons.PLUS).withShortcut(Shortcut.command(GLFW.GLFW_KEY_D)),
        Item.action(Component.literal("Paste"), this::paste)
                .disabled(Component.literal("Nothing was copied yet")),
        Item.SEPARATOR,
        Item.submenu(Component.literal("Align"), alignItems))));

showOverlay(new Popover(button, content).setSide(UiPlacement.Side.RIGHT));

shortcuts().bind(Shortcut.command(GLFW.GLFW_KEY_D), Component.literal("Duplicate"), this::duplicate);
```

A right click outside closes a menu and still reaches the screen, so the next
menu opens with one click. `ShortcutMap.bind` fails when a combination is taken.
Shortcuts are silent while a text field, a dialog or an overlay has the keyboard;
`whileTyping()` lets one through in a text field. For a sign such as `?`, whose
key depends on the keyboard, use `Shortcut.character('?')`. A screen that
replaces `render` calls `renderOverlays(context)` last. For another kind of
overlay, extend `UiOverlay`.

## Scale and zoom

A screen that needs a certain amount of room overrides `uiPixelScale` (since
0.16.0) and returns the physical pixels per unit. `guiScaleWithRoom` keeps the GUI
scale the player chose, and lowers it only while that room does not fit.
Lay out `uiWidth()` by `uiHeight()`; the fields `width` and `height`, and vanilla
widgets, keep GUI units. Components, dialogs, overlays, toasts and tooltips
follow the scale. An item's vanilla tooltip keeps the scale of the game.

```java
@Override
protected int uiPixelScale(int windowWidth, int windowHeight) {
    return guiScaleWithRoom(windowWidth, windowHeight, 600, 320);
}
```

Inside a component, `UiTransform` moves and scales content and brings the pointer
back to its coordinates. Cut it with `UiClip`, not `GuiGraphics.enableScissor`,
which ignores the pose:

```java
try (UiClip clip = UiClip.push(context, bounds())) {
    context.graphics().pose().pushPose();
    view.applyTo(context.graphics().pose());
    content.render(context.withPointer(view.toInnerX(context.mouseX()), view.toInnerY(context.mouseY())));
    context.graphics().pose().popPose();
}
```

`UiQuads` draws many solid shapes, such as a wire or a grid, in one call.

## Node canvas

`NodeCanvas`, in `com.radaeli.ruilib.ui.graph` (since 0.16.0), shows a graph you
own and tells you what the player wants to change. It never changes the graph.

- `GraphView` gives nodes, wires and frames. They are read again only when
  `revision()` changes. `value` and `look` are asked every frame, for what is in
  sight. `refusal` says why two pins may not be connected, or null.
- `GraphHandler.edit` receives a `GraphEdit`. Each one is a whole gesture, so it is
  also one step to undo. A drag is reported once, when it ends.
- `GraphHandler.choices` lists what can be added at a `GraphPlace`: in the open,
  after a pin, or on a wire. The canvas shows it in a `NodePicker`, and calls `add`
  with what was chosen. Connect the new node and return its id.
- `undo`, `redo`, `copy`, `paste`, `duplicate` and `frame` answer the usual keys and
  the menu of the right button. Each does nothing until you implement it.

```java
PinType number = new PinType("number", PinShape.CIRCLE, 0xFF4F8FE0, false);

GraphNode node = GraphNode.at(7, 184, 72, 128)
        .title(Component.literal("Remap"), Component.literal("Changes the scale"))
        .row(GraphRow.input(new GraphPin("value", Component.literal("Value"), number)))
        .row(GraphRow.input(gainPin, GraphField.number("gain", Component.literal("2"), 2.0, 0, 10)))
        .row(GraphRow.output(new GraphPin("result", Component.literal("Result"), number)))
        .build();

NodeCanvas canvas = new NodeCanvas(graph, handler);
```

Ids are unique among nodes and frames. A pin type with `flow` says what runs next:
its wires are thicker and it may sit in the header. A pin that no longer exists but
still has a wire stays in the node as `missing`. Reuse the same `UiIcon` object, so
that equal nodes are not measured again.

`GraphField.text` is a text typed on the node (since 0.17.0); it arrives as
`GraphEdit.SetFieldText`. When a wire is dropped on a pin that does not take it,
`GraphHandler.refused` may offer something else there, such as a node that turns one
type into the other, and return true to keep the canvas from saying why not.

The canvas edits fields and shows refusals through the `UiView` on the screen;
override `view()` when it lives elsewhere. Colors come from the theme, or from a
`GraphStyle`. Zooms are those at which a unit covers whole pixels, close to 25, 50,
100, 150 and 200%.

### Undo, copies and deleting

`UndoStack` keeps states, so an immutable graph is the easiest to undo:

```java
@Override public void edit(GraphEdit edit) {
    undo.record(graph, edit.group()); // presses of an arrow in a row are one step
    graph = graph.with(edit);
}

@Override public void undo() { if (undo.canUndo()) graph = undo.undo(graph); }
```

`GraphWires` does the parts of an edit that are easy to get wrong: `inside` and
`renamed` for the wires of a copy, `without` and `bridges` for a deletion, so that
what ran before a deleted node runs what came after it.

### Tidying up and the map

Shift, Alt and T, or `NodeCanvas.arrange()`, gives the selection a tidy place, or the
whole graph when nothing is selected. It arrives as one `GraphEdit.Arrange`, with new
positions and new sizes of frames: apply both, and it is one step to undo. Nodes glide
there, and also when undoing, for as long as the theme's `UiMotion` says.
`GraphLayout.arrange` gives the same edit without a canvas.

What runs goes from left to right, each branch below the one before; what gives a value
goes below, at the left of what uses it. Frames keep what is inside them.

While part of the graph is out of sight a map shows in the lower right corner, with the
nodes in the color of their icons. Drag on it to move the view; `setMinimap(false)`
takes it away.

A wire whose look is `FIRED` lights up and then fades. It does not flash for players who
turned on Hide Lightning Flashes in the game's options.

### Notes, frames and panels

`GraphView.notes` gives pieces of paper with text. A double click on a note or on
the title of a frame edits it, as `GraphEdit.SetText`. Copying a frame takes along
what is inside; deleting it does not.

`NodePalette` lists the same choices beside the canvas, to click or to drag onto it.
Put it in a `SidePanel`:

```java
SidePanel nodes = new SidePanel(Component.literal("Nodes"), new NodePalette(canvas).setChoices(choices));
nodes.setPanelWidth(saved.width()).setFolded(saved.folded()).setOnChange(this::savePanels);
new MyScreen(new SidePanels(nodes, canvas, null));
```

Give the canvas the keyboard when the screen opens, with `focusComponent(canvas)`.
Then Tab adds a node or connects to one that is there, Enter goes into the pins of
the selected node, and Ctrl with an arrow goes to the next one. Shift and Tab leaves
the canvas.

## Animations in the world

Blocks, held items and cameras animate with `AnimationClock` and `AnimatedValue`
(since 0.18.0). Do not animate with `level.getGameTime() + partialTick`: the server
sets the game time again every second, and everything drawn from it jumps, freezes or
runs backwards when the two disagree.

`AnimationClock.ticks()` counts ticks on this client, 20 a second. It moves once per
frame, never goes back, stands still while the game is paused, and advances at most
two ticks in one frame, so a stall delays an animation instead of skipping it.

`AnimatedValue` eases a number to its target. The server only needs to send the
target, and the renderer follows it:

```java
import com.radaeli.ruilib.client.animation.AnimatedValue;
import com.radaeli.ruilib.client.animation.AnimationClock;

/** Draws a gate that swings to the angle its block entity holds. */
public final class GateRenderer implements BlockEntityRenderer<GateBlockEntity> {
    private static final double SWING_TICKS = 10;
    private final Map<GateBlockEntity, AnimatedValue> swings = new WeakHashMap<>();

    @Override
    public void render(GateBlockEntity gate, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        double angle = swings.computeIfAbsent(gate, key -> new AnimatedValue(SWING_TICKS))
                .follow(gate.angle(), AnimationClock.ticks());
        poses.pushPose();
        poses.mulPose(Axis.YP.rotationDegrees((float) angle));
        // Draw the gate here.
        poses.popPose();
    }
}
```

- The first `follow`, and one after the value was out of sight for longer than a move
  takes, finds it already at the target. Nothing plays late when it comes into view.
- A new target in the middle of a move starts from the value shown and keeps its speed
  when it goes the same way. The value never passes its target.
- Parts that must turn as one pass the same start to `follow(target, startedAt, now)`,
  even when their targets arrived in different frames.
- `moveTo`, `place`, `at` and `moving` control a value by hand.

The clock differs between clients and says nothing about the server: keep the game time
for anything that must agree with it. Ponder pauses the game, and the clock with it, so
in a scene draw the target directly. Both classes are client only.

## Scrolling lists

While its content is taller than the viewport, `ScrollView` keeps the scrollbar
in a lane of its own, `metrics().scrollbarHitWidth()` wide, in every theme. Rows
get the remaining width: do not reserve space for the bar yourself.

## Checking a layout

`UiLayoutAudit.audit(view, font, width, height)` (since 0.15.0) returns the
layout mistakes of an open screen: controls that something else covers, content
outside the window or its container, and text cut without a tooltip that shows
it. It scrolls through every `ScrollView` and includes the slots of a
`UiContainerScreen`. Run it from an automated client run for each screen, window
size and language. A custom component that cuts text overrides `contentFits`.

## Ghost item slot

`ItemSlot` renders an `ItemStack` reference for filters and similar uses;
it does not place items in an inventory. With JEI installed, `ItemSlot` components
inside a `UiScreen` automatically become drag targets. JEI integration is
optional, and the rest of the library continues to work without JEI.

The JEI overlay is also registered for all `UiScreen` subclasses.
By default, `jeiGuiBounds()` reserves the root component's bounds. If the root
fills the window solely to center a panel, override the method to return the
panel's bounds, leaving room on the side for the item list:

```java
@Override
public Bounds jeiGuiBounds() {
    return panel.bounds();
}
```

```java
ItemSlot itemSlot = new ItemSlot().setOnItemChanged(stack -> {
    if (stack.isEmpty()) {
        filter.clear();
    } else {
        filter.set(stack);
    }
});
```

The callback receives a defensive copy with its count normalized to one item;
`ItemStack.EMPTY` represents an empty slot. You can also assign or clear the
reference with `setItemStack(stack)` and `clear()`. Users can clear a focused
slot with right-click, Delete, or Backspace.

The background follows the theme by default, but it can use a local named
color or any ARGB value. `UiColor.named(...)` recognizes basic names such as
`white`, `black`, `red`, `green`, `blue`, `yellow`, `cyan`, `magenta`,
`orange`, `purple`, `pink`, `brown`, and `gray`; `UiColor.hex(...)`
accepts `#RRGGBB` and `#AARRGGBB`.

```java
itemSlot.setBackgroundColor(UiColor.named("black"));
itemSlot.setBackgroundColor(UiColor.hex("#804080FF"));
itemSlot.setBackgroundColor(0xFF204060); // arbitrary ARGB
itemSlot.clearBackgroundColor(); // returns to the active theme
```

## Inventory grid

`InventoryGrid.playerInventory()` displays the local player's main inventory
and hotbar. The hotbar has a subtle visual separation. To display another
`Container`, use `new InventoryGrid(container)`; by default, generic containers
are displayed in rows without assuming where a hotbar begins.

```java
InventoryGrid inventory = InventoryGrid.playerInventory()
        .setColumns(9)
        .setSlotSize(18)
        .setGap(2)
        .setOnItemPicked(stack -> selectedFilter.set(stack));
content.add(inventory);
content.add(new ItemSlot().setOnItemChanged(selectedFilter::set));
```

In `PICKER` mode (the default), left-click picks up a copy of the stack, and
right-click picks up one item. Click the source slot again to cancel, or drop
the item onto an `ItemSlot` in the same `UiScreen`. The grid does not remove or
modify items; `ItemSlot` stores a reference with its count normalized to one.

Use `setInteractionMode(InventoryGrid.InteractionMode.CUSTOM)` to receive press,
drag, and release events through `setOnInteraction(...)`. Each event includes
the action, index, button, and a defensive copy of the stack; the consumer
decides how to modify the container and synchronize those operations with the
server. The grid does not write directly to containers in custom mode.

## Create Redstone Link frequency slots

`RedstoneLinkFrequencySlots` (package `com.radaeli.ruilib.compat.create`) is a
pair of ghost item slots for choosing a Create Redstone Link frequency. It is
only available when Create is installed. The library never compiles against
Create and the class references no Create types, so R-Ui Lib and your mod load
normally without Create; constructing the component without Create throws an
`IllegalStateException`. Check `CreateCompat.isLoaded()` (or
`RedstoneLinkFrequencySlots.isAvailable()`) before building it:

```java
import com.radaeli.ruilib.compat.create.CreateCompat;
import com.radaeli.ruilib.compat.create.RedstoneLinkFrequencySlots;

if (CreateCompat.isLoaded()) {
    RedstoneLinkFrequencySlots frequency = new RedstoneLinkFrequencySlots(firstItem, secondItem)
            .setOrientation(RedstoneLinkFrequencySlots.Orientation.HORIZONTAL) // default
            .setGap(2) // default, 0 to 64 px
            .setOnFrequencyChanged((first, second) -> sendFrequencyToServer(first, second));
    content.add(frequency);
}
```

The pair always renders two square slots (18 px by default, `setSlotSize(16..64)`).
The first slot has a red background and the second a blue one, matching Create's
frequency colors; change them with `setFirstBackgroundColor(...)` and
`setSecondBackgroundColor(...)`. `VERTICAL` places the second slot under the first.

Both slots hold visual references only: stacks are copied with a count of one
and no item leaves an inventory. Inside a `UiScreen` the player can fill them by:

- dragging an item from an `InventoryGrid` picker and releasing it on a slot;
- clicking an item in the picker, then clicking a slot;
- shift-clicking an item in the picker, which fills the first slot, then the
  second (with both set, it alternates). Shift-click only targets the pair when
  it holds the only enabled `ItemSlot`s on screen; otherwise the click picks the
  item up as usual. A screen with several pairs overrides `quickFillTarget()` to
  name the one the player selected;
- dragging an item from JEI, when JEI is installed.

While a picker item is carried, both slots show a green drop highlight, stronger
on the slot under the pointer; JEI draws its own green target highlight.
Right-click, Delete, or Backspace clears a slot. Read the current frequency with
`firstItem()` and `secondItem()`, replace it with `setFrequency(first, second)`,
or empty it with `clear()`. The component does not talk to Create: apply the two
stacks to your block or packet yourself.

To shift-click into your own slot groups, implement `QuickFillTarget` on a
component that owns `ItemSlot`s.

## Local Maven or a Maven repository

To consume the library through local Maven on this machine, publish the project
with:

```powershell
.\gradlew.bat publishToMavenLocal
```

In the consuming project, add `mavenLocal()` to the repositories and declare:

```groovy
dependencies {
    implementation "com.radaeli.ruilib:r-ui-lib-neoforge:0.3.0"
}
```

You can also publish to any Maven repository that accepts uploads.
Set `MAVEN_RELEASE_URL` and, if needed, `MAVEN_USERNAME` and `MAVEN_PASSWORD`
in the environment, then run `.\gradlew.bat publish`. The same values can be
passed through the Gradle properties `maven_release_url`, `maven_username`,
and `maven_password`. No remote endpoint or credentials are stored in the
repository.

## Building artifacts

`.\gradlew.bat buildAll` creates runtime and sources JARs in `forge/build/libs/`
and `neoforge/build/libs/`. See [the multi-version guide](forge-neoforge.md)
for Forge dependencies, separate runs, and parity validation.
The release workflow attaches both to the GitHub release when a version tag
is created. To distribute through a public Maven repository, configure the
endpoint described above.

## Tooltips

Only one tooltip shows at a time. A tooltip set with `tooltip(...)` wins; otherwise item
components (`ItemCard`, `ItemSlot`, `InventoryGrid`, `ItemPreview`) show the vanilla tooltip of
the item under the pointer. Custom components can do the same by overriding
`itemTooltipAt(mouseX, mouseY)` (since 0.12.0). The focused control's tooltip appears only while the player
navigates with the keyboard, so a clicked button does not keep its tooltip on screen.
