package com.radaeli.ruilib.client.playground;

import com.google.gson.GsonBuilder;
import com.radaeli.ruilib.ui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Opt-in automated interaction checks using the real Minecraft client and widgets. */
public final class UiValidation extends UiScreen {
    private static boolean started;
    private static boolean windowRequested;
    private static int windowWaitTicks;
    private static UiVisualValidation pictures;
    private static UiValidation run;
    private final List<String> checks = new ArrayList<>();
    private final Path output = Minecraft.getInstance().gameDirectory.toPath().resolve("ui-validation");
    private boolean tested;

    private UiValidation() { super(Component.literal("R-UI validation"), new AbsoluteLayout()); }

    public static void clientTick() {
        if (!Boolean.getBoolean("r_ui_lib.validate")) return;
        Minecraft mc = Minecraft.getInstance();
        if (started) {
            if (pictures != null) mc.tell(UiValidation::nextPicture);
            return;
        }
        if (mc.screen == null || mc.getOverlay() != null || mc.font == null) return;
        if(!windowRequested){
            mc.options.fullscreen().set(false);
            if(mc.getWindow().isFullscreen())mc.getWindow().toggleFullScreen();
            mc.options.guiScale().set(2);
            GLFW.glfwRestoreWindow(mc.getWindow().getWindow());
            GLFW.glfwSetWindowSize(mc.getWindow().getWindow(),1280,960);
            windowRequested=true;return;
        }
        if(mc.getWindow().getWidth()!=1280||mc.getWindow().getHeight()!=960){
            if(++windowWaitTicks>200)throw new IllegalStateException("Validation window did not reach 1280x960: "+mc.getWindow().getWidth()+"x"+mc.getWindow().getHeight());
            return;
        }
        started=true;
        mc.resizeDisplay();
        mc.setScreen(new UiValidation());
    }

    private void check(boolean success, String name) {
        if (!success) throw new AssertionError(name);
        checks.add(name);
    }

    private void click(UiComponent component) {
        Bounds b = component.bounds();
        mouseClicked(b.centerX(), b.centerY(), 0);
        mouseReleased(b.centerX(), b.centerY(), 0);
    }

    private void inputChecks() {
        AbsoluteLayout root = (AbsoluteLayout) root();
        int[] actions = {0};
        Button button = root.addAt(new Button(Component.literal("Action"), () -> actions[0]++), new Bounds(10, 10, 100, 24));
        TextField text = root.addAt(new TextField(), new Bounds(10, 45, 180, 24));
        SearchField search = root.addAt(new SearchField(), new Bounds(10, 80, 180, 24));
        Slider slider = root.addAt(new Slider(0, 100, 50, 1, value -> { }), new Bounds(10, 115, 220, 24));
        Toggle toggle = root.addAt(new Toggle(Component.literal("Toggle"), value -> { }), new Bounds(10, 150, 100, 24));
        Chip chip = root.addAt(new Chip(Component.literal("Chip"), value -> { }), new Bounds(120, 150, 70, 24));
        IconButton icon = root.addAt(new IconButton(Component.literal("Icon"), Component.literal("+"), () -> actions[0]++),
                new Bounds(200, 150, 24, 24));
        Select<Integer> select = root.addAt(new Select<>(List.of(new Select.Option<>(0, Component.literal("Zero")),
                new Select.Option<>(1, Component.literal("One"))), 0, value -> { }), new Bounds(10, 185, 180, 24));
        ScrollView scroll = root.addAt(new ScrollView(4), new Bounds(260, 10, 180, 80));
        for (int i = 0; i < 12; i++) scroll.add(new Label(Component.literal("Row " + i)));
        SimpleContainer inventory = new SimpleContainer(9);
        inventory.setItem(0, new ItemStack(Items.DIAMOND, 32));
        InventoryGrid picker = root.addAt(new InventoryGrid(inventory).setInteractionMode(InventoryGrid.InteractionMode.PICKER),
                new Bounds(260, 120, 220, 24));
        ItemSlot slot = root.addAt(new ItemSlot(), new Bounds(260, 160, 24, 24));
        int[] droppedCount = {0};
        slot.setOnDrop(stack -> droppedCount[0] = stack.getCount());
        Tabs tabs = root.addAt(new Tabs().addTab(Component.literal("First"), new Label(Component.literal("One")))
                .addTab(Component.literal("Second"), new Label(Component.literal("Two"))), new Bounds(260, 210, 180, 64));
        Table<String> table = root.addAt(new Table<String>()
                .addColumn(TableColumn.preferred(Component.literal("Name"), Alignment.START, Component::literal))
                .setRows(List.of("One", "Two", "Three", "Four", "Five", "Six")), new Bounds(260, 290, 180, 70));
        int[] radialActions = {0};
        RadialMenu radial = root.addAt(new RadialMenu()
                .addSegment(new RadialSegment(Component.literal("First"), true, () -> radialActions[0]++))
                .addSegment(new RadialSegment(Component.literal("Second"), true, () -> radialActions[0]++)),
                new Bounds(480, 10, 144, 144));
        layoutRoot(theme());

        click(button); check(actions[0] == 1, "button mouse callback");
        keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0); check(actions[0] == 2, "button keyboard callback");
        button.setEnabled(false); click(button); check(actions[0] == 2, "disabled button rejects mouse");
        button.setEnabled(true);
        click(text); charTyped('A', 0); charTyped('\u00e7', 0);
        check(text.value().equals("A\u00e7"), "text input unicode");
        keyPressed(GLFW.GLFW_KEY_BACKSPACE, 0, 0); check(text.value().equals("A"), "text backspace");
        text.setValue("abcdef");
        mouseClicked(14, 55, 0); mouseDragged(14 + font.width("abc"), 55, 0, font.width("abc"), 0);
        mouseReleased(14 + font.width("abc"), 55, 0); charTyped('Z', 0);
        check(text.value().equals("Zdef"), "text mouse drag selection replaces prefix");
        text.setValue("abcdefghijklmnopqrstuvwxyz0123456789abcdefghijklmnopqrstuvwxyz");
        mouseClicked(184, 55, 0);
        for (int i = 0; i < 80; i++) mouseDragged(-20, 55, 0, -10, 0);
        mouseReleased(-20, 55, 0); charTyped('Q', 0);
        check(text.value().startsWith("Q") && text.value().length() < 10, "text drag autoscroll across long value");
        UiTokens tokens = theme().tokens();
        UiTheme scaledTheme = new UiTheme(theme().palette(), new UiTokens(tokens.panelPadding(), tokens.cardPadding(),
                tokens.smallGap(), tokens.mediumGap(), tokens.largeGap(), tokens.buttonPadding(), tokens.buttonMinimumWidth(),
                tokens.buttonMinimumHeight(), new UiTypography(1, 1.5f, 1.5f, 1.5f), tokens.radii(), tokens.motion()));
        text.layout(font, scaledTheme, text.bounds()); text.setValue("abcdef");
        mouseClicked(14, 55, 0); mouseDragged(14 + font.width("abc") * 1.5, 55, 0, font.width("abc") * 1.5, 0);
        mouseReleased(14 + font.width("abc") * 1.5, 55, 0); charTyped('Z', 0);
        check(text.value().equals("Zdef"), "scaled text selection uses logical coordinates");
        text.layout(font, theme(), text.bounds());
        // Native EditBox uses Screen.hasControlDown(), so clipboard shortcuts are covered separately by the manual matrix.
        text.setMaxLength(3); text.setValue(""); charTyped('1', 0); charTyped('2', 0); charTyped('3', 0); charTyped('4', 0);
        check(text.value().equals("123"), "text max length");
        text.setEnabled(false); charTyped('5', 0); check(text.value().equals("123"), "disabled text rejects typing");
        text.setEnabled(true); click(text); keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
        check(search.isFocused(), "tab advances focus");
        charTyped('x', 0); check(search.value().equals("x"), "search text input");
        keyPressed(GLFW.GLFW_KEY_TAB, 0, GLFW.GLFW_MOD_SHIFT); check(text.isFocused(), "shift tab reverses focus");
        click(slider); double before = slider.value(); keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
        check(slider.value() > before, "slider keyboard step");
        mouseClicked(17, 127, 0); mouseDragged(160, 127, 0, 143, 0); mouseReleased(160, 127, 0);
        check(slider.value() > 50, "slider drag capture");
        slider.setValues(20, 80); slider.setValue(100);
        check(slider.value() < slider.upperValue(), "range handles remain ordered");
        click(toggle); check(toggle.isSelected(), "toggle mouse");
        keyPressed(GLFW.GLFW_KEY_SPACE, 0, 0); check(!toggle.isSelected(), "toggle keyboard");
        click(chip); check(chip.isSelected(), "chip mouse");
        keyPressed(GLFW.GLFW_KEY_SPACE, 0, 0); check(!chip.isSelected(), "chip keyboard");
        click(icon); check(actions[0] == 3, "icon mouse callback");
        keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0); check(actions[0] == 4, "icon keyboard callback");
        click(select); check(select.isOpen(), "select opens");
        keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0); keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        check(select.value() == 1 && !select.isOpen(), "select keyboard commits");
        click(select); keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0); check(!select.isOpen(), "select escape closes");
        select.setValue(0); click(select);
        // UiScreen resolves popup placement when it next receives an event.
        keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
        mouseClicked(30, 242, 0); mouseReleased(30, 242, 0);
        check(select.value() == 1 && !select.isOpen(), "select popup mouse commit");
        click(select); mouseClicked(240, 420, 0); check(!select.isOpen(), "select outside dismissal");
        check(scroll.maxScrollOffset() > 0, "scroll overflow measured");
        // Dispatch via Minecraft's actual version-specific GuiEventListener signature.
        com.radaeli.ruilib.platform.UiPlatform.scroll(this, 280, 40, -1);
        check(scroll.scrollOffset() > 0, "native wheel reaches toolkit");
        mouseClicked(272, 132, 0); mouseDragged(272, 172, 0, 0, 40); mouseReleased(272, 172, 0);
        check(slot.itemStack().is(Items.DIAMOND) && slot.itemStack().getCount() == 1
                && droppedCount[0] == 32 && inventory.getItem(0).getCount() == 32, "inventory ghost drag preserves original");
        click(slot); keyPressed(GLFW.GLFW_KEY_DELETE, 0, 0); check(slot.itemStack().isEmpty(), "ghost slot delete");
        mouseClicked(272, 132, 1); mouseReleased(272, 132, 1); click(slot);
        check(slot.itemStack().getCount() == 1 && droppedCount[0] == 1 && inventory.getItem(0).getCount() == 32, "inventory right click picks one");
        mouseClicked(270, 218, 0); mouseReleased(270, 218, 0); keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
        check(tabs.selectedIndex() == 1, "tabs keyboard navigation");
        mouseClicked(270, 322, 0); mouseReleased(270, 322, 0);
        check(table.selectedIndex() >= 0, "table row click");
        com.radaeli.ruilib.platform.UiPlatform.scroll(this, 280, 320, -1);
        check(table.scrollOffset() > 0, "table native scroll");
        radial.open(); mouseClicked(552, 82, 0); mouseDragged(580, 70, 0, 28, -12); mouseReleased(580, 70, 0);
        check(radialActions[0] == 1, "radial drag selects segment");
        Modal modal = new Modal(Component.literal("Modal"), new TextField());
        showModal(modal); check(modal() == modal, "modal opens");
        keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0); check(modal() == null, "modal escape closes");
        toastHost().info(Component.literal("Validation toast")); check(toastHost().size() == 1, "toast lifecycle starts");
        if (Boolean.getBoolean("r_ui_lib.validateJei")) {
            closeModal();
            UiJeiValidation.verify(this, slot);
            checks.add("JEI gui properties and ghost targets");
        }
    }

    private void curveChartChecks() {
        List<List<CurvePoint>> commits = new ArrayList<>();
        CurveChart chart = new CurveChart(List.of(new CurvePoint(0, 0, 0), new CurvePoint(100, 1, 0)),
                new CurveViewport(0, 100, 0, 1)).setOnCommit(commits::add);
        chart.layout(font, UiTheme.DARK, new Bounds(20, 20, 240, 150));
        Bounds plot = chart.plotBounds();
        CurveViewport view = chart.viewport();
        double startX = view.toScreenX(100, plot);
        double startY = view.toScreenY(1, plot);
        double targetY = view.toScreenY(0.5, plot);
        check(chart.mouseClicked(startX, startY, 0) && chart.selectedIndex() == 1, "curve chart selects a point");
        chart.mouseDragged(startX, targetY, 0, 0, targetY - startY);
        chart.mouseReleased(startX, targetY, 0);
        check(commits.size() == 1 && Math.abs(chart.points().get(1).y() - 0.5) < 0.02
                && chart.points().get(1).x() == 100, "curve chart drags a point and commits once");
        double midX = view.toScreenX(50, plot);
        double midY = view.toScreenY(chart.valueAt(50), plot) - 20;
        chart.mouseClicked(midX, midY, 0);
        chart.mouseClicked(midX, midY, 0);
        check(chart.points().size() == 3 && chart.selectedIndex() == 1, "curve chart double-click adds a point");
        CurvePoint added = chart.points().get(1);
        check(chart.mouseClicked(view.toScreenX(added.x(), plot), view.toScreenY(added.y(), plot), 1)
                && chart.points().size() == 2, "curve chart right-click removes a point");
        chart.mouseClicked(view.toScreenX(0, plot), view.toScreenY(0, plot), 1);
        check(chart.points().size() == 2, "curve chart keeps the minimum point count");
        double pointX = view.toScreenX(100, plot);
        double pointY = view.toScreenY(chart.points().get(1).y(), plot);
        check(chart.tooltipAt(pointX, pointY).lines().get(0).getString().equals("x: 100"),
                "curve chart tooltip defaults to x/y names");
        chart.setAxisLabels(Component.literal("Y"), Component.literal("Y"));
        chart.setTooltipLabels(Component.literal("Altitude"), Component.literal("Pressure"), Component.literal("Slope"));
        Tooltip labelled = chart.tooltipAt(pointX, pointY);
        check(labelled.lines().get(0).getString().startsWith("Altitude: ")
                && labelled.lines().get(1).getString().startsWith("Pressure: ")
                && labelled.lines().get(2).getString().startsWith("Slope: "), "curve chart tooltip uses custom labels");
    }

    private void colorControlChecks() {
        AbsoluteLayout root=(AbsoluteLayout)root();
        for(var child:List.copyOf(root.children()))root.remove(child);
        int[] committed={-1};int[] cancelled={0};
        ColorPicker picker=new ColorPicker(0x123456,value->committed[0]=value,()->cancelled[0]++);
        showModal(new Modal(Component.literal("Color"),picker,260,270));
        List<TextField> fields=new ArrayList<>();List<Button> buttons=new ArrayList<>();List<Slider> sliders=new ArrayList<>();
        picker.visitComponents(c->{if(c instanceof TextField f)fields.add(f);if(c instanceof Button b)buttons.add(b);if(c instanceof Slider v)sliders.add(v);});
        fields.get(0).setValue("#ABCDEF");check(picker.value()==0xabcdef && committed[0]==-1,"color preview does not commit");
        fields.get(0).setValue("#bad");check(!buttons.get(0).isEnabled(),"invalid hex prevents apply");
        fields.get(0).setValue("#ABCDEF");click(sliders.get(0));keyPressed(GLFW.GLFW_KEY_LEFT,0,0);check(picker.value()!=0xabcdef,"color slider keyboard edits preview");
        click(buttons.get(0));check(committed[0]==picker.value(),"color apply commits preview");
        committed[0]=-1;click(buttons.get(1));check(cancelled[0]==1 && committed[0]==-1,"color cancel leaves committed value untouched");
        closeModal();
        HorizontalScrollView scroll=root.addAt(new HorizontalScrollView(5),new Bounds(10,10,160,80));
        for(int i=0;i<5;i++){Button b=scroll.add(new Button(Component.literal("Item "+i),()->{}));b.setPreferredSize(100,30);}
        root.layout(font,theme(),new Bounds(0,0,width,height));
        check(scroll.maxScrollOffset()>0,"horizontal overflow measured");
        scroll.mouseScrolled(40,40,0,-1);check(scroll.scrollOffset()>0,"horizontal wheel scrolls");
        scroll.setFocused(true);int before=scroll.scrollOffset();scroll.keyPressed(GLFW.GLFW_KEY_RIGHT,0,0);check(scroll.scrollOffset()>before,"horizontal keyboard scrolls");
        scroll.mouseClicked(140,86,0);scroll.mouseDragged(160,86,0,20,0);scroll.mouseReleased(160,86,0);check(scroll.scrollOffset()>0,"horizontal thumb drag");
        var customTooltip=new ColorSwatch(0x123456,false,()->{});var tooltip=Tooltip.of(Component.literal("#123456 · 25%"));customTooltip.tooltip(tooltip);
        check(customTooltip.tooltip()==tooltip,"color swatch preserves custom percentage tooltip");
        int[] parentActions={0},childActions={0};
        Column cardContent=new Column(4);
        cardContent.add(new Label(Component.literal("Select background")));
        Button child=cardContent.add(new Button(Component.literal("Child"),()->childActions[0]++));
        SelectableCard card=root.addAt(new SelectableCard(cardContent,false,()->parentActions[0]++),new Bounds(300,120,200,100));
        SegmentedControl<Integer> segments=root.addAt(new SegmentedControl<>(List.of(
            new SegmentedControl.Option<>(0,Component.literal("Free")),
            new SegmentedControl.Option<>(1,Component.literal("Disabled"),false),
            new SegmentedControl.Option<>(2,Component.literal("Color"))),0,v->childActions[0]++),new Bounds(300,240,250,26));
        int[] radioChanges={0};
        RadioGroup<Integer> radios=root.addAt(new RadioGroup<>(List.of(
            new RadioGroup.Option<>(0,Component.literal("Free")),
            new RadioGroup.Option<>(1,Component.literal("Disabled"),false),
            new RadioGroup.Option<>(2,Component.literal("Color"))),null,v->radioChanges[0]++),new Bounds(300,280,200,54));
        Radio radio=root.addAt(new Radio(Component.literal("Radio"),false,()->radioChanges[0]++),new Bounds(520,280,100,16));
        int[] stepperValue={-1};
        Stepper<Integer> stepper=root.addAt(Stepper.ofRange(Component.literal("Near"),0,8,1,7,v->Component.literal(v+" m"),
            v->stepperValue[0]=v),new Bounds(300,340,160,12));
        Stepper<String> sides=root.addAt(Stepper.ofOptions(Component.literal("Looks at"),List.of("Front","Rear"),null,
            Component::literal,Component.literal("Not set"),true,v->{}),new Bounds(300,356,160,12));
        stepper.tooltip(Component.literal("Range help"));
        layoutRoot(theme());
        var hit=card.hitTest(child.bounds().centerX(),child.bounds().centerY());
        hit.mouseClicked(child.bounds().centerX(),child.bounds().centerY(),0);hit.mouseReleased(child.bounds().centerX(),child.bounds().centerY(),0);
        check(childActions[0]==1&&parentActions[0]==0,"card child consumes input without selecting parent");
        check(card.hitTest(305,125)==card,"passive card background selects frame");
        card.setFocused(true);card.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
        check(parentActions[0]==1,"card keyboard activation");
        segments.setFocused(true);segments.keyPressed(GLFW.GLFW_KEY_RIGHT,0,0);
        check(segments.value()==2,"segmented arrows skip disabled option");
        segments.mouseClicked(420,250,0);segments.mouseReleased(420,250,0);
        check(segments.value()==2,"segmented disabled option rejects click");
        segments.keyPressed(GLFW.GLFW_KEY_HOME,0,0);check(segments.value()==0,"segmented home selects first enabled option");
        check(radios.value()==null,"radio group may start empty");
        radios.mouseClicked(310,280+27,0);radios.mouseReleased(310,280+27,0);
        check(radios.value()==null&&radioChanges[0]==0,"radio group disabled option rejects click");
        radios.mouseClicked(310,280+45,0);radios.mouseReleased(310,280+45,0);
        check(radios.value()==2&&radioChanges[0]==1,"radio group mouse selects on release");
        radios.keyPressed(GLFW.GLFW_KEY_UP,0,0);check(radios.value()==0,"radio group arrows skip disabled option");
        radios.keyPressed(GLFW.GLFW_KEY_END,0,0);check(radios.value()==2,"radio group end selects last enabled option");
        radios.setValue(0);check(radioChanges[0]==3,"radio group setValue skips callback");
        radio.mouseClicked(525,285,0);radio.mouseReleased(525,285,0);
        check(radio.isSelected()&&radioChanges[0]==4,"radio mouse selects");
        radio.mouseClicked(525,285,0);radio.mouseReleased(525,285,0);
        check(radio.isSelected()&&radioChanges[0]==4,"radio click never clears selection");
        stepper.mouseScrolled(380,346,0,1);check(stepperValue[0]==8,"stepper wheel steps up");
        stepper.mouseScrolled(380,346,0,1);check(stepper.value()==8&&stepperValue[0]==8,"stepper holds at its maximum");
        check(stepper.tooltipAt(301,346)!=null&&stepper.tooltipAt(455,346)==null,"stepper tooltip stays on the label");
        sides.mouseScrolled(380,362,0,-1);check("Rear".equals(sides.value()),"option stepper starts backwards at the last option");
        sides.mouseScrolled(380,362,0,1);check("Front".equals(sides.value()),"option stepper wraps");
                focusComponent(segments);check(focusedComponent()==segments&&segments.isFocused(),"screen exposes focus for tree replacement");
        focusComponent(card);check(card.isFocused()&&!segments.isFocused(),"screen transfers visible focus to replacement");
        if(com.radaeli.ruilib.compat.create.CreateCompat.isLoaded()){
            var pair=new com.radaeli.ruilib.compat.create.RedstoneLinkFrequencySlots();
            pair.layout(font,theme(),new Bounds(40,40,38,18));
            var slots=pair.quickFillSlots();
            check(slots.get(1).bounds().x()==slots.get(0).bounds().right()+2,"frequency pair defaults to horizontal with a 2 px gap");
            pair.setOrientation(com.radaeli.ruilib.compat.create.RedstoneLinkFrequencySlots.Orientation.VERTICAL).setGap(4);
            pair.layout(font,theme(),new Bounds(40,40,18,40));
            check(slots.get(1).bounds().y()==slots.get(0).bounds().bottom()+4,"frequency pair stacks vertically");
            pair.quickFill(new ItemStack(Items.REDSTONE));pair.quickFill(new ItemStack(Items.LAPIS_LAZULI,5));
            check(pair.firstItem().is(Items.REDSTONE)&&pair.secondItem().is(Items.LAPIS_LAZULI)&&pair.secondItem().getCount()==1,"frequency quick fill fills first then second as ghosts");
        }
        for(var layout:UiPlaygroundScreen.builtInLayouts()){
            try(var stream=UiValidation.class.getResourceAsStream("/assets/r_ui_lib/playground/layouts/"+layout.id()+".json")){
                var document=new GsonBuilder().create().fromJson(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8),PlaygroundDocument.class);document.normalize();
                PlaygroundComponentFactory.build(document.root,PlaygroundComponentFactory.newComponentMap(),n->{},(n,v)->{});check(true,"built-in layout "+layout.id());
            }catch(Exception e){throw new IllegalStateException(e);}
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (tested || width < 320 || height < 240) return;
        tested = true;
        try {
            Files.createDirectories(output);
            Files.deleteIfExists(output.resolve("failure.txt"));
            Files.deleteIfExists(output.resolve("results.json"));
            curveChartChecks();
            inputChecks();
            colorControlChecks();
            workshopChecks(graphics);
            scrollLaneChecks();
            dragChecks(graphics);
            containerChecks(graphics);
            overlayChecks(graphics);
            run = this;
            pictures = new UiVisualValidation(output, this::check);
        } catch (Exception | AssertionError error) {
            throw failed(error);
        }
    }

    private static void nextPicture() {
        if (pictures == null || !pictures.advance()) return;
        pictures = null;
        try {
            Files.writeString(run.output.resolve("results.json"), new GsonBuilder().setPrettyPrinting().create()
                    .toJson(java.util.Map.of("passed", true, "checks", run.checks)));
        } catch (Exception error) {
            throw run.failed(error);
        }
        Minecraft.getInstance().stop();
    }

    private IllegalStateException failed(Throwable error) {
        try {
            Files.createDirectories(output);
            Files.writeString(output.resolve("failure.txt"), error.toString());
        } catch (Exception ignored) { }
        return new IllegalStateException("R-UI runtime validation failed", error);
    }

    private static boolean inside(UiComponent container, UiComponent sought) {
        boolean[] found = {false};
        container.visitComponents(component -> { if (component == sought) found[0] = true; });
        return found[0];
    }

    private void overlayChecks(GuiGraphics graphics) {
        var root = new AbsoluteLayout();
        int[] under = {0};
        String[] chosen = {""};
        var button = root.addAt(new Button(Component.literal("Under"), () -> under[0]++), new Bounds(10, 10, 80, 20));
        var typed = root.addAt(new TextField(), new Bounds(10, 40, 80, 20));
        var screen = new OverlayProbe(root, UiTheme.DARK);
        screen.init(Minecraft.getInstance(), width, height);
        int[] shortcuts = {0};
        screen.shortcuts().bind(Shortcut.key(GLFW.GLFW_KEY_F), Component.literal("Fit"), () -> shortcuts[0]++);
        screen.keyPressed(GLFW.GLFW_KEY_F, 0, 0);
        check(shortcuts[0] == 1, "shortcut runs when nothing else wants the key");
        screen.focusForTest(typed);
        screen.keyPressed(GLFW.GLFW_KEY_F, 0, 0);
        check(shortcuts[0] == 1, "shortcut is silent while typing");

        screen.focusForTest(button);
        int[] closed = {0};
        var popover = OverlayDemos.popover(button, value -> { });
        popover.setOnClose(() -> closed[0]++);
        screen.showOverlay(popover);
        check(popover.bounds().y() >= button.bounds().bottom() && inside(popover, screen.focusForTest()), "popover opens below its anchor and takes the focus");
        for (int i = 0; i < 8; i++) screen.keyPressed(GLFW.GLFW_KEY_TAB, 0, 0);
        check(inside(popover, screen.focusForTest()), "Tab never leaves the overlay");
        screen.keyPressed(GLFW.GLFW_KEY_F, 0, 0);
        check(shortcuts[0] == 1, "shortcuts are silent under an overlay");
        screen.mouseClicked(button.bounds().centerX(), button.bounds().centerY(), 0);
        screen.mouseReleased(button.bounds().centerX(), button.bounds().centerY(), 0);
        check(!popover.isOpen() && closed[0] == 1 && under[0] == 0, "outside click only closes the popover");
        check(screen.focusForTest() == button, "closing gives the focus back");

        var menu = new ContextMenu(200, 60, OverlayDemos.menuItems(value -> chosen[0] = value));
        screen.showOverlay(menu);
        screen.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
        screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
        check(chosen[0].equals("Duplicate") && screen.overlays().isEmpty(), "menu runs an item from the keyboard and closes");
        screen.showOverlay(menu);
        Bounds paste = menu.itemBounds(2);
        chosen[0] = "";
        screen.mouseClicked(paste.centerX(), paste.centerY(), 0);
        screen.mouseReleased(paste.centerX(), paste.centerY(), 0);
        check(chosen[0].isEmpty() && menu.isOpen(), "disabled item does nothing");
        check(menu.tooltipAt(paste.centerX(), paste.centerY()).lines().get(0).getString().contains("copied"), "disabled item says why");
        for (int i = 0; i < 2; i++) screen.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
        check(menu.highlightedIndex() == 5, "arrows skip separators: " + menu.highlightedIndex());
        screen.keyPressed(GLFW.GLFW_KEY_UP, 0, 0);
        screen.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
        var submenu = menu.openSubmenu();
        check(submenu != null && submenu.highlightedIndex() == 0 && submenu.bounds().x() >= menu.itemBounds(4).right(), "right arrow opens the submenu beside its item");
        screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        check(!submenu.isOpen() && menu.isOpen() && screen.focusForTest() == menu, "Escape closes only the submenu");
        Bounds align = menu.itemBounds(4);
        screen.mouseClicked(align.centerX(), align.centerY(), 0);
        screen.mouseReleased(align.centerX(), align.centerY(), 0);
        Bounds left = menu.openSubmenu().itemBounds(0);
        screen.mouseClicked(left.centerX(), left.centerY(), 0);
        screen.mouseReleased(left.centerX(), left.centerY(), 0);
        check(chosen[0].equals("Left") && screen.overlays().isEmpty(), "submenu item closes the whole menu");

        screen.showOverlay(menu);
        long start = System.nanoTime();
        menu.render(new UiContext(graphics, font, UiTheme.DARK, 1, 1, width, height, start));
        menu.render(new UiContext(graphics, font, UiTheme.DARK, align.centerX(), align.centerY(), width, height, start + 1_000_000));
        check(menu.highlightedIndex() == 4 && menu.openSubmenu() == null, "passing over an item does not open its submenu");
        menu.render(new UiContext(graphics, font, UiTheme.DARK, align.centerX(), align.centerY(), width, height, start + 300_000_000L));
        check(menu.openSubmenu() != null, "resting on an item opens its submenu");
        menu.close();
        check(screen.overlays().isEmpty(), "closing a menu closes its submenu");

        int[] opened = {0};
        var right = root.addAt(new UiComponent() {
            @Override protected UiSize measureIntrinsic(net.minecraft.client.gui.Font f, UiTheme t, int w, int h) { return new UiSize(50, 50); }
            @Override public boolean mouseClicked(double x, double y, int b) { if (b == 1) opened[0]++; return b == 1; }
        }, new Bounds(10, 200, 50, 50));
        root.layout(font, UiTheme.DARK, new Bounds(0, 0, width, height));
        screen.showOverlay(menu);
        screen.mouseClicked(right.bounds().centerX(), right.bounds().centerY(), 1);
        check(opened[0] == 1 && !menu.isOpen(), "right click outside closes the menu and reaches the screen");

        var tall = new ArrayList<ContextMenu.Item>();
        for (int i = 0; i < 80; i++) tall.add(ContextMenu.Item.action(Component.literal("Entry " + i), () -> { }));
        var longMenu = new ContextMenu(20, 20, tall);
        screen.showOverlay(longMenu);
        screen.keyPressed(GLFW.GLFW_KEY_END, 0, 0);
        check(longMenu.bounds().bottom() <= height && longMenu.itemBounds(79).bottom() <= longMenu.bounds().bottom(), "a menu taller than the screen scrolls to its last item");
        screen.showModal(new Modal(Component.literal("Dialog"), new Label(Component.literal("Text"))));
        check(screen.overlays().isEmpty() && screen.modal() != null, "a dialog closes the menus");
        screen.showOverlay(menu);
        screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        check(screen.modal() != null && !menu.isOpen(), "Escape closes the overlay before the dialog");
        screen.showOverlay(menu);
        screen.removed();
        check(!menu.isOpen(), "leaving the screen closes its overlays");
    }

    private void workshopChecks(GuiGraphics graphics){
        var root=new AbsoluteLayout();
        var returnTarget=root.addAt(new Button(Component.literal("Return focus"),()->{}),new Bounds(10,10,100,20));
        var probe=new OverlayProbe(root);probe.init(Minecraft.getInstance(),width,height);probe.focusForTest(returnTarget);
        var choice=new Select<>(List.of(new Select.Option<>(0,Component.literal("First")),new Select.Option<>(1,Component.literal("Second"))),0,v->{});
        probe.showModal(new Modal(Component.literal("Dialog"),choice,240,100));
        probe.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);
        check(choice.isOpen(),"modal select opens through screen focus");
        probe.keyPressed(GLFW.GLFW_KEY_ESCAPE,0,0);
        check(!choice.isOpen()&&probe.focusForTest()==choice,"Escape dismisses popup before its modal");
        probe.keyPressed(GLFW.GLFW_KEY_ESCAPE,0,0);
        probe.finishClose(new UiContext(graphics,font,UiTheme.WORKSHOP,-100,-100,width,height,0));
        check(probe.focusForTest()==returnTarget&&returnTarget.isFocused(),"modal close restores attached root focus");
        var theme=UiTheme.WORKSHOP;
        int[] actions={0};var button=new IconButton(Component.literal("Pause"),UiIcons.PAUSE,()->actions[0]++);
        button.setSelected(true);button.setIcon(UiIcons.PLAY);button.setAccessibleName(Component.literal("Play"));
        check(button.isSelected()&&actions[0]==0,"Workshop selected setter does not execute actions");
        button.layout(font,theme,new Bounds(5,5,20,20));button.setEnabled(false);
        check(button.hitTest(10,10)==null&&button.inspectionHitTest(10,10)==button&&button.tooltip()!=null,"disabled help is independent of activation");
        var label=Component.literal("Long title with Unicode: café and \uD83C\uDFB5");
        check(font.width(UiText.ellipsize(font,label,60))<=60,"styled Unicode ellipsis fits its actual font bounds");
        var tabs=new Tabs().setPlacement(Tabs.Placement.RIGHT);
        tabs.addTab(Component.literal("First"),UiIcons.PLAY,new Label(Component.literal("First")));
        tabs.addTab(Component.literal("Second"),UiIcons.SETTINGS,new Label(Component.literal("Second")));
        tabs.layout(font,theme,new Bounds(10,10,200,100));
        check(tabs.hitTest(200,45)==tabs,"side tab outer edge belongs to the input bounds");
        tabs.mouseClicked(200,45,0);check(tabs.selectedIndex()==1,"side tab click selects its page");
        tabs.setFocused(true);tabs.keyPressed(GLFW.GLFW_KEY_UP,0,0);check(tabs.selectedIndex()==0,"side tabs use vertical keyboard arrows");
        var bounded=Stepper.ofRange(Component.literal("Range"),0,10,1,10,v->Component.literal(v.toString()),v->actions[0]++);
        check(bounded.canStep(-1)&&!bounded.canStep(1)&&actions[0]==0,"bounded stepper disables only the unavailable direction");
        var slotsLabel=Component.literal("Slots");
        var slots=Stepper.ofRange(slotsLabel,2,8,1,5,v->Component.literal(v.toString()),v->{});
        var natural=slots.measureNatural(font,theme,1000,100);
        var stepLayout=Stepper.layout(font,theme,new Bounds(0,0,natural.width(),natural.height()),slotsLabel,Component.literal("5"));
        check(stepLayout.plus().x()-stepLayout.minus().right()>=30&&font.width(slotsLabel)<=stepLayout.labelRight()
            &&natural.height()>=theme.tokens().buttonMinimumHeight(),"Workshop stepper natural size fits label, arrows and value");
        var itemCard=new ItemCard(new ItemStack(Items.STONE),Component.literal("Stone"),()->{});
        itemCard.layout(font,theme,new Bounds(0,0,100,24));itemCard.tooltip(Component.literal("Custom"));
        check(!itemCard.itemTooltipAt(5,5).isEmpty()&&itemCard.itemTooltipAt(200,5).isEmpty()&&itemCard.tooltipAt(5,5)!=null,
            "item card reports its item for the screen's single tooltip pass");
        var list=new ScrollView(0);var child=list.add(new Label(Component.literal("A long row")));list.layout(font,theme,new Bounds(0,0,100,50));
        check(child.bounds().right()<=100-theme.skin().metrics().scrollbarHitWidth(),"Workshop reserves the scrollbar gutter");
    }

    /** The scrollbar once covered the last 8 pixels of every row in the flat themes, clear buttons included. */
    private void scrollLaneChecks(){
        for(var theme:List.of(UiTheme.DARK,UiTheme.LIGHT,UiTheme.WORKSHOP)){
            var list=new ScrollView(0);
            for(int i=0;i<8;i++){var row=new Row(0);var name=row.add(new Label(Component.literal("Row")));name.setPreferredSize(90,20);var clear=row.add(new Button(Component.literal("x"),()->{}));clear.setPreferredSize(12,14);list.add(row);}
            list.layout(font,theme,new Bounds(10,10,120,60));
            check(list.children().get(0).bounds().right()<=list.bounds().right()-theme.skin().metrics().scrollbarHitWidth()&&list.maxScrollOffset()>0,"overflowing list keeps the scrollbar lane free");
            var wide=new ScrollView(0);var only=wide.add(new Label(Component.literal("One row")));wide.layout(font,theme,new Bounds(0,0,120,60));
            check(theme.skin().pixelated()||only.bounds().right()==120,"list without overflow uses the full width");
            list.setScrollOffset(0);
            check(list.hitTest(106,20) instanceof Button,"control beside the scrollbar takes the click");
            check(list.hitTest(127,20)==list,"scrollbar lane belongs to the scroll view");
            check(UiLayoutAudit.audit(list,font,theme,width,height,List.of()).isEmpty(),"audit accepts a list with controls at its right edge");
        }
        var paged=new Tabs();paged.addTab(Component.literal("One"),new Label(Component.literal("Text")));paged.addTab(Component.literal("Two"),new Label(Component.literal("Text")));
        var page=new AbsoluteLayout();page.addAt(new Panel(new Row(0)),new Bounds(0,0,width,height));page.addAt(paged,new Bounds(4,4,150,80));page.addAt(new Toggle(Component.empty(),false,value->{}),new Bounds(4,90,28,16));
        page.layout(font,UiTheme.DARK,new Bounds(0,0,width,height));
        check(UiLayoutAudit.audit(page,font,UiTheme.DARK,width,height,List.of()).isEmpty(),"audit accepts tabs over a panel and a switch without a label");
        var root=new AbsoluteLayout();
        root.addAt(new Button(Component.literal("Under"),()->{}),new Bounds(10,10,60,20));
        root.addAt(new Button(Component.literal("Over"),()->{}),new Bounds(50,10,60,20));
        root.addAt(new Label(Component.literal("A label far too long for its place")),new Bounds(10,40,30,9));
        root.addAt(new Button(Component.literal("Out"),()->{}),new Bounds(width-20,60,60,20));
        root.layout(font,UiTheme.DARK,new Bounds(0,0,width,height));
        var kinds=UiLayoutAudit.audit(root,font,UiTheme.DARK,width,height,List.of()).stream().map(UiLayoutAudit.Problem::kind).toList();
        check(kinds.contains(UiLayoutAudit.Kind.COVERED)&&kinds.contains(UiLayoutAudit.Kind.TEXT_CUT)&&kinds.contains(UiLayoutAudit.Kind.OUTSIDE_SCREEN),"audit reports covered, cut and outside content: "+kinds);
        check(UiLayoutAudit.audit(root,font,UiTheme.DARK,width,height,List.of(new Bounds(100,15,18,18))).stream().anyMatch(p->p.detail().startsWith("by a slot")),"audit reports a control under a slot");
        double[] committed={-1};var slider=new Slider(0,10,5,1,v->{}).setOnCommit(v->committed[0]=v);
        slider.layout(font,UiTheme.DARK,new Bounds(0,0,140,18));
        slider.mouseClicked(20,9,0);slider.mouseDragged(100,9,0,80,0);check(committed[0]==-1,"slider holds the commit while dragging");
        slider.mouseReleased(100,9,0);check(committed[0]==slider.value(),"slider commits on release");
        slider.setFocused(true);slider.keyPressed(GLFW.GLFW_KEY_HOME,0,0);check(committed[0]==0,"slider commits each key step");
    }

    /** Row of the drag checks: hands over its index and remembers what was dropped on it. */
    private static final class DragRow extends UiComponent implements DragSource,DropTarget {
        final int index;Object dropped;boolean over;int presses;
        DragRow(int index){this.index=index;setPreferredSize(null,20);}
        @Override protected UiSize measureIntrinsic(net.minecraft.client.gui.Font f,UiTheme t,int w,int h){return new UiSize(w,20);}
        @Override public boolean mouseClicked(double x,double y,int b){return true;}
        @Override public boolean mouseReleased(double x,double y,int b){if(bounds().contains(x,y))presses++;return true;}
        @Override public Object dragPayload(double x,double y){return index;}
        @Override public void renderDragged(UiContext c,double x,double y){}
        @Override public void dragMoved(Object payload,boolean over,double x,double y){this.over=over;}
        @Override public boolean drop(Object payload,double x,double y){dropped=payload;return true;}
    }

    /** A source made of a label and a button, as a list row usually is. */
    private static final class DragCell extends UiContainer implements DragSource,DropTarget {
        final int index;Object dropped;
        DragCell(int index){this.index=index;add(new Button(Component.literal("B"),()->{}));}
        @Override protected UiSize measureIntrinsic(net.minecraft.client.gui.Font f,UiTheme t,int w,int h){return new UiSize(w,20);}
        @Override protected void layoutChildren(net.minecraft.client.gui.Font f,UiTheme t){children().get(0).layout(f,t,new Bounds(bounds().x(),bounds().y(),30,20));}
        @Override public Object dragPayload(double x,double y){return index;}
        @Override public void renderDragged(UiContext c,double x,double y){}
        @Override public void dragMoved(Object payload,boolean over,double x,double y){}
        @Override public boolean drop(Object payload,double x,double y){dropped=payload;return true;}
    }

    private void dragChecks(GuiGraphics graphics){
        for(boolean panel:new boolean[]{false,true}){
            var cells=new AbsoluteLayout();var from=new DragCell(1);var onto=new DragCell(2);
            if(panel)cells.addAt(new Panel(new Row(0)),new Bounds(0,0,200,100));
            cells.addAt(from,new Bounds(10,10,150,20));cells.addAt(onto,new Bounds(10,40,150,20));
            var probe=new OverlayProbe(cells,UiTheme.DARK);probe.init(Minecraft.getInstance(),width,height);
            probe.mouseClicked(150,20,0);probe.mouseDragged(150,50,0,0,30);probe.mouseReleased(150,50,0);
            check(Integer.valueOf(1).equals(onto.dropped),"a source is dragged by its blank part"+(panel?" over a panel":""));
        }
        var list=new ScrollView(0);var rows=new ArrayList<DragRow>();
        for(int i=0;i<10;i++)rows.add(list.add(new DragRow(i)));
        var other=new DragRow(99);var second=new Column(0);second.add(other);
        var tabs=new Tabs().addTab(Component.literal("List"),list).addTab(Component.literal("Other"),second);
        var root=new AbsoluteLayout();root.addAt(tabs,new Bounds(10,10,160,90));
        var screen=new OverlayProbe(root,UiTheme.DARK);screen.init(Minecraft.getInstance(),width,height);
        double x=rows.get(0).bounds().centerX(),y=rows.get(0).bounds().centerY(),to=rows.get(1).bounds().centerY();
        screen.mouseClicked(x,y,0);screen.mouseReleased(x,y,0);
        check(rows.get(0).presses==1&&rows.get(1).dropped==null,"press without movement stays a click");
        screen.mouseClicked(x,y,0);screen.mouseDragged(x,to,0,0,to-y);
        check(Integer.valueOf(0).equals(screen.draggedPayload())&&rows.get(0).presses==1,"moving away starts the drag and cancels the press");
        screen.render(graphics,(int)x,(int)to,0);
        check(rows.get(1).over&&!rows.get(0).over,"only the row under the pointer is told it is the destination");
        screen.mouseReleased(x,to,0);
        check(Integer.valueOf(0).equals(rows.get(1).dropped)&&!rows.get(1).over&&screen.draggedPayload()==null,"release delivers the payload");
        screen.mouseClicked(x,y,0);screen.mouseDragged(x,to,0,0,to-y);screen.keyPressed(GLFW.GLFW_KEY_ESCAPE,0,0);
        rows.get(1).dropped=null;screen.mouseReleased(x,to,0);
        check(rows.get(1).dropped==null&&screen.draggedPayload()==null,"Escape gives up the drag");
        double tabX=tabs.bounds().x()+font.width("List")+24,tabY=tabs.bounds().y()+4;
        screen.mouseClicked(x,y,0);screen.mouseDragged(tabX,tabY,0,1,1);
        screen.render(graphics,(int)tabX,(int)tabY,0);check(tabs.selectedIndex()==0,"passing over a tab does not open it");
        try{Thread.sleep(400);}catch(InterruptedException e){throw new IllegalStateException(e);}
        screen.render(graphics,(int)tabX,(int)tabY,0);check(tabs.selectedIndex()==1,"resting on a tab while dragging opens it");
        screen.mouseReleased(other.bounds().centerX(),other.bounds().centerY(),0);
        check(Integer.valueOf(0).equals(other.dropped),"payload lands on another page");
    }

    private void containerChecks(GuiGraphics graphics){
        var items=new SimpleContainer(2);items.setItem(0,new ItemStack(Items.DIAMOND));
        var root=new AbsoluteLayout();int[] actions={0};
        var button=root.addAt(new Button(Component.literal("Action"),()->actions[0]++),new Bounds(60,8,60,20));
        var text=root.addAt(new TextField(),new Bounds(8,60,100,18));
        var screen=new ContainerProbe(new MenuProbe(items),root);screen.init(Minecraft.getInstance(),width,height);
        Bounds slot=screen.slotBounds(screen.getMenu().slots.get(0));
        check(screen.panelBounds().equals(root.bounds())&&slot.width()==18&&slot.x()==screen.panelBounds().x()+9,"container root fills the vanilla panel");
        screen.mouseClicked(slot.centerX(),slot.centerY(),0);screen.mouseReleased(slot.centerX(),slot.centerY(),0);
        check(screen.clicks.equals(List.of("0 PICKUP")),"a slot click is the vanilla one: "+screen.clicks);
        screen.clicks.clear();screen.mouseClicked(button.bounds().centerX(),button.bounds().centerY(),0);screen.mouseReleased(button.bounds().centerX(),button.bounds().centerY(),0);
        check(actions[0]==1&&screen.clicks.isEmpty(),"a component beside the slots takes its own click");
        screen.mouseClicked(text.bounds().centerX(),text.bounds().centerY(),0);screen.mouseReleased(text.bounds().centerX(),text.bounds().centerY(),0);
        check(screen.keyPressed(GLFW.GLFW_KEY_E,0,0)&&!screen.closed,"the inventory key is a letter while typing");
        screen.charTyped('e',0);check(text.value().equals("e"),"text field in a container screen types");
        check(!screen.outsideForTest(screen.side.centerX(),screen.side.centerY())&&screen.outsideForTest(1,1),"a side plate is not outside the screen");
        check(UiLayoutAudit.audit(screen,font,width,height).isEmpty(),"audit accepts the container screen: "+UiLayoutAudit.audit(screen,font,width,height));
        screen.showModal(new Modal(Component.literal("Dialog"),new Label(Component.literal("Text"))));
        screen.mouseClicked(slot.centerX(),slot.centerY(),0);screen.mouseReleased(slot.centerX(),slot.centerY(),0);
        check(screen.clicks.isEmpty(),"slots are out of reach under a dialog");
        screen.render(graphics,slot.centerX(),slot.centerY(),0);
        check(screen.hoveredForTest()==null,"slots do not light up under a dialog");
    }

    private static final class MenuProbe extends AbstractContainerMenu {
        MenuProbe(SimpleContainer items){super(null,0);addSlot(new Slot(items,0,10,10));addSlot(new Slot(items,1,30,10));}
        @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
        @Override public boolean stillValid(Player player){return true;}
    }

    private static final class ContainerProbe extends UiContainerScreen<MenuProbe> {
        final List<String> clicks=new ArrayList<>();Bounds side=Bounds.EMPTY;boolean closed;
        ContainerProbe(MenuProbe menu,UiComponent root){super(menu,new Inventory(null),Component.literal("Container probe"),root,UiTheme.DARK,176,90);}
        @Override protected void init(){super.init();side=new Bounds(leftPos-60,topPos,56,60);}
        @Override public List<Bounds> sideBounds(){return List.of(side);}
        @Override protected void slotClicked(Slot slot,int id,int button,ClickType type){clicks.add(id+" "+type);}
        @Override public void onClose(){closed=true;}
        boolean outsideForTest(double x,double y){return hasClickedOutside(x,y,leftPos,topPos,0);}
        Slot hoveredForTest(){return hoveredSlot;}
    }

    private static final class OverlayProbe extends UiScreen {
        OverlayProbe(UiComponent root){this(root,UiTheme.WORKSHOP);}
        OverlayProbe(UiComponent root,UiTheme theme){super(Component.literal("Overlay probe"),root,theme);}
        void focusForTest(UiComponent component){focusComponent(component);}
        UiComponent focusForTest(){return focusedComponent();}
        void finishClose(UiContext context){renderClosingModal(context);}
    }
}
