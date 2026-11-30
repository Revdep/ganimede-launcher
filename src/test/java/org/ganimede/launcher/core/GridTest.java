package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

public class GridTest {
    private static Map<Integer, String> cells(Object... kv) {
        Map<Integer, String> m = new TreeMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((Integer) kv[i], (String) kv[i + 1]);
        return m;
    }

    public static void testFirstEmptyCell() {
        eq(1, Grid.firstEmpty(cells(0, "a", 2, "b"), Set.of(), 0, 4), "the gap");
        eq(0, Grid.firstEmpty(cells(0, ""), Set.of(), 0, 4), "an empty name is an empty cell");
        eq(-1, Grid.firstEmpty(cells(0, "a", 1, "b"), Set.of(), 0, 2), "every page full");
        eq(-1, Grid.firstEmpty(cells(), Set.of(), 0, 0), "no cells at all");
        eq(6, Grid.firstEmpty(cells(1, "", 4, "a"), Set.of(5), 4, 8), "page two of four cells: past a full and a reserved cell");
        eq(-1, Grid.firstEmpty(cells(4, "a", 5, "b"), Set.of(6, 7), 4, 8), "page two taken by icons and a block");
    }

    public static void testFreeCellKeepsThePressedCellOnlyWhileItIsEmpty() {
        eq(5, Grid.freeCell(cells(4, "a"), Set.of(), 5, 4, 8), "the pressed cell, still empty");
        eq(6, Grid.freeCell(cells(4, "a", 5, "new app"), Set.of(), 5, 4, 8), "taken meanwhile: the page's next free one");
        eq(7, Grid.freeCell(cells(4, "a"), Set.of(5, 6), 5, 4, 8), "covered by a block meanwhile");
        eq(-1, Grid.freeCell(cells(4, "a", 5, "b", 6, "c", 7, "d"), Set.of(), 5, 4, 8), "the page filled up");
        eq(4, Grid.freeCell(cells(), Set.of(), -1, 4, 8), "nothing pressed: the page's first free one");
    }

    public static void testSeedTakesTheFavouritesInOrderUpToTheSize() {
        eq(cells(0, "a", 1, "f:1"), Grid.seed(List.of("a", "f:1", "s:x"), 2), "the first two");
    }

    public static void testFavouritesShareTheFirstPageWithoutResettingManualMoves() {
        Map<Integer, String> g = cells(0, "b", 1, "x", 4, "a");
        eq(List.of(), Grid.syncFavourites(g, Set.of(2), List.of("d"), List.of("a", "b", "d"),
                List.of("a", "c", "d"), 4), "every new favourite fits");
        eq(cells(0, "c", 1, "x", 4, "a"), g,
                "removed favourites leave; a manually moved favourite stays put; the new one uses page one");
    }

    public static void testFavouritesReportThoseThatDoNotFitOnTheFirstPage() {
        Map<Integer, String> g = cells(0, "x");
        eq(List.of("b"), Grid.syncFavourites(g, Set.of(), List.of(), List.of(), List.of("a", "b"), 2),
                "the item beyond the page is reported");
        eq(cells(0, "x", 1, "a"), g, "free first-page cells are still used");
    }

    public static void testNewFavouriteMovesFromAnAutomaticLaterPage() {
        Map<Integer, String> g = cells(1, "x", 4, "a", 5, "c");
        Grid.syncFavourites(g, Set.of(2), List.of(), List.of("a"), List.of("a", "c"), 4);
        eq(cells(0, "c", 1, "x", 4, "a"), g,
                "an existing favourite keeps its manual page while a newly chosen app joins page one");
    }

    public static void testMovePageShiftsThoseBetween() {
        // 2 cells per page, 3 pages: page 0 goes last, pages 1 and 2 move back one
        Map<Integer, String> g = cells(0, "a", 1, "b", 2, "c", 5, "d");
        eq(cells(0, "c", 3, "d", 4, "a", 5, "b"), Grid.movePage(g, 2, 3, 0, 2), "first to last");
        eq(cells(0, "c", 2, "a", 3, "b", 5, "d"), Grid.movePage(g, 2, 3, 1, 0), "second to first");
    }

    public static void testDeletePageMovesTheLaterOnesBack() {
        Map<Integer, String> g = cells(0, "a", 2, "b", 3, "c", 4, "d");
        eq(cells(0, "a", 2, "d"), Grid.deletePage(g, 2, 3, 1), "page two gone, page three now second");
        eq(cells(0, "b", 1, "c", 2, "d"), Grid.deletePage(g, 2, 3, 0), "first page gone");
    }

    public static void testPlaceAllFillsFreeCellsFromPageTwo() {
        // 2 cells per page, 1 page; "x" is temporarily hidden past it, "b" sits in a folder, "c" in the dock
        Map<Integer, String> g = cells(0, "f:1", 7, "x");
        int pages = Grid.placeAll(g, 2, 1, List.of("c"), List.of("a", "b", "c", "x", "y"), List.of(),
                e -> e.equals("f:1") ? List.of("b") : List.of());
        eq(cells(0, "f:1", 2, "a", 3, "y", 7, "x"), g,
                "missing apps fill visible cells while hidden placement stays saved");
        eq(2, pages, "only missing apps add pages");
    }

    public static void testPlaceAllSkipsTakenCellsAndKeepsMorePages() {
        Map<Integer, String> g = cells(2, "a", 4, "b");
        eq(4, Grid.placeAll(g, 2, 4, List.of(), List.of("a", "b", "c"), List.of(), e -> List.of()), "never fewer pages");
        eq(cells(2, "a", 3, "c", 4, "b"), g, "into the first free cell from page two");
    }

    public static void testPlaceAllLeavesReservedCellsFree() {
        Map<Integer, String> g = cells(0, "f:1");
        Grid.placeAll(g, 2, 1, List.of(), List.of("a", "b"), List.of(2), e -> List.of());
        eq(cells(0, "f:1", 3, "a", 4, "b"), g, "a block covers cell 2: nothing is put there, nothing is left in it");
    }

    public static void testSortedByLabelIgnoresCase() {
        Map<String, String> label = Map.of("k1", "Cherry", "k2", "banana", "k3", "apple");
        eq(List.of("k3", "k2", "k1"), Grid.sortedByLabel(List.of("k1", "k2", "k3"), label::get), "a < b < C");
    }

    public static void testPlaceAllWithNothingMissingChangesNothing() {
        Map<Integer, String> g = cells(0, "a", 1, "b");
        eq(0, Grid.placeAll(g, 2, 1, List.of(), List.of("a"), List.of(), e -> List.of()), "nothing to place");
        eq(cells(0, "a", 1, "b"), g, "untouched");
    }

    public static void testPlaceAllKeepsCellsHiddenByATemporarySmallerGrid() {
        Map<Integer, String> g = cells(0, "a", 9, "far");
        eq(0, Grid.placeAll(g, 2, 1, List.of(), List.of("a", "far"), List.of(), e -> List.of()), "nothing needs moving");
        eq(cells(0, "a", 9, "far"), g, "the hidden placement returns when the grid grows again");
    }

    public static void testDefaultsStableAcrossOrientation() {
        eq("[5, 5, 5]", java.util.Arrays.toString(Grid.defaults(412, 915)), "portrait");
        eq("[5, 5, 5]", java.util.Arrays.toString(Grid.defaults(915, 412)), "landscape, same grid");
        eq("[4, 4, 4]", java.util.Arrays.toString(Grid.defaults(300, 500)), "smaller");
        eq("[3, 3, 3]", java.util.Arrays.toString(Grid.defaults(200, 300)), "tiny");
        eq("[4, 4, 4]", java.util.Arrays.toString(Grid.defaults(500, 300)), "smaller, landscape");
        eq("[4, 4, 4]", java.util.Arrays.toString(Grid.defaults(800, 400)), "a wide short screen is not a 5x5 one");
        eq("[3, 3, 3]", java.util.Arrays.toString(Grid.defaults(300, 200)), "tiny, landscape");
    }

    public static void testCellIndexIsPageThenRowThenColumnAndBack() {
        eq(0, Grid.index(0, 0, 0, 4, 5), "first cell");
        eq(19, Grid.index(0, 4, 3, 4, 5), "last cell of page 1 of a 4x5 grid");
        eq(20, Grid.index(1, 0, 0, 4, 5), "first cell of page 2");
        eq(39, Grid.index(1, 4, 3, 4, 5), "last cell of page 2");
        for (int i = 0; i < 60; i++) {
            int[] c = Grid.cell(i, 4, 5);
            eq(i, Grid.index(c[0], c[2], c[1], 4, 5), "round trip of " + i);
        }
        eq("[1, 3, 4]", java.util.Arrays.toString(Grid.cell(39, 4, 5)), "page, column, row of the last cell of page 2");
        eq("[0, 2, 1]", java.util.Arrays.toString(Grid.cell(6, 4, 5)), "page, column, row of cell 6");
    }

    public static void testCellsFillTheSideWithNoGapAndEachIsOneNthWide() {
        for (int cols : new int[]{3, 4, 5}) {
            int width = 1000, sum = 0;
            for (int c = 0; c < cols; c++) {
                int w = Grid.edge(width, c + 1, cols) - Grid.edge(width, c, cols);
                yes(Math.abs(w - width / (double) cols) < 1, cols + " columns: cell " + c + " is a " + cols + "th wide, " + w);
                sum += w;
            }
            eq(width, sum, cols + " columns: the cells end where the side ends");
        }
        yes(Grid.edge(1000, 1, 4) > Grid.edge(1000, 1, 5), "4 columns: the cells widen");
    }

    public static void testAFolderKeyThatNoLongerExistsIsAnEmptySpot() {
        Predicate<String> exists = k -> !k.equals("f:777");
        eq("", Grid.occupant("f:777", exists), "a deleted folder's key left in a cell");
        eq("", Grid.occupant("", exists), "an empty cell");
        eq("f:3", Grid.occupant("f:3", exists), "a folder that is kept");
        eq("a", Grid.occupant("a", exists), "an app");
        String saved = "f:777";
        eq("MOVE {13=a} [, ]", show(Grid.drop(cells(0, "a", 13, saved), dock("", ""), "g:0", "g:13", "a", Grid.occupant(saved, exists))),
                "a drop on the grid spot of a deleted folder moves, it does not join it");
        eq("MOVE {} [a, ]", show(Grid.drop(cells(0, "a"), dock("f:777", ""), "g:0", "d:0", "a", Grid.occupant("f:777", exists))),
                "the same on a dock slot");
    }

    private static String[] dock(String... s) { return s; }

    private static String show(Grid.Drop d) {
        return d.kind + " " + d.cells + " " + java.util.Arrays.toString(d.dock);
    }

    public static void testDropOnAnEmptyCellOrSlotMoves() {
        eq("MOVE {5=a} [, ]", show(Grid.drop(cells(0, "a"), dock("", ""), "g:0", "g:5", "a", "")), "grid to grid");
        eq("MOVE {} [a, ]", show(Grid.drop(cells(0, "a"), dock("", ""), "g:0", "d:0", "a", "")), "grid to dock");
        eq("MOVE {3=a} [, ]", show(Grid.drop(cells(), dock("a", ""), "d:0", "g:3", "a", "")), "dock to grid");
        eq("MOVE {} [, a]", show(Grid.drop(cells(), dock("a", ""), "d:0", "d:1", "a", "")), "dock to dock");
    }

    public static void testDropOnItselfDoesNothing() {
        eq("NONE {0=a} [, ]", show(Grid.drop(cells(0, "a"), dock("", ""), "g:0", "g:0", "a", "")), "own cell");
        eq("NONE {} [a, ]", show(Grid.drop(cells(), dock("a", ""), "d:0", "d:0", "a", "")), "own slot");
    }

    public static void testDropOnAnotherAppMakesAFolder() {
        Grid.Drop d = Grid.drop(cells(0, "a", 1, "b"), dock("", ""), "g:0", "g:1", "a", "b");
        eq("NEW_FOLDER {1=a} [, ]", show(d), "the cell holds the dragged one until the folder exists");
        d.fill("f:7");
        eq("{1=f:7}", d.cells.toString(), "then the folder takes the cell");
    }

    public static void testDropOnADockedAppSwaps() {
        eq("SWAP {0=b} [, a]", show(Grid.drop(cells(0, "a"), dock("", "b"), "g:0", "d:1", "a", "b")), "no folder in the dock");
    }

    public static void testDropAnAppOnAFolderJoinsIt() {
        eq("JOIN_FOLDER {1=f:1} [, ]", show(Grid.drop(cells(0, "a", 1, "f:1"), dock("", ""), "g:0", "g:1", "a", "f:1")), "grid");
        eq("JOIN_FOLDER {} [f:1, ]", show(Grid.drop(cells(0, "a"), dock("f:1", ""), "g:0", "d:0", "a", "f:1")), "dock folder too");
    }

    public static void testDropAFolderOnAnIconSwaps() {
        eq("SWAP {0=a, 1=f:1} [, ]", show(Grid.drop(cells(0, "f:1", 1, "a"), dock("", ""), "g:0", "g:1", "f:1", "a")), "folder on app");
        eq("SWAP {0=f:2, 1=f:1} [, ]", show(Grid.drop(cells(0, "f:1", 1, "f:2"), dock("", ""), "g:0", "g:1", "f:1", "f:2")), "folder on folder");
        eq("SWAP {0=a} [f:1, ]", show(Grid.drop(cells(0, "f:1"), dock("a", ""), "g:0", "d:0", "f:1", "a")), "folder on a docked app");
    }

    public static void testDropOnRemoveTakesItOffTheHome() {
        eq("REMOVE {} [, ]", show(Grid.drop(cells(0, "a"), dock("", ""), "g:0", "remove", "a", "")), "from the grid");
        eq("REMOVE {} [, ]", show(Grid.drop(cells(), dock("a", ""), "d:0", "remove", "a", "")), "from the dock");
    }

    public static void testDropDoesNotChangeItsInputs() {
        Map<Integer, String> c = cells(0, "a");
        String[] d = dock("", "");
        Grid.drop(c, d, "g:0", "g:5", "a", "");
        eq("{0=a}", c.toString(), "cells");
        eq("[, ]", java.util.Arrays.toString(d), "dock");
    }

    public static void testDockToggleTakesAnAppOutOrFillsTheFirstFreeSlot() {
        eq("[a, ]", java.util.Arrays.toString(Grid.dockToggle(dock("a", "b"), "b")), "docked: taken out");
        eq("[a, c]", java.util.Arrays.toString(Grid.dockToggle(dock("a", ""), "c")), "not docked: first free slot");
        eq("[c, b]", java.util.Arrays.toString(Grid.dockToggle(dock("", "b"), "c")), "a free slot before a taken one");
    }

    public static void testDockToggleOnAFullDockChangesNothing() {
        eq(null, Grid.dockToggle(dock("a", "b"), "c"), "the dock is full: no change");
    }

    public static void testDockToggleDoesNotChangeItsInput() {
        String[] d = dock("a", "");
        Grid.dockToggle(d, "c");
        eq("[a, ]", java.util.Arrays.toString(d), "input");
    }

    public static void testRemoveEntryTakesItOffTheGridAndTheDock() {
        Map<Integer, String> c = cells(0, "a", 3, "b", 7, "a");
        java.util.List<String> d = new java.util.ArrayList<>(List.of("a", "", "b"));
        Grid.removeEntry(c, d, "a");
        eq("{3=b}", c.toString(), "grid");
        eq("[, b]", d.toString(), "dock");
    }

    public static void testPageEmptyIsNeitherCellsNorBlocks() {
        // 2 cells per page: page 1 holds "c" in cell 2, page 2 only the clock block
        Map<Integer, String> g = cells(0, "a", 2, "c", 3, "");
        List<Blocks.Item> clock = List.of(new Blocks.Item("clock", 2, 0, 0, 3, 2));
        eq(false, Grid.pageEmpty(g, 2, 1, clock), "a cell makes the page hold something");
        eq(false, Grid.pageEmpty(g, 2, 2, clock), "a block alone makes the page hold something");
        eq(true, Grid.pageEmpty(g, 2, 3, clock), "no cell and no block: empty, goes without asking");
        eq(true, Grid.pageEmpty(cells(3, ""), 2, 1, List.of()), "an empty-string cell is no entry");
    }
}
