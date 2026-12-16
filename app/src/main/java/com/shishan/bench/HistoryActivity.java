package com.shishan.bench;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Ui.BG);
        Store st = Store.get(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(26), dp(16), dp(32));
        sv.addView(root);
        setContentView(sv);

        LinearLayout bar = Ui.row(this);
        TextView back = Ui.tv(this, "‹ 返回", 14, Ui.CYAN, false);
        back.setPadding(dp(6), dp(6), dp(10), dp(6));
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        bar.addView(back);
        bar.addView(Ui.tv(this, "历史记录", 16, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        List<Store.Rec> all = st.records();
        TextView sum = Ui.tv(this, "共 " + all.size() + " 次判题 · 通关 " + st.passedCount() + "/" + Levels.COUNT, 11, Ui.SUB, false);
        sum.setPadding(0, dp(6), 0, dp(10));
        root.addView(sum);

        if (all.isEmpty()) {
            root.addView(Ui.tv(this, "还没有任何判题记录。", 12, 0xFF5B6B86, false));
            return;
        }

        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        for (Store.Rec r : all) {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(dp(13), dp(11), dp(13), dp(11));
            c.setBackgroundDrawable(Ui.round(Ui.PANEL, dp(14), 1f, r.pass ? 0xFF245443 : Ui.STROKE));

            LinearLayout top = Ui.row(this);
            top.addView(Ui.tv(this, "Lv." + r.level + " " + Levels.name(r.level), 12, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(Ui.tv(this, r.pass ? "PASS" : "FAIL", 11, r.pass ? Ui.GREEN : Ui.RED, true));
            c.addView(top);

            LinearLayout mid = Ui.row(this);
            mid.setPadding(0, dp(5), 0, 0);
            mid.addView(Ui.tv(this, "第 " + r.round + " 次 · " + r.player + " · " + r.ok + "/" + r.total, 10, Ui.SUB, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            mid.addView(Ui.tv(this, f.format(new Date(r.ts)), 9, 0xFF51627C, false));
            c.addView(mid);

            if (!r.pass && r.detail != null && r.detail.length() > 0) {
                TextView d = Ui.tv(this, r.detail, 9, 0xFF7C8CA6, false);
                d.setPadding(0, dp(6), 0, 0);
                d.setMaxLines(4);
                c.addView(d);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            root.addView(c, lp);
        }
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
