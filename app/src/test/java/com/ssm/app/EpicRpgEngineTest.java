package com.ssm.app;

import org.junit.Test;

import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EpicRpgEngineTest {
    @Test public void starProgressionUsesShardsAndKeepsEarlyGrowthSmall() {
        int[] costs = {5, 10, 20, 40, 80};
        float[] powers = {1f, 1.03f, 1.08f, 1.2f, 2f, 4f};
        for (int star = 1; star <= 6; star++) {
            assertEquals(star == 6 ? 0 : costs[star - 1], IdleDefenseEngine.shardsNeededForNextStar(star));
            assertEquals(0, IdleDefenseEngine.coinsNeededForNextStar(star));
            assertEquals(powers[star - 1], IdleDefenseEngine.starMultiplier(star), 0.001f);
        }
        assertEquals(4f, IdleDefenseEngine.starMultiplier(99), 0.001f);
    }

    @Test public void weaponsAndCosmeticSkinsAreUniqueAndScaleProperly() {
        assertEquals(8, EpicRpgEngine.WEAPONS.size());
        Set<String> wIds = new HashSet<>();
        float prevAtk = 0;
        for (EpicRpgEngine.WeaponDef w : EpicRpgEngine.WEAPONS) {
            assertTrue(wIds.add(w.id()));
            float atk0 = EpicRpgEngine.computeWeaponAttack(w, 0);
            float atk15 = EpicRpgEngine.computeWeaponAttack(w, 15);
            assertTrue(atk0 > prevAtk);
            assertEquals(Math.round(w.baseAtk() * 1.53f * 10f) / 10f, atk15, 0.001f);
            prevAtk = atk0;
        }
        assertEquals(EpicRpgEngine.AuraTier.NONE, EpicRpgEngine.auraTierForLevel(4));
        assertEquals(EpicRpgEngine.AuraTier.SILVER, EpicRpgEngine.auraTierForLevel(5));
        assertEquals(EpicRpgEngine.AuraTier.GOLD, EpicRpgEngine.auraTierForLevel(8));
        assertEquals(EpicRpgEngine.AuraTier.MYTHIC, EpicRpgEngine.auraTierForLevel(12));

        assertEquals(20, DopamineEngine.COSMETIC_SKINS.size());
        Set<String> sIds = new HashSet<>();
        for (DopamineEngine.CosmeticSkinDef cs : DopamineEngine.COSMETIC_SKINS) {
            assertTrue(sIds.add(cs.id()));
        }
    }

    @Test public void infiniteTowerAndBossRushAndHiddenBossWorkDeterministically() {
        assertTrue(EpicRpgEngine.towerFloorRequiredPower(100) > EpicRpgEngine.towerFloorRequiredPower(1));
        List<EpicRpgEngine.TowerSkill> draft = EpicRpgEngine.rollThreeSkillChoices(new Random(7L));
        assertEquals(3, draft.size());
        float basePow = EpicRpgEngine.computeTowerEffectivePower(50f, 120, List.of());
        float buffPow = EpicRpgEngine.computeTowerEffectivePower(50f, 120, draft);
        assertTrue(buffPow > basePow);

        assertEquals(1.0f, EpicRpgEngine.bossRushComboMultiplier(0), 0.01f);
        assertEquals(1.35f, EpicRpgEngine.bossRushComboMultiplier(4), 0.01f);
        assertEquals(1.8f, EpicRpgEngine.bossRushComboMultiplier(7), 0.01f);
        assertEquals(2.5f, EpicRpgEngine.bossRushComboMultiplier(12), 0.01f);

        assertEquals("midnight_delivery", EpicRpgEngine.activeHiddenBoss(LocalTime.of(23, 30), 0).id());
        assertEquals("ascetic_dragon", EpicRpgEngine.activeHiddenBoss(LocalTime.of(14, 0), 3).id());
        assertEquals("storm_tycoon", EpicRpgEngine.activeHiddenBoss(LocalTime.of(14, 0), 0).id());
    }
}
