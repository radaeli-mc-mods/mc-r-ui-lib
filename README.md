<p align="center" style="text-align: center;"><img src="https://media.forgecdn.net/avatars/thumbnails/2149/589/256/256/639285793279083371.png" alt="R-Ui Lib"></p>

<p align="center" style="text-align: center;">Reusable interface components for Minecraft mods</p>

<p align="center" style="background-color: #F4ECD0; text-align: center;"><img src="https://raw.githubusercontent.com/radaelilucca/mc-r-ui-lib/main/docs/gallery/section-titles/what_it_is.png" alt="WHAT IT IS?" width="267"></p>

Mod screens can feel inconsistent and cumbersome when every control is built differently. **R-Ui Lib gives mods a shared set of clear, reusable interface components** for settings, item filters, menus, and other screens.

R-Ui Lib is a library: it adds no standalone screens, items, or blocks. You see it through the Minecraft mods that use it.

<p align="center" style="background-color: #F4ECD0; text-align: center;"><img src="https://raw.githubusercontent.com/radaelilucca/mc-r-ui-lib/main/docs/gallery/section-titles/what_can_it_do.png" alt="WHAT CAN IT DO?" width="375"></p>

### Screens and layouts

**Keep information and controls organized.**

- Arrange content in rows, columns, grids, tabs, cards, and scrollable areas.
- Use panels, labels, progress bars, and tables to make screens easier to scan.
- Show curve charts whose points and slopes players can drag to reshape the curve.
- Choose a Dark or Light theme and adjust colors, spacing, and other visual settings.

### Controls and feedback

**Give each screen familiar ways to make choices and see what happened.**

- Use buttons, toggles, sliders, text fields, dropdowns, and segmented choices.
- Edit graphs of nodes and wires on a canvas that zooms.
- Show dialogs, popovers, context menus, tooltips, and toast notifications.
- Selectable cards can contain their own interactive controls.

### Item selection

**Let players choose items without rearranging their inventory.**

- Show item previews, filter slots, and inventory grids.
- Pick an item from the inventory and place its reference into a supported filter slot; the original stack stays in the inventory.
- With **JEI** installed, drag an item from JEI into a supported filter slot.
- With **Create** installed, mods can show a red and blue slot pair for choosing a Redstone Link frequency.

### Colors and previews

**Adjust color choices and preview them before applying.**

- Pick colors with RGB sliders or hexadecimal input, then apply or cancel the preview.
- Use color swatches and scalable item previews in a screen.
- Scroll through wide groups of components without crowding the screen.

### Developer documentation

**Build your mod's interface with the library's guides and examples.**

- [Integrate R-Ui Lib into a mod](https://mods.radaeli.dev/en/mods/r-ui-lib/technical/integration).
- [Browse an example for each component](https://mods.radaeli.dev/en/mods/r-ui-lib/technical/component-examples).
- [Learn about components and themes](https://mods.radaeli.dev/en/mods/r-ui-lib/technical/components-and-themes).
- [Try the development playground](https://mods.radaeli.dev/en/mods/r-ui-lib/technical/playground).
- [Check supported loaders and validation](https://mods.radaeli.dev/en/mods/r-ui-lib/technical/loaders-and-validation).
- Read the [Português (Brasil) documentation](https://mods.radaeli.dev/pt-BR/mods/r-ui-lib/).

---

<p align="center" style="background-color: #F4ECD0; text-align: center;"><img src="https://raw.githubusercontent.com/radaelilucca/mc-r-ui-lib/main/docs/gallery/section-titles/how-do-i-use-it.png" alt="HOW DO I USE IT?" width="371"></p>

Install R-Ui Lib alongside a mod that uses it, with matching Minecraft and loader versions. Open that mod's screen to use the controls it provides.

> **Heads up:** R-Ui Lib does not add its own screen or gameplay content. The available interface depends on the mod using the library.

---

<p align="center" style="background-color: #F4ECD0; text-align: center;"><img src="https://raw.githubusercontent.com/radaelilucca/mc-r-ui-lib/main/docs/gallery/section-titles/requirements.png" alt="REQUIREMENTS" width="355"></p>

- **Minecraft 1.20.1** with **Forge 47.4.20** or newer
- **Minecraft 1.21.1** with **NeoForge 21.1.236** or newer
- Install R-Ui Lib on the client and server when a mod you use requires it.
- **JEI is optional:** JEI 15 for Forge, or JEI 19+ for NeoForge. It enables dragging items into supported filter slots.
- **Create is optional:** Create 6 enables the Redstone Link frequency slots. Everything else works without it.

---

<p align="center" style="background-color: #F4ECD0; text-align: center;"><img src="https://raw.githubusercontent.com/radaelilucca/mc-r-ui-lib/main/docs/gallery/section-titles/found_a_bug.png" alt="FOUND A BUG?" width="317"></p>

[Report an issue on GitHub](https://github.com/radaelilucca/mc-r-ui-lib/issues). Include your Minecraft version, loader, the mod whose screen is affected, and steps to reproduce the problem. A screenshot or relevant log excerpt can help.

---

<p align="center" style="background-color: #F4ECD0; text-align: center;"><img src="https://raw.githubusercontent.com/radaelilucca/mc-r-ui-lib/main/docs/gallery/section-titles/can_i_use.png" alt="CAN I USE THIS IN A MODPACK?" width="679"></p>

**Yes.** R-Ui Lib is released under the **MIT License**.

---

*See the [changelog](https://github.com/radaelilucca/mc-r-ui-lib/blob/main/CHANGELOG.md).*
