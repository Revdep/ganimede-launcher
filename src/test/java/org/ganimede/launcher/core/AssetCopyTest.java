package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Issue 222: icons.bin is copied out of the APK once per version into no-backup storage and mapped; an old version's
 * copy and an interrupted one are deleted, never used. Expected API: AssetCopy.name(String asset, long apkUpdated),
 * AssetCopy.stale(List files, String current, String base) in the files' order, AssetCopy.usable(long length, long expected),
 * AssetCopy.read(Supplier fromCopy, Supplier fromAsset, Runnable discard) (lot-perf4, defect 1).
 */
public class AssetCopyTest {
    public static void testVersionedNameAndStaleFiles() {
        eq("icons-1733400000000.bin", AssetCopy.name("icons.bin", 1733400000000L), "named after the APK's update time");
        eq(List.of("icons-1.bin", "icons-1733400000000.bin.tmp"),
                AssetCopy.stale(List.of("icons-1.bin", "icons-1733400000000.bin", "icons-1733400000000.bin.tmp", "other.txt"),
                        "icons-1733400000000.bin", "icons"),
                "an old version's copy and an interrupted copy are deleted; the current copy and other files are not");
    }

    public static void testOnlyACompleteCopyIsUsed() {
        yes(AssetCopy.usable(4042681, 4042681), "the whole file: used");
        yes(!AssetCopy.usable(0, 4042681), "an empty file: copied again");
        yes(!AssetCopy.usable(-1, 4042681), "never copied (no file): copied");
        yes(!AssetCopy.usable(4042000, 4042681), "an interrupted copy: copied again");
    }

    /** The fonts use the same copy (issue 222, point 6): Roboto's clean-up must not take RobotoMono's current copy. */
    public static void testAFontsCopyIsNotAnotherFontsStaleFile() {
        eq(List.of("Roboto-1.ttf"),
                AssetCopy.stale(List.of("Roboto-1.ttf", "Roboto-5.ttf", "RobotoMono-5.ttf", "RobotoMono-1.ttf"), "Roboto-5.ttf", "Roboto"),
                "only Roboto's own old copy goes; RobotoMono's files are another asset's");
    }

    /**
     * Lot-perf4, defect 1: a power cut in the seconds after the first start of a version can leave the copy at its full
     * length with nothing written in it (zeros). Judged by its length it stays forever and the set refuses it at every start
     * (picked icons and the built-in pack gone until the next update): an unreadable copy is discarded, so the next start
     * copies it again, and this start reads the asset itself.
     */
    public static void testAnUnreadableCopyIsDiscardedAndTheAssetRead() throws IOException {
        byte[] asset = Files.readAllBytes(Path.of("src/test/resources/icons/icons-fixture.bin"));
        ByteBuffer zeroed = ByteBuffer.allocate(asset.length); // the whole length, every byte 0
        List<String> discarded = new ArrayList<>();
        IconSet set = AssetCopy.read(() -> IconSet.of(zeroed), () -> IconSet.of(asset), () -> discarded.add("icons-1733400000000.bin"));
        eq(IconSetTest.fixture().names(), set.names(), "this start draws the icons from the asset, not none");
        eq(List.of("icons-1733400000000.bin"), discarded, "the unreadable copy is deleted once, so the next start makes a new one");
    }

    /** A copy that reads is used as it is: the 4 MB asset is not decompressed again and the copy is not touched. */
    public static void testAReadableCopyIsUsedAndKept() throws IOException {
        byte[] bytes = Files.readAllBytes(Path.of("src/test/resources/icons/icons-fixture.bin"));
        AtomicInteger assetReads = new AtomicInteger(), discards = new AtomicInteger();
        IconSet set = AssetCopy.read(() -> IconSet.of(ByteBuffer.wrap(bytes)),
                () -> { assetReads.incrementAndGet(); return IconSet.of(bytes); }, discards::incrementAndGet);
        eq(IconSetTest.fixture().names(), set.names(), "the set is the copy's");
        eq(0, assetReads.get(), "the asset is not read when the copy reads");
        eq(0, discards.get(), "a readable copy is kept");
    }
}
