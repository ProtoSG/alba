package pe.edu.unmsm.tamizaje.profile;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileScoringTest {
    @Test
    void pss4ReversesItems2And3() {
        assertEquals(0, ProfileScoring.pss4(List.of(0, 4, 4, 0)));
        assertEquals(16, ProfileScoring.pss4(List.of(4, 0, 0, 4)));
        assertEquals(8, ProfileScoring.pss4(List.of(2, 2, 2, 2)));
        // item 2 = 1 -> 3, item 3 = 3 -> 1
        assertEquals(1 + 3 + 1 + 2, ProfileScoring.pss4(List.of(1, 1, 3, 2)));
    }

    @Test
    void pss4RejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> ProfileScoring.pss4(List.of(1, 2, 3)));
        assertThrows(IllegalArgumentException.class, () -> ProfileScoring.pss4(List.of(1, 2, 3, 5)));
    }

    @Test
    void mspssIsTheSumOfThreeItems() {
        assertEquals(3, ProfileScoring.socialSupport(List.of(1, 1, 1)));
        assertEquals(21, ProfileScoring.socialSupport(List.of(7, 7, 7)));
        assertEquals(12, ProfileScoring.socialSupport(List.of(3, 4, 5)));
        assertThrows(IllegalArgumentException.class, () -> ProfileScoring.socialSupport(List.of(0, 4, 5)));
        assertThrows(IllegalArgumentException.class, () -> ProfileScoring.socialSupport(List.of(8, 4, 5)));
    }
}
