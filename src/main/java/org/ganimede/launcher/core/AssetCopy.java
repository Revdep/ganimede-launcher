package org.ganimede.launcher.core;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * An asset copied out of the APK once per version (issue 222: icons.bin, mapped instead of decompressed at every start),
 * named after the APK's update time; an old version's copy and an interrupted one are deleted, never used.
 */
public final class AssetCopy {
    private AssetCopy() {}

    /** "icons.bin" → "icons": what every copy's name starts with. */
    public static String base(String asset) {
        int dot = asset.lastIndexOf('.');
        return dot < 0 ? asset : asset.substring(0, dot);
    }

    /** "icons.bin" of an APK updated at 1733400000000 → "icons-1733400000000.bin". */
    public static String name(String asset, long apkUpdated) {
        String base = base(asset);
        return base + "-" + apkUpdated + asset.substring(base.length());
    }

    /** The copies of {@code base} other than {@code current} (old versions, interrupted ".tmp" copies), in the files' order. */
    public static List<String> stale(List<String> files, String current, String base) {
        String prefix = base + "-";
        return files.stream().filter(f -> !f.equals(current) && f.startsWith(prefix) && f.length() > prefix.length()
                && Character.isDigit(f.charAt(prefix.length()))).collect(Collectors.toList());
    }

    /** Whether a copy of this length (-1: none) is the whole asset. */
    public static boolean usable(long length, long expected) {
        return length > 0 && length == expected;
    }

    /**
     * The copy's content; when it does not read (a power cut can leave a copy of the right length unwritten, lot-perf4),
     * {@code discard} drops it, so the next start copies again, and this start reads the asset itself.
     */
    public static <T> T read(Supplier<T> fromCopy, Supplier<T> fromAsset, Runnable discard) {
        try {
            return fromCopy.get();
        } catch (RuntimeException unreadable) {
            discard.run();
            return fromAsset.get();
        }
    }
}
