package com.shishan.bench;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {

    private Store st;
    private FrameLayout container;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        st = Store.get(this);
        container = new FrameLayout(this);
        container.setBackgroundColor(Ui.BG);
        setContentView(container);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (container != null) build();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void build() {
        container.removeAllViews();

        // 顶部氛围光
        Glow glow = new Glow(this, 0x556EE7F9);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        container.addView(glow, glp);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(30), dp(16), dp(28));
        sv.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(sv);

        // ---------- 标题 ----------
        TextView title = Ui.tv(this, "屎山考场", 32, Ui.TEXT, true);
        title.getPaint().setShader(new LinearGradient(0, 0, dp(220), dp(40),
                new int[]{0xFFEAF6FF, Ui.CYAN, Ui.VIOLET}, null, Shader.TileMode.CLAMP));
        root.addView(title);

        TextView sub = Ui.tv(this, "AI Debug Benchmark · 13 关 · 每关 5 次机会", 12, Ui.SUB, false);
        sub.setPadding(0, dp(6), 0, 0);
        root.addView(sub);

        root.addView(Ui.spacer(this, dp(18)));

        // ---------- 统计 ----------
        LinearLayout stats = Ui.row(this);
        stats.addView(statCard(String.valueOf(st.passedCount()) + "/" + Levels.COUNT, "通关", Ui.CYAN), weight());
        stats.addView(statCard(String.valueOf(st.totalJudged()), "判题次数", Ui.VIOLET), weight());
        stats.addView(statCard(st.player(), "当前选手", Ui.GREEN), weight());
        root.addView(stats);

        root.addView(Ui.spacer(this, dp(22)));

        // ---------- 关卡 ----------
        LinearLayout sec = Ui.row(this);
        TextView st1 = Ui.tv(this, "选择关卡", 16, Ui.TEXT, true);
        sec.addView(st1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hint = Ui.tv(this, "难度递增", 11, Ui.SUB, false);
        sec.addView(hint);
        root.addView(sec);

        root.addView(Ui.spacer(this, dp(12)));

        for (int i = 0; i < Levels.COUNT; i += 2) {
            LinearLayout row = Ui.row(this);
            row.addView(levelCard(i + 1), levelWeight(i));
            if (i + 1 < Levels.COUNT) {
                View gap = new View(this);
                gap.setLayoutParams(new LinearLayout.LayoutParams(dp(10), 1));
                row.addView(gap);
                row.addView(levelCard(i + 2), levelWeight(i + 1));
            } else {
                View pad = new View(this);
                pad.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                row.addView(pad);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = dp(10);
            root.addView(row, rp);
        }

        root.addView(Ui.spacer(this, dp(16)));

        // ---------- 底部 ----------
        LinearLayout foot = Ui.row(this);
        TextView h = Ui.button(this, "历史记录", false);
        TextView s = Ui.button(this, "设置", false);
        TextView n = Ui.button(this, "新一轮", false);
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = dp(8);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b2.rightMargin = dp(8);
        foot.addView(h, b1);
        foot.addView(s, b2);
        foot.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(foot);

        h.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, HistoryActivity.class)); }
        });
        s.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }
        });
        n.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { confirmNewSession(); }
        });

        TextView tip = Ui.tv(this, "判题走 GitHub Actions 云编译 · 在「设置」里填 Token 后可用", 10, 0xFF5B6B86, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, dp(18), 0, 0);
        root.addView(tip);
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = Ui.dp(this, 8);
        return lp;
    }

    private LinearLayout.LayoutParams levelWeight(int idx) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private View statCard(String big, String label, int color) {
        LinearLayout c = Ui.card(this, dp(16));
        c.setPadding(dp(12), dp(12), dp(10), dp(12));
        TextView v = Ui.tv(this, big, 20, color, true);
        v.setSingleLine(true);
        c.addView(v);
        TextView l = Ui.tv(this, label, 10, Ui.SUB, false);
        l.setPadding(0, dp(3), 0, 0);
        c.addView(l);
        return c;
    }

    private View levelCard(final int lv) {
        boolean pass = st.passed(lv);
        int remain = st.remain(lv);

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(13), dp(12), dp(13), dp(12));
        int stroke = pass ? Ui.GREEN : (remain == 0 ? 0xFF3A2230 : Ui.STROKE);
        c.setBackgroundDrawable(Ui.round(pass ? 0xFF0F241F : Ui.PANEL, dp(18), pass ? 1.4f : 1f, stroke));
        c.setClickable(true);
        Ui.press(c);

        LinearLayout top = Ui.row(this);
        TextView badge = Ui.tv(this, "LV " + (lv < 10 ? "0" + lv : String.valueOf(lv)), 10, pass ? Ui.GREEN : Ui.CYAN, true);
        top.addView(badge, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String status = pass ? "已通关" : (remain == 0 ? "机会用完" : (st.used(lv) > 0 ? "剩 " + remain + " 次" : "未开始"));
        TextView stx = Ui.tv(this, status, 10, pass ? Ui.GREEN : (remain == 0 ? Ui.RED : Ui.SUB), false);
        top.addView(stx);
        c.addView(top);

        TextView name = Ui.tv(this, Levels.name(lv), 15, Ui.TEXT, true);
        name.setPadding(0, dp(8), 0, 0);
        c.addView(name);

        TextView stars = Ui.tv(this, Levels.starsText(lv), 10, 0xFFFFC466, false);
        stars.setPadding(0, dp(3), 0, 0);
        c.addView(stars);

        c.addView(Ui.spacer(this, dp(10)));

        LinearLayout dots = Ui.row(this);
        for (int i = 0; i < Store.MAX_ATTEMPTS; i++) {
            View d = Ui.dot(this, 5, i < st.used(lv) ? (pass ? Ui.GREEN : Ui.CYAN) : 0xFF243149);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) d.getLayoutParams();
            lp.rightMargin = dp(4);
            dots.addView(d);
        }
        c.addView(dots);

        c.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, LevelActivity.class);
                i.putExtra("lv", lv);
                startActivity(i);
            }
        });
        return c;
    }

    private void confirmNewSession() {
        new AlertDialog.Builder(this)
                .setTitle("开启新一轮评测")
                .setMessage("13 关的次数和通关状态会清零，历史记录保留。确定？")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始新一轮", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        st.newSession();
                        build();
                    }
                })
                .show();
    }
}
