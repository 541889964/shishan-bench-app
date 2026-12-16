package com.shishan.bench;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本机存档：每关次数、通关状态、每一轮记录、设置。 */
public final class Store {

    public static final int MAX_ATTEMPTS = 5;

    public static class Rec {
        public long ts;
        public int level;
        public int round;
        public String player = "";
        public boolean pass;
        public int ok;
        public int total;
        public String detail = "";

        public String toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("ts", ts);
                o.put("level", level);
                o.put("round", round);
                o.put("player", player);
                o.put("pass", pass);
                o.put("ok", ok);
                o.put("total", total);
                o.put("detail", detail);
            } catch (Exception ignored) {
            }
            return o.toString();
        }

        public static Rec fromJson(String s) {
            Rec r = new Rec();
            try {
                JSONObject o = new JSONObject(s);
                r.ts = o.optLong("ts");
                r.level = o.optInt("level");
                r.round = o.optInt("round");
                r.player = o.optString("player");
                r.pass = o.optBoolean("pass");
                r.ok = o.optInt("ok");
                r.total = o.optInt("total");
                r.detail = o.optString("detail");
            } catch (Exception ignored) {
            }
            return r;
        }
    }

    private static Store I;
    private final SharedPreferences sp;

    private Store(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("bench", Context.MODE_PRIVATE);
    }

    public static synchronized Store get(Context c) {
        if (I == null) {
            I = new Store(c);
        }
        return I;
    }

    // ---------------- 设置 ----------------
    public String s(String k, String def) {
        return sp.getString(k, def);
    }

    public void put(String k, String v) {
        sp.edit().putString(k, v).apply();
    }

    public int i(String k, int def) {
        return sp.getInt(k, def);
    }

    public void putI(String k, int v) {
        sp.edit().putInt(k, v).apply();
    }

    public String ghOwner() { return s("gh_owner", ""); }
    public String ghRepo() { return s("gh_repo", "shishan-bench-runs"); }
    public String ghBranch() { return s("gh_branch", "main"); }
    public String ghToken() { return s("gh_token", ""); }

    public String aiBase() { return s("ai_base", ""); }
    public String aiKey() { return s("ai_key", ""); }
    public String aiModel() { return s("ai_model", "gpt-4o-mini"); }

    public String player() { return s("player", "我"); }

    // ---------------- 关卡状态 ----------------
    public int used(int lv) {
        return sp.getInt("used_" + lv, 0);
    }

    public int remain(int lv) {
        return Math.max(0, MAX_ATTEMPTS - used(lv));
    }

    public void consume(int lv) {
        sp.edit().putInt("used_" + lv, used(lv) + 1).apply();
    }

    public boolean passed(int lv) {
        return sp.getBoolean("pass_" + lv, false);
    }

    public void setPassed(int lv, boolean b) {
        sp.edit().putBoolean("pass_" + lv, b).apply();
    }

    public int passedCount() {
        int n = 0;
        for (int l = 1; l <= Levels.COUNT; l++) {
            if (passed(l)) n++;
        }
        return n;
    }

    public int totalJudged() {
        int n = 0;
        for (int l = 1; l <= Levels.COUNT; l++) {
            n += used(l);
        }
        return n;
    }

    public int roundOf(int lv) {
        return used(lv) + 1;
    }

    // ---------------- 记录 ----------------
    public void addRec(Rec r) {
        List<Rec> all = records();
        all.add(0, r);
        JSONArray arr = new JSONArray();
        for (Rec x : all) {
            if (x != null) arr.put(x.toJson());
        }
        sp.edit().putString("records", arr.toString()).apply();
    }

    public List<Rec> records() {
        List<Rec> out = new ArrayList<Rec>();
        try {
            JSONArray arr = new JSONArray(sp.getString("records", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                out.add(Rec.fromJson(arr.getString(i)));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public List<Rec> recordsOf(int lv) {
        List<Rec> out = new ArrayList<Rec>();
        for (Rec r : records()) {
            if (r.level == lv) out.add(r);
        }
        return out;
    }

    public Rec lastRec(int lv) {
        for (Rec r : records()) {
            if (r.level == lv) return r;
        }
        return null;
    }

    public void clearRecords() {
        sp.edit().remove("records").apply();
    }

    public void resetLevel(int lv) {
        sp.edit().putInt("used_" + lv, 0).putBoolean("pass_" + lv, false).apply();
    }

    /** 新开一轮：清空所有次数和通关状态，历史记录保留。 */
    public void newSession() {
        SharedPreferences.Editor e = sp.edit();
        for (int l = 1; l <= Levels.COUNT; l++) {
            e.putInt("used_" + l, 0);
            e.putBoolean("pass_" + l, false);
        }
        e.apply();
    }
}
