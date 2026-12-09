package com.ssm.app;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class IdleTycoonAndMythicTest {
    @Test public void mythicFourAndRaritiesAreValid() {
        assertEquals(4, AnimalCatalog.LEGENDARY_FOUR.size());
        assertEquals(205, AnimalCatalog.allWithLegends().size());

        Set<String> allIds = new HashSet<>();
        Set<AnimalCatalog.Rarity> rarities = new HashSet<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            assertTrue("중복 ID: " + sp.id(), allIds.add(sp.id()));
            rarities.add(sp.rarity());
        }
        assertEquals(205, allIds.size());
        assertEquals(5, rarities.size());
        for (AnimalCatalog.Species m : AnimalCatalog.LEGENDARY_FOUR) {
            assertEquals(AnimalCatalog.Rarity.MYTHIC, m.rarity());
            assertTrue(m.isMythic());
            assertTrue(!AnimalCatalog.mythicGuardianHint(m).isEmpty());
        }
    }

    @Test public void adventureDexZonesAndWondersAreExpandedAndUnique() {
        Set<String> ids = new HashSet<>();
        int zones = 0;
        int wonders = 0;
        for (AdventureDex.Entry e : AdventureDex.CATALOG) {
            assertTrue("중복 도감 키: " + e.id(), ids.add(e.id()));
            if ("구역".equals(e.group())) zones++;
            if ("현상".equals(e.group())) wonders++;
        }
        assertTrue("탐험 구역 16종 이상이어야 함: " + zones, zones >= 16);
        assertTrue("희귀 현상 24종 이상이어야 함: " + wonders, wonders >= 24);
    }

    @Test public void idleSavingMultiplierAndUpgradeCostsScaleProperly() {
        float zero = IdleTycoonEngine.computeSavingMultiplier(0L, 100_000L, 500_000L);
        float underHalf = IdleTycoonEngine.computeSavingMultiplier(5_000L, 200_000L, 500_000L);
        float within = IdleTycoonEngine.computeSavingMultiplier(5_000L, 400_000L, 500_000L);
        float over = IdleTycoonEngine.computeSavingMultiplier(5_000L, 600_000L, 500_000L);
        assertTrue(zero > underHalf && underHalf > within && within > over);
        assertEquals(5, IdleTycoonEngine.FACILITIES.size());
        for (IdleTycoonEngine.FacilityDef def : IdleTycoonEngine.FACILITIES) {
            int c1 = IdleTycoonEngine.upgradeCostForFacility(def, 1);
            int c2 = IdleTycoonEngine.upgradeCostForFacility(def, 2);
            assertTrue(c2 > c1);
        }
    }

    @Test public void rarityWeightedAnimalSpawnMakesUniqueVeryRare() {
        java.util.Random rng = new java.util.Random(77L);
        int uniqueCount = 0;
        int total = 600;
        String[] recent = new String[4];
        // World 8 (구름 위 정상) has multiple UNIQUE animals alongside COMMON/RARE/EPIC
        for (int i = 0; i < total; i++) {
            AnimalCatalog.Species sp = AnimalCatalog.pickForWorld(8, recent, rng);
            assertEquals(8, sp.worldIndex());
            if (sp.rarity() == AnimalCatalog.Rarity.UNIQUE) uniqueCount++;
            recent[i % 4] = sp.id();
        }
        assertTrue("유니크 동물은 매우 드물게 출현해야 함: " + uniqueCount + "/" + total,
                uniqueCount > 0 && uniqueCount < 140);
        assertTrue(SsmGameEngine.levelIdleMultiplier(999) > SsmGameEngine.levelIdleMultiplier(1));
    }

    @Test public void defenseRolesWavesAndSecretBranchingEvolutionsAreValid() {
        Set<IdleDefenseEngine.CombatRole> seenRoles = new HashSet<>();
        for (AnimalCatalog.Species sp : AnimalCatalog.allWithLegends()) {
            IdleDefenseEngine.CombatRole role = IdleDefenseEngine.roleOf(sp);
            seenRoles.add(role);
            assertTrue(!IdleDefenseEngine.skillNameOf(sp).isEmpty());
        }
        assertEquals(4, seenRoles.size());
        assertEquals(IdleDefenseEngine.CombatRole.TANK, IdleDefenseEngine.roleOf(AnimalCatalog.findById("BLACK_TORTOISE")));
        assertEquals(IdleDefenseEngine.CombatRole.MELEE, IdleDefenseEngine.roleOf(AnimalCatalog.findById("WHITE_TIGER_GOD")));
        assertEquals(IdleDefenseEngine.CombatRole.RANGED, IdleDefenseEngine.roleOf(AnimalCatalog.findById("VERMILION_BIRD")));
        assertEquals(IdleDefenseEngine.CombatRole.SUPPORT, IdleDefenseEngine.roleOf(AnimalCatalog.findById("AZURE_DRAGON")));

        // Stat upgrade costs scale smoothly up to Lv.999 with zero overflow
        int c1 = IdleDefenseEngine.statUpgradeCost(IdleDefenseEngine.STAT_ATK, 1);
        int c50 = IdleDefenseEngine.statUpgradeCost(IdleDefenseEngine.STAT_ATK, 50);
        int c999 = IdleDefenseEngine.statUpgradeCost(IdleDefenseEngine.STAT_ATK, 999);
        assertTrue(c1 > 0 && c50 > c1 && c999 > c50);

        // Wave boss HP strictly much larger than normal enemies (hard stage boss balance)
        int normHp = IdleDefenseEngine.monsterMaxHp(0, 5, 0, false);
        int bossHp = IdleDefenseEngine.monsterMaxHp(0, 10, 0, true);
        assertTrue("Stage boss should be genuinely hard: boss=" + bossHp + " vs norm=" + normHp,
                bossHp > normHp * 7);

        // 10 unique stage bosses (1 per stage, including both ground and aerial bosses)
        assertEquals(10, IdleDefenseEngine.STAGE_BOSSES.size());
        int aerialBosses = 0;
        for (int i = 0; i < 10; i++) {
            IdleDefenseEngine.StageBossDef b = IdleDefenseEngine.stageBossFor(i);
            assertEquals(i, b.worldIndex());
            assertTrue(!b.name().isEmpty());
            if (b.aerial()) aerialBosses++;
        }
        assertTrue(aerialBosses >= 3);

        // Companion squad cap: Lv.1~99 = 1 slot, Lv.100+ = 2 slots
        assertEquals(2, IdleDefenseEngine.SQUAD_SIZE);
        assertEquals(1, IdleDefenseEngine.unlockedSquadSlots(1));
        assertEquals(1, IdleDefenseEngine.unlockedSquadSlots(99));
        assertEquals(2, IdleDefenseEngine.unlockedSquadSlots(100));
        assertEquals(2, IdleDefenseEngine.unlockedSquadSlots(999));

        // Strict ground vs air targeting: ONLY flying animals can attack aerial enemies!
        AnimalCatalog.Species bird = AnimalCatalog.findById("VERMILION_BIRD");
        AnimalCatalog.Species tank = AnimalCatalog.findById("BLACK_TORTOISE");
        AnimalCatalog.Species melee = AnimalCatalog.findById("WHITE_TIGER_GOD");
        AnimalCatalog.Species groundSupport = AnimalCatalog.findById("BUNNY");
        assertTrue(bird.isFlyer());
        assertTrue("Cat leader attacks ground only",
                IdleDefenseEngine.canAttackTarget(null, false) && !IdleDefenseEngine.canAttackTarget(null, true));
        assertTrue("Birds MUST attack aerial targets", IdleDefenseEngine.canAttackTarget(bird, true));
        assertTrue("Birds MUST NOT attack ground targets", !IdleDefenseEngine.canAttackTarget(bird, false));
        assertTrue("Tanks attack ground only",
                IdleDefenseEngine.canAttackTarget(tank, false) && !IdleDefenseEngine.canAttackTarget(tank, true));
        assertTrue("Melee attacks ground only",
                IdleDefenseEngine.canAttackTarget(melee, false) && !IdleDefenseEngine.canAttackTarget(melee, true));
        assertTrue("Ground support attacks ground only (no anti-air!)",
                IdleDefenseEngine.canAttackTarget(groundSupport, false) && !IdleDefenseEngine.canAttackTarget(groundSupport, true));
        assertTrue("Distinct physical attack ranges: Tank < Melee < Support < Flyer",
                IdleDefenseEngine.attackRangeDp(tank) < IdleDefenseEngine.attackRangeDp(melee)
                        && IdleDefenseEngine.attackRangeDp(melee) < IdleDefenseEngine.attackRangeDp(groundSupport)
                        && IdleDefenseEngine.attackRangeDp(groundSupport) < IdleDefenseEngine.attackRangeDp(bird));

        // RPG equipment stats & enemy counterattack scaling
        assertTrue(IdleDefenseEngine.itemStats("hat_crown").maxHp() > 0);
        assertTrue(IdleDefenseEngine.itemStats("scarf_cape").def() > 0);
        assertTrue(IdleDefenseEngine.itemStats("pack_wings").atk() > 0);
        assertTrue(IdleDefenseEngine.enemyAttackDamage(0, 10, 0, true)
                > IdleDefenseEngine.enemyAttackDamage(0, 1, 0, false));

        // Animal traits (6 types including rare ALPHA) + Camp RPG potion/dummy constants
        assertEquals(6, IdleDefenseEngine.AnimalTrait.values().length);
        assertTrue(IdleDefenseEngine.AnimalTrait.ALPHA.atkMult > IdleDefenseEngine.AnimalTrait.BRAVE.atkMult);
        assertTrue(IdleDefenseEngine.traitOf(null, "SHIBA") != null);
        assertEquals(10, IdleDefenseEngine.MAX_POTIONS);
        assertEquals(120, IdleDefenseEngine.POTION_BREW_COST);
        assertEquals(24, IdleDefenseEngine.TRAIN_MAX_SHARDS);
        // Custom 3-hit cat combo attack poses exist
        assertTrue(PixelCatSprites.Pose.ATTACK_WINDUP != null
                && PixelCatSprites.Pose.ATTACK_SWIPE != null
                && PixelCatSprites.Pose.ATTACK_SLAM != null);

        // 3 secret evolution tiers, each with 2 branching silhouettes
        assertEquals(2, IdleDefenseEngine.evolutionChoices(1).size());
        assertEquals(2, IdleDefenseEngine.evolutionChoices(2).size());
        assertEquals(2, IdleDefenseEngine.evolutionChoices(3).size());
        assertEquals(0, IdleDefenseEngine.pendingEvolutionTier(null, 1));
        assertEquals(1, IdleDefenseEngine.pendingEvolutionTier(null, 5));
        assertEquals(1, IdleDefenseEngine.pendingEvolutionTier(null, 15));
    }
}
