package com.ssm.app;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class MonsterOverhaulInstrumentedTest {
    private Context context;

    @Before public void resetQaOnly() {
        context = ApplicationProvider.getApplicationContext();
        assertEquals("com.ssm.app.momentsqa", context.getPackageName());
        context.deleteDatabase("ssm.db");
        for (String prefs : List.of("idle_defense_state", "adventure_dex", "addictive_game_state", "world_adventure_state")) {
            context.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit().clear().commit();
        }
    }

    @Test public void earlierStagesCannotGrantOrSummonLumia() {
        assertFalse(IdleDefenseEngine.unlockLegendaryHealer(context, 0));
        assertFalse(IdleDefenseEngine.unlockLegendaryHealer(context, 1));
        assertFalse(AdventureDex.discoveredIds(context).contains("ani_LUNAR_KIRIN"));
        java.util.Random random = new java.util.Random(12);
        for (int i=0;i<100;i++) assertFalse(LegendaryHealer.isHealer(GachaEngine.pickSpeciesForRarity(AnimalCatalog.Rarity.MYTHIC, random, context)));
        assertTrue(IdleDefenseEngine.unlockLegendaryHealer(context, 2));
        assertFalse(IdleDefenseEngine.unlockLegendaryHealer(context, 0));
        assertTrue(AdventureDex.discoveredIds(context).contains("ani_LUNAR_KIRIN"));
        boolean found=false;
        for (int i=0;i<100;i++) found |= LegendaryHealer.isHealer(GachaEngine.pickSpeciesForRarity(AnimalCatalog.Rarity.MYTHIC, random, context));
        assertTrue(found);
    }

    @Test public void thirdStageMinibossUnlocksHealerExactlyOnce() {
        onMain(() -> {
            String world = SsmGameEngine.WORLDS.get(2).id();
            context.getSharedPreferences("idle_defense_state", Context.MODE_PRIVATE).edit().putInt("wave_" + world, 5).commit();
            MountainSceneView view = battleView();
            set(view, "world", SsmGameEngine.WORLDS.get(2));
            var spawn = MountainSceneView.class.getDeclaredMethod("spawnDefenseEnemy", int.class, int.class, int.class, boolean.class);
            spawn.setAccessible(true); spawn.invoke(view, 2, 5, 0, false);
            Object enemy = ((Object[]) get(view, "defEnemies"))[0];
            assertTrue((boolean) get(enemy, "midBoss")); assertFalse((boolean) get(enemy, "boss"));
            assertEquals(1, get(view, "defWaveTarget"));
            int hp = (int) get(enemy, "hp");
            assertEquals(IdleDefenseEngine.monsterMaxHp(2, 5, 0, false) * 3, hp);
            var hit = MountainSceneView.class.getDeclaredMethod("applyDamageToEnemy", enemy.getClass(), int.class, boolean.class, float.class, int.class);
            hit.setAccessible(true); hit.invoke(view, enemy, hp, false, 0f, 2);
            assertEquals(6, get(view, "defWave")); assertEquals(4, get(view, "defWaveTarget"));
            assertEquals(0, IdleDefenseEngine.highestClearedStage(context));
            assertTrue(AdventureDex.discoveredIds(context).contains("ani_LUNAR_KIRIN"));
            assertEquals("LUNAR_KIRIN", IdleDefenseEngine.squadIds(context).get(0));
            int coins = SsmGameEngine.loadProfile(context).coinBalance();
            assertFalse(IdleDefenseEngine.unlockLegendaryHealer(context, 2));
            assertEquals(coins, SsmGameEngine.loadProfile(context).coinBalance());
        });
    }

    @Test public void healingWorksWithoutEnemiesAndCooldownSurvivesUnequip() {
        onMain(() -> {
            IdleDefenseEngine.unlockLegendaryHealer(context, 2);
            MountainSceneView view = battleView();
            var snapshot = (IdleDefenseEngine.CombatSnapshot) get(view, "combatSnap");
            var squad = snapshot.squad();
            assertTrue(squad.stream().anyMatch(m -> LegendaryHealer.isHealer(m.species())));
            var heal = MountainSceneView.class.getDeclaredMethod("stepLegendaryHealing", float.class, List.class);
            heal.setAccessible(true);
            set(view, "catCurrentHp", 20);
            heal.invoke(view, .01f, squad);
            int after = (int) get(view, "catCurrentHp"); assertTrue(after > 20);
            heal.invoke(view, .1f, List.of()); // unequipped for one frame
            heal.invoke(view, .1f, squad);
            assertEquals(after, get(view, "catCurrentHp"));
            heal.invoke(view, 8f, squad);
            assertTrue((int) get(view, "catCurrentHp") > after);
            set(view, "catCurrentHp", 0); set(view, "legendaryHealTimer", 0f);
            heal.invoke(view, 9f, squad); assertEquals(0, get(view, "catCurrentHp"));
            for (Object enemy : (Object[]) get(view, "defEnemies")) assertFalse((boolean) get(enemy, "active"));
        });
    }

    @Test public void healerRescueDoesNotReplaceAnOccupiedCompanion() {
        AdventureDex.recordDiscovery(context, "ani_FOX");
        IdleDefenseEngine.setSquadSlot(context, 0, "FOX");
        WorldAdventureEngine.setSelectedPartner(context, "FOX");
        assertTrue(IdleDefenseEngine.unlockLegendaryHealer(context, 2));
        assertEquals("FOX", IdleDefenseEngine.squadIds(context).get(0));
        assertEquals("FOX", WorldAdventureEngine.selectedPartner(context).id());
        assertTrue(AdventureDex.discoveredIds(context).contains("ani_LUNAR_KIRIN"));
    }

    @Test public void spritesAndBestiaryRenderOnRealAndroidCanvas() throws Exception {
        onMain(() -> {
            for (int stage = 0; stage < 10; stage++) for (int frame = 0; frame < 4; frame++) {
                for (int variant = 0; variant < 3; variant++) assertEquals(32, MonsterSprites.mob(stage, variant, frame).getWidth());
                assertEquals(48, MonsterSprites.midBoss(stage, frame).getWidth());
                assertEquals(64, MonsterSprites.boss(stage, frame).getWidth());
            }
            for (int frame = 0; frame < 4; frame++) assertEquals(112, MonsterSprites.raidDragon(frame).getWidth());
            var healer = AnimalCatalog.sprite(AnimalCatalog.findById("LUNAR_KIRIN"), 0);
            assertTrue(healer.getWidth() >= 24);
            // Exercise the production Canvas scene at the new largest sprite sizes.
            IdleDefenseEngine.unlockLegendaryHealer(context, 2);
            MountainSceneView scene = new MountainSceneView(context);
            var today = java.time.LocalDate.now();
            var terrain = TerrainEngine.build(java.time.YearMonth.from(today), new long[31], 500_000, 0, today);
            scene.bind(terrain, SsmGameEngine.WORLDS.get(9), SsmGameEngine.loadProfile(context), false, false, false, null);
            scene.layout(0, 0, 1440, 2500);
            var spawn = MountainSceneView.class.getDeclaredMethod("spawnDefenseEnemy", int.class, int.class, int.class, boolean.class);
            spawn.setAccessible(true); spawn.invoke(scene, 9, 10, 0, true);
            Object enemy = ((Object[]) get(scene, "defEnemies"))[0];
            float density = context.getResources().getDisplayMetrics().density;
            set(enemy, "worldX", (float) get(scene, "scrollWorldPx") + 90f * density);
            set(scene, "catCurrentHp", 30);
            var heal = MountainSceneView.class.getDeclaredMethod("stepLegendaryHealing", float.class, List.class);
            heal.setAccessible(true);
            heal.invoke(scene, .01f, ((IdleDefenseEngine.CombatSnapshot) get(scene, "combatSnap")).squad());
            var battle = android.graphics.Bitmap.createBitmap(1440, 2500, android.graphics.Bitmap.Config.ARGB_8888);
            scene.draw(new android.graphics.Canvas(battle));
            save(battle, "monster-battle-scene.png");
            scene.startRaidBossNow();
            var raid = android.graphics.Bitmap.createBitmap(1440, 2500, android.graphics.Bitmap.Config.ARGB_8888);
            scene.draw(new android.graphics.Canvas(raid));
            save(raid, "monster-raid-scene.png");
            scene.pauseScene();
        });
        try (var scenario = androidx.test.core.app.ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try { MonsterBestiaryDialog.show(activity, (LedgerUi) get(activity, "ui"), (PrivateDialogs) get(activity, "privateDialogs")); }
                catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            });
            android.os.SystemClock.sleep(550);
            var bitmap = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
            assertNotNull(bitmap);
            try (var out = new java.io.FileOutputStream(new java.io.File(context.getExternalFilesDir(null), "monster-bestiary.png"))) {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            }
            bitmap.recycle();
        }
    }

    private MountainSceneView battleView() throws ReflectiveOperationException {
        MountainSceneView view = new MountainSceneView(context);
        set(view, "world", SsmGameEngine.WORLDS.get(0));
        set(view, "profile", SsmGameEngine.loadProfile(context)); view.refreshCombatState();
        return view;
    }
    private void save(android.graphics.Bitmap bitmap, String filename) {
        try (var out = new java.io.FileOutputStream(new java.io.File(context.getExternalFilesDir(null), filename))) {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
        } catch (java.io.IOException e) { throw new AssertionError(e); }
        finally { bitmap.recycle(); }
    }
    private interface Checked { void run() throws ReflectiveOperationException; }
    private static void onMain(Checked task) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            try { task.run(); } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        });
    }
    private static Object get(Object object, String name) throws ReflectiveOperationException {
        var f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object);
    }
    private static void set(Object object, String name, Object value) throws ReflectiveOperationException {
        var f = object.getClass().getDeclaredField(name); f.setAccessible(true); f.set(object, value);
    }
}
