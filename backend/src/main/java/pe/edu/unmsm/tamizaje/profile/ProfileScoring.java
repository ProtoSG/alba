package pe.edu.unmsm.tamizaje.profile;

import java.util.List;

/** Pure scale scoring for the profile variables derived from questionnaires. */
public final class ProfileScoring {
    private ProfileScoring() {}

    /** PSS-4: four items 0-4; items 2 and 3 are reversed (4 - x). Result 0-16. */
    public static int pss4(List<Integer> items) {
        if (items == null || items.size() != 4) throw new IllegalArgumentException("PSS-4 requires 4 items");
        int sum = 0;
        for (int i = 0; i < 4; i++) {
            int v = items.get(i);
            if (v < 0 || v > 4) throw new IllegalArgumentException("PSS-4 items must be 0-4");
            sum += (i == 1 || i == 2) ? 4 - v : v;
        }
        return sum;
    }

    /** MSPSS (3 items of the support scale), each 1-7. Result 3-21. */
    public static int socialSupport(List<Integer> items) {
        if (items == null || items.size() != 3) throw new IllegalArgumentException("MSPSS requires 3 items");
        int sum = 0;
        for (int v : items) {
            if (v < 1 || v > 7) throw new IllegalArgumentException("MSPSS items must be 1-7");
            sum += v;
        }
        return sum;
    }
}
