package com.ssm.app;
import org.junit.Test;
import java.util.Random;
import java.time.LocalDate;
import static org.junit.Assert.*;
public class BalancePatchTest {
 @Test public void recoveryStopsAtHalfHealthAndNeverRunsBackwards() {
  assertEquals(0, MountainSceneView.recoveryHp(101, 10f));
  assertEquals(25, MountainSceneView.recoveryHp(100, 5f));
  assertEquals(50, MountainSceneView.recoveryHp(100, 0f));
  int previous=0;
  for(int i=100;i>=0;i--) { int hp=MountainSceneView.recoveryHp(100,i/10f); assertTrue(hp>=previous && hp<=50); previous=hp; }
 }
 @Test public void ordinaryMarketMovesStayWithinOneToFivePercent() {
  Random rng=new Random(42);
  for(int i=0;i<10000;i++) { float m=DopamineEngine.stockRoll(rng).mult(); assertTrue((m>=0.95f && m<=0.99f)||(m>=1.01f && m<=1.05f)); }
 }
 @Test public void jackpotMovesAreCappedAtFiftyPercent() {
  assertEquals(1.5f,DopamineEngine.stockRoll(new Random(){@Override public int nextInt(int bound){assertEquals(8145060,bound);return 0;}}).mult(),0f);
  assertEquals(0.5f,DopamineEngine.stockRoll(new Random(){@Override public int nextInt(int bound){return 1;}}).mult(),0f);
 }
 @Test public void monsterDifficultyGrowsAcrossStagesWavesAndLoops() {
  for(int stage=0;stage<9;stage++) for(int wave=1;wave<10;wave++) {
   assertTrue(IdleDefenseEngine.monsterMaxHp(stage+1,wave,0,false)>IdleDefenseEngine.monsterMaxHp(stage,wave,0,false));
   assertTrue(IdleDefenseEngine.monsterMaxHp(stage,wave,1,false)>IdleDefenseEngine.monsterMaxHp(stage,wave,0,false));
   assertTrue(IdleDefenseEngine.enemyAttackDamage(stage,wave+1,0,false)>=IdleDefenseEngine.enemyAttackDamage(stage,wave,0,false));
  }
 }
}
