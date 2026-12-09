package com.ssm.app;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class GameEngineInstrumentedTest {
    private Context context;

    @Before public void resetDb() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("ssm.db");
    }

    @Test public void rewardLedgerPreventsDuplicateGrantsAndUnlocksWorldAndShop() {
        SsmGameEngine.GrantResult first = SsmGameEngine.grantReward(
                context, "daily_budget:2026-12-08", "daily_budget", 320, 510, "2026-12-08");
        assertTrue(first.granted());
        assertEquals(1, first.previousLevel());
        assertEquals(2, first.newLevel());

        // Duplicate grant with identical reward_event_id must be ignored idempotently!
        SsmGameEngine.GrantResult dup = SsmGameEngine.grantReward(
                context, "daily_budget:2026-12-08", "daily_budget", 320, 510, "2026-12-08");
        assertFalse(dup.granted());

        SsmGameEngine.PlayerProfile profile = SsmGameEngine.loadProfile(context);
        assertEquals(2, profile.level());
        assertEquals(320, profile.totalXp());
        assertEquals(510, profile.coinBalance());

        // Lv.2 unlocks green_forest, while Lv.4 sakura_hill stays locked
        assertTrue(SsmGameEngine.selectWorld(context, "green_forest"));
        assertFalse(SsmGameEngine.selectWorld(context, "sakura_hill"));
        assertEquals("green_forest", SsmGameEngine.loadProfile(context).selectedWorld());

        // Atomic shop purchase & duplicate buy guard
        assertTrue(SsmGameEngine.purchaseItem(context, "scarf_moss"));
        assertFalse(SsmGameEngine.purchaseItem(context, "scarf_moss"));
        SsmGameEngine.PlayerProfile afterBuy = SsmGameEngine.loadProfile(context);
        assertEquals(10, afterBuy.coinBalance());
        assertTrue(afterBuy.ownedItems().contains("scarf_moss"));
        assertEquals("scarf_moss", afterBuy.equippedScarf());
    }
}
