package com.shishan.bench;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** 直连 OpenAI 兼容接口，让模型自己答题。 */
public final class Ai {

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient H = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

    public interface Cb {
        void ok(String code);
        void fail(String msg);
    }

    private Ai() {
    }

    public static boolean ready(Context c) {
        Store st = Store.get(c);
        return st.aiBase().trim().length() > 0 && st.aiKey().trim().length() > 0;
    }

    public static void solve(final Context c, final String prompt, final Cb cb) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Store st = Store.get(app);
                    String base = st.aiBase().trim();
                    String key = st.aiKey().trim();
                    String model = st.aiModel().trim();
                    if (base.length() == 0 || key.length() == 0) {
                        cb.fail("还没配置 AI 接口，去「设置」里填");
                        return;
                    }
                    String url = base;
                    if (!url.endsWith("/chat/completions")) {
                        if (url.endsWith("/")) url = url.substring(0, url.length() - 1);
                        url = url + "/chat/completions";
                    }

                    JSONObject msg = new JSONObject();
                    msg.put("role", "user");
                    msg.put("content", prompt);
                    JSONArray msgs = new JSONArray();
                    msgs.put(msg);

                    JSONObject body = new JSONObject();
                    body.put("model", model);
                    body.put("temperature", 0);
                    body.put("messages", msgs);

                    Request req = new Request.Builder()
                            .url(url)
                            .header("Authorization", "Bearer " + key)
                            .header("Content-Type", "application/json")
                            .post(RequestBody.create(JSON, body.toString()))
                            .build();

                    Response resp = H.newCall(req).execute();
                    String s = resp.body() == null ? "" : resp.body().string();
                    if (!resp.isSuccessful()) {
                        cb.fail("接口返回 " + resp.code() + "：" + brief(s));
                        return;
                    }
                    JSONObject o = new JSONObject(s);
                    String content = o.getJSONArray("choices").getJSONObject(0)
                            .getJSONObject("message").optString("content", "");
                    String code = extractCode(content);
                    if (code.length() < 40) {
                        cb.fail("模型没返回可用代码：" + brief(content));
                        return;
                    }
                    cb.ok(code);
                } catch (Exception e) {
                    cb.fail("调用失败：" + e.getClass().getSimpleName() + " " + String.valueOf(e.getMessage()));
                }
            }
        }).start();
    }

    static String extractCode(String s) {
        if (s == null) return "";
        String t = s.replace("\r\n", "\n").replace("\r", "\n");
        int i = t.indexOf("```java");
        if (i < 0) i = t.indexOf("```Java");
        if (i >= 0) {
            int start = t.indexOf('\n', i);
            int end = t.indexOf("```", start + 1);
            if (start > 0 && end > start) {
                return t.substring(start + 1, end).trim();
            }
        }
        int f = t.indexOf("```");
        if (f >= 0) {
            int start = t.indexOf('\n', f);
            int end = t.indexOf("```", start + 1);
            if (start > 0 && end > start) {
                String inside = t.substring(start + 1, end).trim();
                if (inside.contains("class Bench")) return inside;
            }
        }
        int c = t.indexOf("public class Bench");
        if (c < 0) c = t.indexOf("class Bench");
        if (c >= 0) return t.substring(c).trim();
        return t.trim();
    }

    private static String brief(String s) {
        if (s == null) return "";
        s = s.replace("\n", " ");
        return s.length() > 160 ? s.substring(0, 160) + "…" : s;
    }
}
