package com.shishan.bench;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LevelActivity extends Activity {

    private static final int REQ_SAVE = 1001;

    private int lv;
    private Store st;
    private ScrollView scroll;
    private LinearLayout root;

    private TextView remainLabel;
    private LinearLayout dotsBox;
    private EditText playerEdit;
    private EditText codeEdit;
    private TextView statusLabel;
    private TextView judgeBtn;
    private LinearLayout resultBox;
    private LinearLayout historyBox;

    private String saveContent = "";
    private String saveName = "";

    private Gh.Result lastResult;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        lv = getIntent().getIntExtra("lv", 1);
        st = Store.get(this);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        build();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ================= 界面 =================

    private void build() {
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(26), dp(16), dp(32));
        scroll.addView(root, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        // 顶栏
        LinearLayout bar = Ui.row(this);
        TextView back = Ui.tv(this, "‹ 返回", 14, Ui.CYAN, false);
        back.setPadding(dp(6), dp(6), dp(10), dp(6));
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back);

        TextView crumb = Ui.tv(this, "Lv." + lv + " · " + Levels.name(lv), 14, Ui.TEXT, true);
        bar.addView(crumb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView star = Ui.tv(this, Levels.starsText(lv), 11, 0xFFFFC466, false);
        bar.addView(star);
        root.addView(bar);

        TextView tag = Ui.tv(this, Levels.tag(lv), 12, Ui.SUB, false);
        tag.setPadding(0, dp(4), 0, 0);
        root.addView(tag);

        root.addView(Ui.spacer(this, dp(16)));

        // 机会卡
        LinearLayout att = Ui.card(this, dp(18));
        att.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout ar = Ui.row(this);
        ar.addView(Ui.tv(this, "剩余机会", 12, Ui.SUB, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        remainLabel = Ui.tv(this, "", 12, Ui.CYAN, true);
        ar.addView(remainLabel);
        att.addView(ar);

        att.addView(Ui.spacer(this, dp(10)));
        dotsBox = Ui.row(this);
        att.addView(dotsBox);

        att.addView(Ui.spacer(this, dp(14)));
        att.addView(Ui.tv(this, "选手（多人改题时用来区分记录）", 11, Ui.SUB, false));
        playerEdit = new EditText(this);
        playerEdit.setSingleLine(true);
        playerEdit.setText(st.player());
        playerEdit.setTextSize(13);
        playerEdit.setTextColor(Ui.TEXT);
        playerEdit.setHintTextColor(0xFF51627C);
        playerEdit.setHint("比如 GPT-阿斯特6.3 / 小灵");
        playerEdit.setBackgroundDrawable(Ui.round(Ui.PANEL_SOFT, dp(12), 1f, Ui.STROKE));
        playerEdit.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(7);
        att.addView(playerEdit, plp);

        att.addView(Ui.spacer(this, dp(14)));
        LinearLayout act = Ui.row(this);
        TextView make = Ui.button(this, "生成提示词", true);
        TextView solve = Ui.button(this, "AI 代答", false);
        act.addView(make, w(1f, dp(8)));
        act.addView(solve, w(1f, 0));
        att.addView(act);

        make.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String p = Prompt.build(LevelActivity.this, lv, st.used(lv) + 1, st.remain(lv), player(), effectiveLast());
                showText("第 " + (st.used(lv) + 1) + " 轮 · 提示词", p, "Lv" + lv + "_prompt_" + st.used(lv) + ".md");
            }
        });
        solve.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                aiSolve();
            }
        });

        root.addView(att);

        root.addView(Ui.spacer(this, dp(14)));

        // 提交卡
        LinearLayout sub = Ui.card(this, dp(18));
        sub.setPadding(dp(14), dp(14), dp(14), dp(14));
        sub.addView(Ui.tv(this, "把模型改好的文件贴回来", 12, Ui.SUB, false));

        codeEdit = new EditText(this);
        codeEdit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        codeEdit.setHorizontallyScrolling(false);
        codeEdit.setTypeface(Typeface.MONOSPACE);
        codeEdit.setTextSize(11);
        codeEdit.setTextColor(0xFFD6E2F5);
        codeEdit.setHintTextColor(0xFF51627C);
        codeEdit.setHint("// public class Bench { ... }");
        codeEdit.setGravity(Gravity.TOP);
        codeEdit.setBackgroundDrawable(Ui.round(Ui.PANEL_SOFT, dp(12), 1f, Ui.STROKE));
        codeEdit.setPadding(dp(12), dp(12), dp(12), dp(12));
        codeEdit.setMinLines(8);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(8);
        sub.addView(codeEdit, clp);

        sub.addView(Ui.spacer(this, dp(10)));
        LinearLayout tools = Ui.row(this);
        TextView paste = Ui.button(this, "粘贴", false);
        TextView clear = Ui.button(this, "清空", false);
        TextView open = Ui.button(this, "看原文件", false);
        tools.addView(paste, w(1f, dp(8)));
        tools.addView(clear, w(1f, dp(8)));
        tools.addView(open, w(1f, 0));
        sub.addView(tools);

        paste.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(LevelActivity.this);
                    codeEdit.setText(String.valueOf(cs));
                    toast("已粘贴 " + String.valueOf(cs).length() + " 字符");
                } else {
                    toast("剪贴板是空的");
                }
            }
        });
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                codeEdit.setText("");
            }
        });
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showText("原始文件 · Lv" + lv, Levels.code(LevelActivity.this, lv), "Lv" + lv + "_Bench.java");
            }
        });

        sub.addView(Ui.spacer(this, dp(12)));
        judgeBtn = Ui.button(this, "云编译判题", true);
        sub.addView(judgeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        judgeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                doSubmit();
            }
        });

        statusLabel = Ui.tv(this, "", 11, Ui.SUB, false);
        statusLabel.setPadding(0, dp(10), 0, 0);
        sub.addView(statusLabel);

        root.addView(sub);

        root.addView(Ui.spacer(this, dp(14)));

        // 结果
        resultBox = Ui.col(this);
        root.addView(resultBox);

        // 历史
        LinearLayout hisCard = Ui.card(this, dp(18));
        hisCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        hisCard.addView(Ui.tv(this, "本关记录", 12, Ui.SUB, false));
        historyBox = Ui.col(this);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(8);
        hisCard.addView(historyBox, hlp);
        root.addView(hisCard);

        if (!GhConfigured()) {
            statusLabel.setTextColor(Ui.AMBER);
            statusLabel.setText("提示：还没配置 GitHub，去「设置」里填 Token 后才能判题");
        }

        refreshAttempts();
        renderHistory();
        renderLastResult();
    }

    private boolean GhConfigured() {
        return st.ghToken().trim().length() > 0 && st.ghOwner().trim().length() > 0;
    }

    private LinearLayout.LayoutParams w(float weight, int marginRight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.rightMargin = marginRight;
        return lp;
    }

    private String player() {
        String p = playerEdit == null ? "" : playerEdit.getText().toString().trim();
        if (p.length() == 0) p = "我";
        st.put("player", p);
        return p;
    }

    private Store.Rec effectiveLast() {
        Store.Rec r = st.lastRec(lv);
        return r;
    }

    private void refreshAttempts() {
        int used = st.used(lv);
        int remain = st.remain(lv);
        remainLabel.setText(remain + " / " + Store.MAX_ATTEMPTS + " 次");
        remainLabel.setTextColor(remain == 0 ? Ui.RED : Ui.CYAN);

        dotsBox.removeAllViews();
        for (int i = 0; i < Store.MAX_ATTEMPTS; i++) {
            View d = Ui.dot(this, 10, i < used ? (st.passed(lv) ? Ui.GREEN : Ui.CYAN) : 0xFF1E2A40);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) d.getLayoutParams();
            lp.rightMargin = dp(6);
            dotsBox.addView(d);
        }

        boolean can = remain > 0;
        if (judgeBtn != null) {
            judgeBtn.setAlpha(can ? 1f : 0.45f);
            judgeBtn.setText(can ? "云编译判题（消耗 1 次机会）" : "本关机会已用完");
        }
    }

    // ================= 出题 / 答案 =================

    private void aiSolve() {
        if (!Ai.ready(this)) {
            toast("先在「设置」里配置 AI 接口");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("AI 代答")
                .setMessage("会用你配置的模型自动答题，返回的代码直接填进提交框。是否开始？")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        runAi();
                    }
                })
                .show();
    }

    private void runAi() {
        final String p = Prompt.build(this, lv, st.used(lv) + 1, st.remain(lv), player(), effectiveLast());
        status("正在请求模型…", Ui.VIOLET);
        judgeBtn.setEnabled(false);
        Ai.solve(this, p, new Ai.Cb() {
            public void ok(final String code) {
                judgeBtn.setEnabled(true);
                runOnUiThread(new Runnable() {
                    public void run() {
                        codeEdit.setText(code);
                        status("模型已返回 " + code.length() + " 字符，确认后点判题", Ui.GREEN);
                        new AlertDialog.Builder(LevelActivity.this)
                                .setTitle("AI 已作答")
                                .setMessage("代码已填入提交框。现在提交云编译判题？")
                                .setNegativeButton("先看看", null)
                                .setPositiveButton("立即判题", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        doSubmit();
                                    }
                                })
                                .show();
                    }
                });
            }

            public void fail(final String msg) {
                judgeBtn.setEnabled(true);
                runOnUiThread(new Runnable() {
                    public void run() {
                        status(msg, Ui.RED);
                    }
                });
            }
        });
    }

    // ================= 判题 =================

    private void doSubmit() {
        String code = codeEdit.getText().toString().trim();
        if (code.length() < 40 || !code.contains("class Bench")) {
            toast("先粘贴完整文件（必须包含 class Bench）");
            return;
        }
        if (st.remain(lv) <= 0) {
            askReset();
            return;
        }
        if (!GhConfigured()) {
            status("还没配置 GitHub，去「设置」里填 Token", Ui.AMBER);
            return;
        }

        judgeBtn.setEnabled(false);
        judgeBtn.setAlpha(0.5f);
        status("提交中… 正在触发 GitHub Actions 云编译", Ui.SUB);

        Gh.submit(this, lv, code, new Gh.Cb() {
            public void done(final Gh.Result r) {
                st.consume(lv);
                final Store.Rec rec = new Store.Rec();
                rec.ts = System.currentTimeMillis();
                rec.level = lv;
                rec.round = st.used(lv);
                rec.player = player();
                rec.pass = r.pass;
                rec.ok = r.ok;
                rec.total = r.total;
                rec.detail = r.detail;
                st.addRec(rec);
                if (r.pass) st.setPassed(lv, true);

                runOnUiThread(new Runnable() {
                    public void run() {
                        lastResult = r;
                        judgeBtn.setEnabled(true);
                        judgeBtn.setAlpha(1f);
                        status(r.pass ? "通过！云编译判定成功" : "未通过，机会 -1", r.pass ? Ui.GREEN : Ui.RED);
                        refreshAttempts();
                        renderHistory();
                        renderResult(r);
                        scrollToResult();
                    }
                });
            }

            public void fail(final String msg) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        judgeBtn.setEnabled(true);
                        judgeBtn.setAlpha(1f);
                        status("提交失败（本次不扣机会）：" + msg, Ui.RED);
                    }
                });
            }
        });
    }

    private void scrollToResult() {
        scroll.post(new Runnable() {
            public void run() {
                scroll.smoothScrollTo(0, resultBox.getTop());
            }
        });
    }

    private void renderResult(final Gh.Result r) {
        resultBox.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(14));
        card.setBackgroundDrawable(Ui.round(r.pass ? 0xFF0F241F : 0xFF1E1116, dp(18), 1.2f, r.pass ? Ui.GREEN : Ui.RED));

        LinearLayout head = Ui.row(this);
        TextView big = Ui.tv(this, r.pass ? "PASS" : "FAIL", 26, r.pass ? Ui.GREEN : Ui.RED, true);
        head.addView(big, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView score = Ui.tv(this, r.total > 0 ? (r.ok + " / " + r.total) : "编译失败", 14, Ui.TEXT, true);
        head.addView(score);
        card.addView(head);

        if (r.caseStates.length > 0) {
            card.addView(Ui.spacer(this, dp(10)));
            LinearLayout cases = Ui.row(this);
            cases.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < r.caseStates.length; i++) {
                String s = r.caseStates[i];
                TextView c = Ui.chip(this, "C" + (i + 1), "PASS".equals(s) ? Ui.GREEN : ("FAIL".equals(s) ? Ui.RED : Ui.SUB));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = dp(4);
                cases.addView(c, lp);
            }
            card.addView(cases);
        }

        if (r.compileError.length() > 0) {
            card.addView(Ui.spacer(this, dp(10)));
            TextView err = Ui.tv(this, r.compileError, 10, 0xFFFFB3BC, false);
            err.setTypeface(Typeface.MONOSPACE);
            card.addView(err);
        }

        card.addView(Ui.spacer(this, dp(12)));
        LinearLayout acts = Ui.row(this);
        if (r.pass && lv < Levels.COUNT) {
            TextView next = Ui.button(this, "下一关 →", true);
            next.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(LevelActivity.this, LevelActivity.class);
                    i.putExtra("lv", lv + 1);
                    startActivity(i);
                    finish();
                }
            });
            acts.addView(next, w(1f, dp(8)));
        }
        if (!r.pass) {
            TextView retry = Ui.button(this, "生成复盘提示词", true);
            retry.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    String p = Prompt.build(LevelActivity.this, lv, st.used(lv) + 1, st.remain(lv), player(), st.lastRec(lv));
                    showText("第 " + (st.used(lv) + 1) + " 轮 · 带失败反馈的新提示词", p, "Lv" + lv + "_prompt_" + st.used(lv) + ".md");
                }
            });
            acts.addView(retry, w(1f, dp(8)));
        }
        TextView logBtn = Ui.button(this, "判题页", false);
        logBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (r.runUrl.length() > 0) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(r.runUrl)));
                    } catch (Exception e) {
                        toast(r.runUrl);
                    }
                }
            }
        });
        acts.addView(logBtn, w(0.7f, 0));
        card.addView(acts);

        resultBox.addView(card);
    }

    private void renderLastResult() {
        Store.Rec rec = st.lastRec(lv);
        if (rec == null) return;
        Gh.Result r = new Gh.Result();
        r.pass = rec.pass;
        r.ok = rec.ok;
        r.total = rec.total;
        r.compileError = rec.pass ? "" : (rec.detail.startsWith("编译") ? rec.detail : "");
        resultBox.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackgroundDrawable(Ui.round(Ui.PANEL_SOFT, dp(16), 1f, rec.pass ? 0xFF245443 : 0xFF3A2230));
        LinearLayout hr = Ui.row(this);
        hr.addView(Ui.tv(this, "上一轮 · 第 " + rec.round + " 次", 11, Ui.SUB, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hr.addView(Ui.tv(this, rec.pass ? "PASS" : "FAIL", 12, rec.pass ? Ui.GREEN : Ui.RED, true));
        card.addView(hr);
        TextView d = Ui.tv(this, rec.pass ? (rec.ok + "/" + rec.total + " 全部通过") : rec.detail, 10, Ui.SUB, false);
        d.setPadding(0, dp(6), 0, 0);
        card.addView(d);
        resultBox.addView(card);
    }

    private void renderHistory() {
        historyBox.removeAllViews();
        List<Store.Rec> list = st.recordsOf(lv);
        if (list.isEmpty()) {
            historyBox.addView(Ui.tv(this, "还没有记录。出题 → 发给模型 → 贴回文件 → 判题。", 11, 0xFF5B6B86, false));
            return;
        }
        SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        int n = Math.min(6, list.size());
        for (int i = 0; i < n; i++) {
            Store.Rec r = list.get(i);
            LinearLayout row = Ui.row(this);
            View dot = Ui.dot(this, 6, r.pass ? Ui.GREEN : Ui.RED);
            LinearLayout.LayoutParams dlp = (LinearLayout.LayoutParams) dot.getLayoutParams();
            dlp.rightMargin = dp(8);
            row.addView(dot);
            TextView main = Ui.tv(this, "第 " + r.round + " 次 · " + r.player, 11, Ui.TEXT, false);
            row.addView(main, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(this, (r.pass ? "PASS " : "FAIL ") + r.ok + "/" + r.total, 10, r.pass ? Ui.GREEN : Ui.RED, false));
            TextView time = Ui.tv(this, f.format(new Date(r.ts)), 9, 0xFF51627C, false);
            time.setPadding(dp(8), 0, 0, 0);
            row.addView(time);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(7);
            historyBox.addView(row, rlp);
        }
    }

    private void status(String s, int color) {
        if (statusLabel == null) return;
        statusLabel.setText(s);
        statusLabel.setTextColor(color);
    }

    private void askReset() {
        new AlertDialog.Builder(this)
                .setTitle("本关机会已用完")
                .setMessage("可以开启本关的新一轮，次数重置为 5 次，历史记录保留。")
                .setNegativeButton("取消", null)
                .setPositiveButton("开启新一轮", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        st.resetLevel(lv);
                        refreshAttempts();
                        status("已重置，可以继续挑战", Ui.CYAN);
                    }
                })
                .show();
    }

    // ================= 提示词弹窗 =================

    private void showText(String title, final String content, final String fileName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(8));

        TextView t = Ui.tv(this, title, 15, Ui.TEXT, true);
        box.addView(t);

        TextView meta = Ui.tv(this, content.length() + " 字符 · 复制后整段发给模型", 10, Ui.SUB, false);
        meta.setPadding(0, dp(4), 0, dp(8));
        box.addView(meta);

        ScrollView sv = new ScrollView(this);
        TextView body = Ui.tv(this, content, 10, 0xFFB9C8DE, false);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        sv.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        box.addView(sv, slp);

        LinearLayout btns = Ui.row(this);
        btns.setPadding(0, dp(10), 0, dp(4));
        TextView copy = Ui.button(this, "复制", true);
        TextView share = Ui.button(this, "分享", false);
        TextView save = Ui.button(this, "存为文件", false);
        btns.addView(copy, w(1f, dp(8)));
        btns.addView(share, w(1f, dp(8)));
        btns.addView(save, w(1f, 0));
        box.addView(btns);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();
        dlg.setOnShowListener(new DialogInterface.OnShowListener() {
            public void onShow(DialogInterface d) {
                if (dlg.getWindow() != null) {
                    int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.82f);
                    dlg.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, h);
                }
            }
        });
        dlg.show();

        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("shishan", content));
                    toast("已复制，去发给模型吧");
                }
            }
        });
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, "屎山考场 Lv" + lv);
                i.putExtra(Intent.EXTRA_TEXT, content);
                try {
                    startActivity(Intent.createChooser(i, "发送给模型"));
                } catch (Exception e) {
                    toast("没有可用的分享应用");
                }
            }
        });
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveContent = content;
                saveName = fileName;
                try {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TITLE, fileName);
                    startActivityForResult(i, REQ_SAVE);
                } catch (Exception e) {
                    toast("当前系统不支持另存");
                }
            }
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_SAVE && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                OutputStream os = getContentResolver().openOutputStream(data.getData());
                os.write(saveContent.getBytes("UTF-8"));
                os.flush();
                os.close();
                toast("已保存 " + saveName);
            } catch (Exception e) {
                toast("保存失败：" + e.getMessage());
            }
        }
    }
}
