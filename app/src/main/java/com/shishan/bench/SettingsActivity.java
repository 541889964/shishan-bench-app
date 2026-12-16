package com.shishan.bench;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private Store st;
    private EditText owner, repo, branch, token, aiBase, aiKey, aiModel;
    private TextView info;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = Store.get(this);
        getWindow().setStatusBarColor(Ui.BG);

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
        bar.addView(Ui.tv(this, "设置", 16, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        root.addView(Ui.spacer(this, dp(16)));

        // ---------- GitHub ----------
        LinearLayout gh = card();
        gh.addView(sectionTitle("GitHub 云编译"));
        gh.addView(hint("判题会把你的文件提交到一个仓库，由 Actions 编译运行。需要一个 classic Token，勾选 repo 与 workflow 权限。"));

        owner = field(gh, "用户名 / 组织", st.ghOwner(), "比如 541889964");
        repo = field(gh, "评测仓库名", st.ghRepo(), "不存在会自动创建（私有）");
        branch = field(gh, "分支（留空自动用仓库默认分支）", st.ghBranch(), "main");
        token = field(gh, "Personal Access Token", st.ghToken(), "ghp_...");
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout gbtns = Ui.row(this);
        TextView save = Ui.button(this, "保存并检查仓库", true);
        gbtns.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gh.addView(gbtns, topMargin(12));
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveAll();
                info.setText("检查中…");
                info.setTextColor(Ui.SUB);
                Gh.checkRepo(SettingsActivity.this, new Gh.Cb() {
                    public void done(Gh.Result r) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                info.setText("✓ 仓库可用，工作流已就绪");
                                info.setTextColor(Ui.GREEN);
                            }
                        });
                    }

                    public void fail(final String msg) {
                        runOnUiThread(new Runnable() {
                            public void run() {
                                info.setText("✗ " + msg);
                                info.setTextColor(Ui.RED);
                            }
                        });
                    }
                });
            }
        });
        info = Ui.tv(this, "", 11, Ui.SUB, false);
        info.setPadding(0, dp(8), 0, 0);
        gh.addView(info);
        root.addView(gh);

        root.addView(Ui.spacer(this, dp(14)));

        // ---------- AI ----------
        LinearLayout ai = card();
        ai.addView(sectionTitle("AI 代答（可选）"));
        ai.addView(hint("填 OpenAI 兼容接口，App 内即可让模型直接答题；不填也不影响手动复制模式。"));
        aiBase = field(ai, "接口地址", st.aiBase(), "https://api.openai.com/v1");
        aiKey = field(ai, "API Key", st.aiKey(), "sk-...");
        aiKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        aiModel = field(ai, "模型名", st.aiModel(), "gpt-4o-mini");
        root.addView(ai);

        root.addView(Ui.spacer(this, dp(14)));

        // ---------- 其他 ----------
        LinearLayout other = card();
        other.addView(sectionTitle("数据"));
        TextView clear = Ui.button(this, "清空全部历史记录", false);
        other.addView(clear, topMargin(10));
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirm("清空历史记录", "所有判题记录会删除，关卡进度不变。", new Runnable() {
                    public void run() {
                        st.clearRecords();
                        toast("已清空");
                    }
                });
            }
        });
        TextView resetAll = Ui.button(this, "重置所有关卡进度", false);
        other.addView(resetAll, topMargin(8));
        resetAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                confirm("重置全部关卡", "13 关的次数和通关状态都会清零。", new Runnable() {
                    public void run() {
                        st.newSession();
                        toast("已重置");
                    }
                });
            }
        });
        root.addView(other);

        root.addView(Ui.spacer(this, dp(16)));
        TextView about = Ui.tv(this, "屎山考场 v3.0 · 13 关 · 云端判题\n判题标准：CASE 全 PASS 即通关，每次判题消耗 1 次机会", 10, 0xFF51627C, false);
        about.setLineSpacing(dp(3), 1f);
        root.addView(about);

        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveAll();
            }
        });
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private LinearLayout card() {
        LinearLayout c = Ui.card(this, dp(18));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = 0;
        c.setLayoutParams(lp);
        return c;
    }

    private TextView sectionTitle(String s) {
        return Ui.tv(this, s, 14, Ui.TEXT, true);
    }

    private TextView hint(String s) {
        TextView t = Ui.tv(this, s, 10, Ui.SUB, false);
        t.setPadding(0, dp(6), 0, dp(2));
        t.setLineSpacing(dp(2), 1f);
        return t;
    }

    private EditText field(LinearLayout parent, String label, String value, String hintText) {
        TextView l = Ui.tv(this, label, 11, Ui.SUB, false);
        l.setPadding(0, dp(10), 0, 0);
        parent.addView(l);

        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(value);
        e.setTextSize(13);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(0xFF51627C);
        e.setHint(hintText);
        e.setBackgroundDrawable(Ui.round(Ui.PANEL_SOFT, dp(12), 1f, Ui.STROKE));
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        parent.addView(e, topMargin(6));
        return e;
    }

    private LinearLayout.LayoutParams topMargin(int v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = v;
        return lp;
    }

    private void saveAll() {
        st.put("gh_owner", owner.getText().toString().trim());
        st.put("gh_repo", repo.getText().toString().trim());
        st.put("gh_branch", branch.getText().toString().trim());
        st.put("gh_token", token.getText().toString().trim());
        st.put("ai_base", aiBase.getText().toString().trim());
        st.put("ai_key", aiKey.getText().toString().trim());
        st.put("ai_model", aiModel.getText().toString().trim());
    }

    private void confirm(String title, String msg, final Runnable ok) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        ok.run();
                    }
                })
                .show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveAll();
    }
}
