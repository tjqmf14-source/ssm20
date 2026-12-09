package com.ssm.app;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class RelicCircuitEngineTest {
    @Test public void starterCircuitRequiresCriticalAndLightningKillForShade() {
        var r = new RelicCircuitEngine.Run(List.of("acorn_core", "storm_coil", "echo_bell"), true);
        assertEquals(RelicCircuitEngine.Event.ACORN, r.next(false).event());
        assertEquals(RelicCircuitEngine.Event.LIGHTNING, r.next(false).event());
        assertNull(r.next(false));
        var kill = new RelicCircuitEngine.Run(List.of("acorn_core", "storm_coil", "echo_bell"), true);
        kill.next(false); kill.next(false);
        assertEquals(RelicCircuitEngine.Event.SHADE, kill.next(true).event());
        assertNull(kill.next(true));
        assertNull(new RelicCircuitEngine.Run(List.of("acorn_core"), false).next(false));
    }

    @Test public void slotOrderChangesTheChainAndInvalidInputsCannotLoop() {
        var reversed = new RelicCircuitEngine.Run(List.of("storm_coil", "acorn_core", "echo_bell"), true);
        assertEquals(RelicCircuitEngine.Event.ACORN, reversed.next(false).event());
        assertNull(reversed.next(true));
        var malformed = new RelicCircuitEngine.Run(java.util.Arrays.asList(null, "unknown", "acorn_core", "acorn_core", "storm_coil"), true);
        int effects = 0;
        while (malformed.next(true) != null && effects < 20) effects++;
        assertTrue(effects <= 3);
        assertNull(new RelicCircuitEngine.Run(null, true).next(true));
    }

    @Test public void alternativeCircuitCanConvertAcornsIntoFlameAndHealing() {
        var r = new RelicCircuitEngine.Run(List.of("acorn_core", "ember_charm", "life_leaf"), true);
        assertEquals(RelicCircuitEngine.Event.ACORN, r.next(false).event());
        assertEquals(RelicCircuitEngine.Event.FLAME, r.next(false).event());
        assertEquals(RelicCircuitEngine.Event.HEAL, r.next(false).event());
        assertNull(r.next(true));
    }

    @Test public void expandedNineRelicsSupportResonancePassiveStatsAndLevels() {
        assertEquals(9, RelicCircuitEngine.CATALOG.size());
        var res = RelicCircuitEngine.evaluateCircuit(
                List.of("claw_sigil", "frost_amulet", "star_compass"),
                java.util.Map.of("claw_sigil", 3, "frost_amulet", 2, "star_compass", 5));
        assertEquals(3, res.linkedSteps());
        assertEquals(1.12f, res.powerMult(), 0.001f);
        assertEquals(1.25f, res.cooldownSec(), 0.001f);
        assertEquals(2.1f, res.totalAtk(), 0.001f);
        assertEquals(1.0f, res.totalDef(), 0.001f);
        assertEquals(9.0f, res.totalHp(), 0.001f);

        // claw_sigil triggers even on non-critical normal hits!
        var normalRun = new RelicCircuitEngine.Run(List.of("claw_sigil", "frost_amulet", "star_compass"), false);
        assertEquals(RelicCircuitEngine.Event.ACORN, normalRun.next(false).event());
        assertEquals(RelicCircuitEngine.Event.FROST, normalRun.next(false).event());
        assertEquals(RelicCircuitEngine.Event.STAR, normalRun.next(false).event());
    }
}
