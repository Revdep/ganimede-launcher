package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;
import java.util.Map;

public class FolderOrderTest {
    // a 2-column grid of 5 icons, 100 wide and 80 tall each: slots 0..4 have top-left corners at
    // (50,40) (150,40) (50,120) (150,120) (50,200)
    private static final float[] XS = {50, 150, 50, 150, 50}, YS = {40, 40, 120, 120, 200};

    public static void testTheSlotNearestTheFingerIsPicked() {
        eq(0, FolderOrder.nearest(60, 30, XS, YS), "finger over the first icon");
        eq(3, FolderOrder.nearest(140, 130, XS, YS), "finger over the fourth icon");
        eq(1, FolderOrder.nearest(190, 60, XS, YS), "between rows, nearer the top right one");
    }

    public static void testAFingerOutsideTheFolderStillLandsOnAnInsideSlot() {
        eq(4, FolderOrder.nearest(-500, 900, XS, YS), "far below-left: the last slot, never outside");
        eq(1, FolderOrder.nearest(900, -900, XS, YS), "far above-right: the top right slot");
    }

    public static void testADraggedIconNearAnEdgeScrollsTheFolderThatWay() {
        // the visible part runs from y 100 to y 900; the edge zones are 100 tall, at most 30 px per step
        eq(0, FolderOrder.autoscroll(500, 100, 900, 100, 30), "in the middle: no scroll");
        eq(-15, FolderOrder.autoscroll(150, 100, 900, 100, 30), "half way into the top zone: up, half speed");
        eq(15, FolderOrder.autoscroll(850, 100, 900, 100, 30), "half way into the bottom zone: down, half speed");
        eq(-30, FolderOrder.autoscroll(-400, 100, 900, 100, 30), "far above the view: up, never faster than the maximum");
        eq(30, FolderOrder.autoscroll(2000, 100, 900, 100, 30), "far below the view: down, never faster than the maximum");
    }

    public static void testMovingForwardShiftsTheOthersBack() {
        eq(List.of("b", "c", "a", "d"), FolderOrder.move(List.of("a", "b", "c", "d"), 0, 2), "a goes to place 2");
    }

    public static void testMovingBackShiftsTheOthersForward() {
        eq(List.of("a", "d", "b", "c"), FolderOrder.move(List.of("a", "b", "c", "d"), 3, 1), "d goes to place 1");
    }

    public static void testMovingOntoItselfOrPastTheEndsKeepsEveryEntry() {
        eq(List.of("a", "b", "c"), FolderOrder.move(List.of("a", "b", "c"), 1, 1), "same place: unchanged");
        eq(List.of("b", "c", "a"), FolderOrder.move(List.of("a", "b", "c"), 0, 9), "past the end: last place");
        eq(List.of("c", "a", "b"), FolderOrder.move(List.of("a", "b", "c"), 2, -4), "before the start: first place");
    }

    public static void testReorderedShownEntriesTakeTheirOwnPlacesAmongHiddenOnes() {
        // "x" is an app no longer installed: not shown, it keeps its place
        eq(List.of("c", "x", "a", "b"), FolderOrder.reorderShown(List.of("a", "x", "b", "c"), List.of("c", "a", "b")),
                "the shown ones are permuted, the missing one stays where it was");
    }

    public static void testAnEntryNoLongerInTheFolderLeavesTheStoredOrderUntouched() {
        // the folder was edited while the pop-up was open: "c" is not stored any more, so the order cannot be applied
        eq(List.of("a", "b"), FolderOrder.reorderShown(List.of("a", "b"), List.of("b", "c", "a")),
                "a stale shown list changes nothing");
        eq(List.of("a", "b"), FolderOrder.reorderShown(List.of("a", "b"), List.of("b")),
                "a shown list that lost an entry changes nothing");
    }

    public static void testChoosingAppsKeepsTheOrderAndCanDropAShortcut() {
        // stored: a shortcut between two apps; the dialog lists the shortcut first, then the apps alphabetically
        List<String> stored = List.of("b", "s:pkg|id|Mail", "a"), listed = List.of("s:pkg|id|Mail", "a", "b", "c");
        eq(List.of("b", "a", "c"), FolderOrder.chosen(stored, listed, List.of("a", "b", "c")),
                "the unchecked shortcut leaves, the kept ones keep their order, a new one goes last");
        eq(stored, FolderOrder.chosen(stored, listed, List.of("s:pkg|id|Mail", "a", "b")), "nothing changed: the same order");
        // "h" is stored but not listed (a hidden app): unchecking cannot reach it, so it stays
        eq(List.of("b", "h", "a"), FolderOrder.chosen(List.of("b", "s:pkg|id|Mail", "h", "a"), listed, List.of("a", "b")),
                "an entry the dialog did not list stays in the folder");
    }

    public static void testAPopUpLooksTheSameUnlessWhatItDrawsChanges() {
        Map<String, String> names = Map.of("a", "Mail", "b", "Maps"), icons = Map.of("a", "", "b", "arcticons|maps");
        var before = FolderOrder.looks(List.of("a", "b"), List.of(), names::get, icons::get);
        eq(before, FolderOrder.looks(List.of("b", "a"), List.of(), names::get, icons::get), "reordered: the same look");
        Map<String, String> renamed = Map.of("a", "Posta", "b", "Maps");
        eq(false, before.equals(FolderOrder.looks(List.of("a", "b"), List.of(), renamed::get, icons::get)), "renamed: rebuilt");
        Map<String, String> picked = Map.of("a", "arcticons|okay", "b", "arcticons|maps");
        eq(false, before.equals(FolderOrder.looks(List.of("a", "b"), List.of(), names::get, picked::get)), "a new icon: rebuilt");
        eq(false, before.equals(FolderOrder.looks(List.of("a", "b"), List.of(), names::get, Map.of("b", "arcticons|maps")::get)),
                "an entry no longer drawn (uninstalled): rebuilt");
    }

    // issue 198: a widget leaves a folder
    public static void testRemovingAWidgetKeepsTheFolderOtherWidgetsInOrder() {
        eq(List.of("12", "56"), FolderOrder.withoutWidget(List.of("12", "34", "56"), "34"),
                "the middle widget leaves, the others keep their order");
        eq(List.of(), FolderOrder.withoutWidget(List.of("34"), "34"), "the folder's only widget leaves: none left");
        eq(List.of("12", "56"), FolderOrder.withoutWidget(List.of("12", "56"), "34"),
                "an id the folder no longer holds (a pop-up out of date): nothing changes");
    }

    public static void testAnOpenPopUpThatLostAWidgetIsBuiltAgain() {
        Map<String, String> names = Map.of("a", "Mail", "b", "Maps"), icons = Map.of("a", "", "b", "");
        List<String> apps = List.of("a", "b");
        var two = FolderOrder.looks(apps, List.of("12", "34"), names::get, icons::get);
        var one = FolderOrder.looks(apps, List.of("12"), names::get, icons::get);
        yes(!two.equals(one), "one of two widgets removed: the open pop-up is rebuilt without it");
        yes(!one.equals(FolderOrder.looks(apps, List.of(), names::get, icons::get)),
                "the only widget removed, the apps unchanged: the open pop-up is rebuilt without it");
    }

    public static void testAnUpdateOfAnAppInTheFolderRedrawsItsIconOtherAppsUpdatesChangeNothing() {
        List<String> stored = List.of("a", "b"); // c is installed but not in this folder
        Map<String, String> names = Map.of("a", "Mail", "b", "Maps", "c", "Camera");
        String a = FolderOrder.drawnIcon("", "/data/app/~~x1/a-1"), b = FolderOrder.drawnIcon("", "/data/app/~~y1/b-1");
        String c = FolderOrder.drawnIcon("", "/data/app/~~z1/c-1");
        Map<String, String> before = Map.of("a", a, "b", b, "c", c);
        Map<String, String> otherUpdated = Map.of("a", a, "b", b, "c", FolderOrder.drawnIcon("", "/data/app/~~z2/c-2"));
        Map<String, String> mailUpdated = Map.of("a", FolderOrder.drawnIcon("", "/data/app/~~x2/a-2"), "b", b, "c", c);
        var look = FolderOrder.looks(stored, List.of(), names::get, before::get);
        eq(look, FolderOrder.looks(stored, List.of(), names::get, otherUpdated::get), "Camera updated: same look");
        eq(false, look.equals(FolderOrder.looks(stored, List.of(), names::get, mailUpdated::get)),
                "Mail, in the folder, updated: rebuilt (its own icon may have changed)");
        eq(false, a.equals(FolderOrder.drawnIcon("arcticons|okay", "/data/app/~~x1/a-1")), "a picked icon: new look");
    }

    public static void testTheButtonDropsTheDefaultNameOlderBuildsSavedForIt() {
        eq("", FolderOrder.title("button", "Quick button"), "English legacy name");
        eq("", FolderOrder.title("button", "Pulsante rapido"), "Italian legacy name");
        eq("", FolderOrder.title("button", ""), "no name saved");
        eq("Pulsante rapido", FolderOrder.title("f1", "Pulsante rapido"), "a folder may be called that");
        eq("Work", FolderOrder.title("button", "Work"), "a name the user chose");
    }

    // ---- issue 237: a folder's widgets are stored as the panel's are, "id" or "id:height" (dp), one page of WidgetPages

    public static void testAResizedFolderWidgetKeepsTheOthersAndTheirOrder() {
        List<String> stored = List.of("12", "34:120");
        eq(List.of("12:200", "34:120"), FolderOrder.resizedWidget(stored, "12", 200), "12 pulled to 200 dp; 34 keeps its 120, in order");
        eq(List.of("12", "34:120"), FolderOrder.resizedWidget(List.of("12:200", "34:120"), "12", 0), "0 is the natural height again: no :height");
        eq(stored, FolderOrder.resizedWidget(stored, "99", 200), "a widget no longer in the folder changes nothing");
    }

    public static void testAnOpenPopUpIsNotRebuiltByAResizeOrAReorder() {
        var plain = FolderOrder.looks(List.of(), List.of("12", "34"), k -> "", k -> null);
        eq(plain, FolderOrder.looks(List.of(), List.of("12:200", "34"), k -> "", k -> null),
                "a height chosen with the handle is drawn by the open pop-up already: no rebuild under the finger");
        eq(plain, FolderOrder.looks(List.of(), List.of("34", "12"), k -> "", k -> null), "a reorder alone: no rebuild");
        eq(false, plain.equals(FolderOrder.looks(List.of(), List.of("12", "56"), k -> "", k -> null)),
                "another widget in place of 34: rebuilt");
    }

    public static void testADroppedFolderWidgetTakesTheSlotUnderTheFinger() {
        // three widgets of 100 dp: midpoints at 50, 150, 250; the dropped one's own place does not count
        List<String> stored = List.of("1:100", "2:100", "3:100");
        eq(List.of("3:100", "1:100", "2:100"), FolderOrder.droppedWidget(stored, "3", 40, Map.of()),
                "dropped at y 40, above the first one's middle (50): first");
        eq(List.of("1:100", "3:100", "2:100"), FolderOrder.droppedWidget(stored, "3", 120, Map.of()),
                "dropped at y 120, past the first's middle (50) and before the second's (150): second, heights kept");
        eq(List.of("2", "1", "3"), FolderOrder.droppedWidget(List.of("1", "2", "3"), "1", 130, Map.of("1", 80, "2", 80, "3", 80)),
                "natural heights of 80: the second's middle is 120, so y 130 puts 1 after 2");
    }

    public static void testDestinationsLeaveOutTheSourceAndTheButton() {
        Map<String, String> names = Map.of("a", "Alfa", "b", "Beta", "button", "Ganimede");
        eq(List.of("b"), FolderOrder.destinations(List.of("a", "button", "b"), "a", names::get),
                "from folder a: neither a itself nor the Ganimede button, which is not a folder");
        eq(List.of(), FolderOrder.destinations(List.of("a", "button"), "a", names::get), "no other folder: nothing to offer");
    }

    public static void testDestinationsAreInAlphabeticalOrderOfTheirNames() {
        Map<String, String> names = Map.of("z", "Zeta", "b", "alfa", "c", "Beta", "e", "\u00c8lite", "f", "Fiori");
        eq(List.of("b", "c", "e", "f", "z"), FolderOrder.destinations(List.of("z", "f", "b", "e", "c"), null, names::get),
                "by name as a person reads it: lower case \"alfa\" before \"Beta\", \"\u00c8lite\" among the E's, not by code point");
    }

    public static void testFromThePanelEveryFolderButTheButtonIsADestination() {
        Map<String, String> names = Map.of("a", "Alfa", "b", "Beta", "button", "Ganimede");
        eq(List.of("a", "b"), FolderOrder.destinations(List.of("a", "button", "b"), null, names::get),
                "from the widget panel (no source folder): every folder but the button");
        eq(List.of(), FolderOrder.destinations(List.of("button"), null, names::get), "only the button: no folder, the command is hidden");
    }

    public static void testAMovedWidgetLeavesOneListAndIsFirstInTheOther() {
        // a folder's widgets are one page of the stored form: "12:200,34"
        eq(java.util.Optional.of(new WidgetPages.Moved("34", "12:200,56")), WidgetPages.moved("12:200,34", "56", "12"),
                "out of the source, first in the destination, with its 200 dp");
        eq(java.util.Optional.of(new WidgetPages.Moved("34", "12:200,56")), WidgetPages.moved("12:200,34", "12,56", "12"),
                "already in the destination (a write cut short): there once, first, with its height");
        eq(java.util.Optional.of(new WidgetPages.Moved("", "12:200")), WidgetPages.moved("12:200", "", "12"), "the only widget into an empty folder");
    }

    public static void testAWidgetNoLongerInTheSourceIsNotMoved() {
        // lot 237 defect 8: Layout.moveWidget wrote both lists anyway and Folders said "Moved to…"; the core says so, not with null
        eq(java.util.Optional.empty(), WidgetPages.moved("34", "56", "12"),
                "12 left the folder meanwhile (a pop-up out of date): not moved (empty), so nothing is written and nothing said");
        eq(java.util.Optional.empty(), WidgetPages.moved("1|3", "56", "9"), "the same from the panel: 9 is on no page, not moved");
    }

    public static void testOnlyTheEntriesAPopUpDrawsTakeItsRows() {
        // lot 237 defect 7: the Home counted the drawn entries, a pinned shortcut (PinActivity) every stored one
        java.util.function.Predicate<String> installed = k -> !k.equals("gone/.Gone");
        List<String> stored = List.of("a/.A", "s:p/id/Note", "gone/.Gone");
        eq(2, FolderOrder.drawn(stored, installed), "an installed app and a shortcut are drawn; an uninstalled app takes no place");
        List<String> threeAndGone = List.of("a/.A", "b/.B", "c/.C", "gone/.Gone");
        int drawn = FolderOrder.drawn(threeAndGone, installed);
        eq(false, FolderLook.rowsFit(drawn, drawn + 1, 3, 120, 100, true),
                "3 columns, 3 drawn: one more opens a second row, 120 px in 100 free, refused (4 stored to 5 would wrongly fit in row 2)");
    }
}
