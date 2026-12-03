package com.poseidon.directxp;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DirectXpHelperTest {

    @BeforeEach
    void resetConfig() {
        DirectXpConfig.xpGainEnabled = true;
        DirectXpConfig.globalXpMultiplier = 1.0D;
        DirectXpConfig.bottleXpMin = 3;
        DirectXpConfig.bottleXpMax = 11;
    }

    @Test
    void scaleXpReturnsZeroWhenXpGainDisabled() {
        DirectXpConfig.xpGainEnabled = false;
        assertEquals(0, DirectXpHelper.scaleXp(100, 2.0D, RandomSource.create(1L)));
    }

    @Test
    void scaleXpReturnsZeroForZeroOrNegativeBaseOrMultiplier() {
        RandomSource rng = RandomSource.create(1L);
        assertEquals(0, DirectXpHelper.scaleXp(0, 1.0D, rng));
        assertEquals(0, DirectXpHelper.scaleXp(-5, 1.0D, rng));
        assertEquals(0, DirectXpHelper.scaleXp(10, 0.0D, rng));

        DirectXpConfig.globalXpMultiplier = 0.0D;
        assertEquals(0, DirectXpHelper.scaleXp(10, 1.0D, rng));
    }

    @Test
    void scaleXpAppliesGlobalAndActivityMultipliers() {
        RandomSource rng = RandomSource.create(1L);
        assertEquals(10, DirectXpHelper.scaleXp(10, 1.0D, rng));

        DirectXpConfig.globalXpMultiplier = 2.0D;
        assertEquals(30, DirectXpHelper.scaleXp(10, 1.5D, rng));
    }

    @Test
    void scaleXpUsesUnbiasedProbabilisticRoundingForFractions() {
        RandomSource rng = RandomSource.create(42L);
        int sum = 0;
        int trials = 1000;
        for (int i = 0; i < trials; i++) {
            sum += DirectXpHelper.scaleXp(1, 0.5D, rng);
        }
        double avg = (double) sum / trials;
        assertTrue(avg >= 0.40D && avg <= 0.60D, "Expected ~0.5 average, got " + avg);
    }

    @Test
    void rollBottleXpRespectsMinAndMax() {
        RandomSource rng = RandomSource.create(123L);
        for (int i = 0; i < 200; i++) {
            int xp = DirectXpHelper.rollBottleXp(rng);
            assertTrue(xp >= 3 && xp <= 11, "Vanilla bottle XP out of range: " + xp);
        }

        DirectXpConfig.bottleXpMin = 10;
        DirectXpConfig.bottleXpMax = 20;
        for (int i = 0; i < 200; i++) {
            int xp = DirectXpHelper.rollBottleXp(rng);
            assertTrue(xp >= 10 && xp <= 20, "Custom bottle XP out of range: " + xp);
        }

        DirectXpConfig.bottleXpMin = 15;
        DirectXpConfig.bottleXpMax = 10;
        assertEquals(15, DirectXpHelper.rollBottleXp(rng));
    }
}
