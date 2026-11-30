package org.ganimede.launcher.core;

/** Which choice of a settings group a stored value is: none when it matches no choice, never the first by default. */
public final class Choices {
    public static int index(String[] values, String stored) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(stored)) return i;
        return -1;
    }

    public static int index(int[] values, int stored) {
        for (int i = 0; i < values.length; i++) if (values[i] == stored) return i;
        return -1;
    }

    /** The name of the stored value's choice for a summary line; a value of its own shows as it is. */
    public static String label(String[] names, String[] values, String stored) {
        int i = index(values, stored);
        return i < 0 ? stored : names[i];
    }
}
