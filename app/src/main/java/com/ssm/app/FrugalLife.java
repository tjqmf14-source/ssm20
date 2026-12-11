package com.ssm.app;

import android.content.Context;
import java.time.*;

/** Spending changes game modifiers only; never edits ledger transactions or holdings. */
final class FrugalLife {
    record Mood(String title,float attack,float income,int luckPercent){}
    static Mood evaluate(long budget,long today,long baseline,boolean monthOver){
        if(budget<=0||baseline<=0)return new Mood("월 예산을 설정하면 절약 행운이 열려요",1,1,0);
        if(monthOver||today>baseline)return new Mood("과소비 주의 · 전투력/획득 코인 -10%",.90f,.90f,0);
        if(today<=baseline/2)return new Mood("알뜰 생활 · 전투력 +3% · 내일 행운 추첨 20%",1.03f,1,20);
        return new Mood("예산 지키는 중 · 내일 행운 추첨 10%",1.01f,1,10);
    }
    static Mood update(Context c,LedgerSnapshot snapshot,TerrainEngine.BudgetMetrics m,LocalDate today){
        if(!snapshot.month.equals(YearMonth.from(today)))return new Mood("지난달 가계부 보기 · 현재 생활 효과 유지",1,1,0);
        Mood mood=evaluate(m.monthlyBudget(),m.todayExpense(),m.dailyBaseline(),m.monthlyOverBudget());
        c.getSharedPreferences("frugal_life",0).edit().putString("date",today.toString()).putBoolean("over",mood.attack()<1).putFloat("attack",mood.attack()).apply();
        if(snapshot.count>0&&today.getDayOfMonth()>1&&m.monthlyBudget()>0&&m.dailyBaseline()>0){
            LocalDate yesterday=today.minusDays(1);int i=yesterday.getDayOfMonth()-1;
            long spend=snapshot.days[i];int chance=spend<=m.dailyBaseline()/2?20:spend<=m.dailyBaseline()?10:0;
            if(lucky(yesterday,chance)){
                SsmGameEngine.grantReward(c,"frugal_luck:"+yesterday,"frugal_luck",2,5,yesterday.toString());
                mood=new Mood("어제 절약 행운 +5코인 · "+mood.title(),mood.attack(),mood.income(),mood.luckPercent());
            }
        }
        return mood;
    }
    static boolean lucky(LocalDate date,int chance){return new java.util.Random(date.toEpochDay()*7919L^0xA115L).nextInt(100)<chance;}
    static float attack(Context c){if(c==null)return 1;var p=c.getSharedPreferences("frugal_life",0);return LocalDate.now().toString().equals(p.getString("date",""))?p.getFloat("attack",1):1;}
    static int coins(Context c,String type,int amount){
        if(c==null||amount<=0||type==null||type.equals("stock_sell")||type.equals("frugal_luck"))return amount;
        var p=c.getSharedPreferences("frugal_life",0);
        boolean over=LocalDate.now().toString().equals(p.getString("date",""))&&p.getBoolean("over",false);
        return over?Math.max(1,Math.round(amount*.9f)):amount;
    }
}
