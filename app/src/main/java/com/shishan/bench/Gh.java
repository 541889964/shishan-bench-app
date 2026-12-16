package com.shishan.bench;

import android.content.Context;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 云编译引擎：把模型返回的文件提交到 GitHub 仓库，触发 Actions 编译跑用例，
 * 再把 job 日志拉回来解析 CASE / SUMMARY。
 */
public final class Gh {

    private static final String API = "https://api.github.com";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private static final OkHttpClient H = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public static class Result {
        public boolean pass;
        public int ok;
        public int total;
        public String log = "";
        public String compileError = "";
        public String runUrl = "";
        public String verdictText = "";
        public String detail = "";
        public String[] caseStates = new String[0]; // "PASS"/"FAIL"
    }

    public interface Cb {
        void done(Result r);
        void fail(String msg);
    }

    public static class ApiEx extends Exception {
        public final int code;

        ApiEx(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    private Gh() {
    }

    // ---------------- 对外入口 ----------------

    public static void submit(final Context c, final int lv, final String code, final Cb cb) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Store st = Store.get(app);
                    String owner = st.ghOwner().trim();
                    String repo = st.ghRepo().trim();
                    String token = st.ghToken().trim();
                    if (token.length() == 0) {
                        cb.fail("还没配置 GitHub Token，去「设置」里填");
                        return;
                    }
                    if (owner.length() == 0) {
                        cb.fail("还没配置 GitHub 用户名，去「设置」里填");
                        return;
                    }
                    String branch = ensureRepo(owner, repo, token);
                    ensureWorkflow(owner, repo, branch, token);

                    String sha = getSha(owner, repo, branch, token, "submission/Bench.java");
                    JSONObject body = new JSONObject();
                    body.put("message", "judge lv" + lv + " #" + System.currentTimeMillis());
                    body.put("content", Base64.encodeToString(code.getBytes("UTF-8"), Base64.NO_WRAP));
                    body.put("branch", branch);
                    if (sha != null) body.put("sha", sha);
                    String put = api("PUT", "/repos/" + owner + "/" + repo + "/contents/submission/Bench.java", token, body);
                    String commitSha = new JSONObject(put).getJSONObject("commit").getString("sha");

                    String runId = null;
                    String conclusion = "";
                    String htmlUrl = "";
                    long deadline = System.currentTimeMillis() + 260000L;
                    while (System.currentTimeMillis() < deadline) {
                        JSONObject runs = new JSONObject(get("/repos/" + owner + "/" + repo + "/actions/runs?per_page=20&branch=" + branch, token));
                        JSONArray arr = runs.optJSONArray("workflow_runs");
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject w = arr.getJSONObject(i);
                                if (commitSha.equals(w.optString("head_sha"))) {
                                    htmlUrl = w.optString("html_url", "");
                                    String status = w.optString("status", "");
                                    if ("completed".equals(status)) {
                                        runId = w.optString("id");
                                        conclusion = w.optString("conclusion", "");
                                    }
                                    break;
                                }
                            }
                        }
                        if (runId != null) break;
                        Thread.sleep(4000L);
                    }
                    if (runId == null) {
                        cb.fail("等云编译超时（4 分钟）。去 Actions 看看：" + htmlUrl);
                        return;
                    }

                    String jobId = null;
                    JSONObject jobs = new JSONObject(get("/repos/" + owner + "/" + repo + "/actions/runs/" + runId + "/jobs", token));
                    JSONArray ja = jobs.optJSONArray("jobs");
                    if (ja != null && ja.length() > 0) {
                        jobId = ja.getJSONObject(0).optString("id");
                    }
                    String log = jobId == null ? "" : fetchLog(owner, repo, token, jobId);

                    Result r = parse(log);
                    r.runUrl = htmlUrl;
                    r.pass = "success".equals(conclusion) && r.total > 0 && r.ok == r.total;
                    if (r.total == 0 && r.compileError.length() == 0) {
                        r.compileError = tail(log, 12);
                    }
                    cb.done(r);
                } catch (ApiEx e) {
                    cb.fail(mapError(e));
                } catch (Exception e) {
                    cb.fail("云编译失败：" + e.getClass().getSimpleName() + " " + String.valueOf(e.getMessage()));
                }
            }
        }).start();
    }

    // ---------------- 解析 ----------------

    public static Result parse(String log) {
        Result r = new Result();
        r.log = log == null ? "" : log;

        Matcher sm = Pattern.compile("SUMMARY (PASS|FAIL) (\\d+)/(\\d+)").matcher(r.log);
        if (sm.find()) {
            r.ok = Integer.parseInt(sm.group(2));
            r.total = Integer.parseInt(sm.group(3));
            r.verdictText = sm.group(1) + " " + r.ok + "/" + r.total;
        }

        Matcher cm = Pattern.compile("CASE (\\d+) (PASS|FAIL)").matcher(r.log);
        int maxNo = 0;
        java.util.TreeMap<Integer, String> map = new java.util.TreeMap<Integer, String>();
        while (cm.find()) {
            int no = Integer.parseInt(cm.group(1));
            map.put(no, cm.group(2));
            if (no > maxNo) maxNo = no;
        }
        r.caseStates = new String[maxNo];
        for (int i = 0; i < maxNo; i++) {
            String v = map.get(i + 1);
            r.caseStates[i] = v == null ? "?" : v;
        }
        if (r.total == 0 && maxNo > 0) {
            int ok = 0;
            for (String s : r.caseStates) if ("PASS".equals(s)) ok++;
            r.ok = ok;
            r.total = maxNo;
            r.verdictText = (ok == maxNo ? "PASS" : "FAIL") + " " + ok + "/" + maxNo;
        }

        StringBuilder err = new StringBuilder();
        StringBuilder fail = new StringBuilder();
        String[] lines = r.log.split("\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.contains("error:") || t.contains("Exception in thread") || t.contains("cannot find symbol")) {
                if (err.length() < 900) {
                    err.append(t).append('\n');
                }
            }
            if (t.startsWith("[FAIL]") || t.startsWith("expected=") || t.contains("expected=")) {
                if (fail.length() < 1200) {
                    fail.append(t).append('\n');
                }
            }
        }
        r.compileError = err.toString().trim();
        if (r.compileError.length() > 0) {
            r.detail = "编译/运行报错：\n" + r.compileError;
        } else {
            r.detail = "判题结果 " + r.verdictText;
            if (fail.length() > 0) {
                r.detail += "\n" + fail.toString().trim();
            }
        }
        return r;
    }

    private static String tail(String log, int lines) {
        if (log == null) return "";
        String[] a = log.split("\n");
        StringBuilder sb = new StringBuilder();
        int from = Math.max(0, a.length - lines);
        for (int i = from; i < a.length; i++) {
            sb.append(a[i]).append('\n');
        }
        return sb.toString().trim();
    }

    private static String mapError(ApiEx e) {
        if (e.code == 401) return "Token 无效或过期（401）";
        if (e.code == 403) return "权限不足（403）：Token 需要 repo + workflow 权限";
        if (e.code == 404) return "仓库或分支不存在（404），检查用户名 / 仓库名 / 分支";
        if (e.code == 422) return "提交被拒绝（422）：可能是分支不存在或内容太大";
        return "GitHub 返回 " + e.code + "：" + e.getMessage();
    }

    // ---------------- HTTP ----------------

    private static Request.Builder auth(String token) {
        return new Request.Builder()
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28");
    }

    private static String get(String path, String token) throws Exception {
        Request req = auth(token).url(API + path).get().build();
        Response resp = H.newCall(req).execute();
        String body = resp.body() == null ? "" : resp.body().string();
        if (!resp.isSuccessful()) {
            throw new ApiEx(resp.code(), body);
        }
        return body;
    }

    private static String api(String method, String path, String token, JSONObject body) throws Exception {
        RequestBody rb = body == null ? null : RequestBody.create(JSON, body.toString());
        Request req = auth(token).url(API + path).method(method, rb).build();
        Response resp = H.newCall(req).execute();
        String s = resp.body() == null ? "" : resp.body().string();
        if (!resp.isSuccessful()) {
            throw new ApiEx(resp.code(), s);
        }
        return s;
    }

    private static String ensureRepo(String owner, String repo, String token) throws Exception {
        try {
            String s = get("/repos/" + owner + "/" + repo, token);
            JSONObject o = new JSONObject(s);
            String d = o.optString("default_branch", "main");
            return d.length() == 0 ? "main" : d;
        } catch (ApiEx e) {
            if (e.code != 404) throw e;
        }
        JSONObject b = new JSONObject();
        b.put("name", repo);
        b.put("private", true);
        b.put("auto_init", true);
        b.put("description", "屎山考场 · 云编译判题仓库");
        String created = api("POST", "/user/repos", token, b);
        Thread.sleep(2500L);
        String d = new JSONObject(created).optString("default_branch", "main");
        return d.length() == 0 ? "main" : d;
    }

    private static void ensureWorkflow(String owner, String repo, String branch, String token) throws Exception {
        String path = ".github/workflows/bench.yml";
        try {
            get("/repos/" + owner + "/" + repo + "/contents/" + path + "?ref=" + branch, token);
            return;
        } catch (ApiEx e) {
            if (e.code != 404) throw e;
        }
        JSONObject b = new JSONObject();
        b.put("message", "init bench workflow");
        b.put("content", Base64.encodeToString(workflowYaml().getBytes("UTF-8"), Base64.NO_WRAP));
        b.put("branch", branch);
        api("PUT", "/repos/" + owner + "/" + repo + "/contents/" + path, token, b);
        // 新建的 workflow 需要一点时间被 Actions 注册，避免第一次提交跑不起来
        Thread.sleep(5000L);
    }

    private static String getSha(String owner, String repo, String branch, String token, String path) throws Exception {
        try {
            String s = get("/repos/" + owner + "/" + repo + "/contents/" + path + "?ref=" + branch, token);
            JSONObject o = new JSONObject(s);
            return o.optString("sha", null);
        } catch (ApiEx e) {
            if (e.code == 404) return null;
            throw e;
        }
    }

    private static String fetchLog(String owner, String repo, String token, String jobId) {
        try {
            Request req = auth(token)
                    .url(API + "/repos/" + owner + "/" + repo + "/actions/jobs/" + jobId + "/logs")
                    .build();
            Response resp = H.newCall(req).execute();
            if (!resp.isSuccessful() || resp.body() == null) {
                return "";
            }
            byte[] bytes = resp.body().bytes();
            if (bytes.length > 2 && bytes[0] == 'P' && bytes[1] == 'K') {
                return unzip(bytes);
            }
            return new String(bytes, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String unzip(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        try {
            ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(bytes));
            ZipEntry e;
            byte[] buf = new byte[8192];
            while ((e = zin.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                int n;
                while ((n = zin.read(buf)) > 0) bos.write(buf, 0, n);
                sb.append(new String(bos.toByteArray(), "UTF-8")).append('\n');
                zin.closeEntry();
            }
            zin.close();
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    private static String workflowYaml() {
        return "name: bench\n"
                + "on:\n"
                + "  push:\n"
                + "  workflow_dispatch:\n"
                + "jobs:\n"
                + "  run:\n"
                + "    runs-on: ubuntu-latest\n"
                + "    steps:\n"
                + "      - uses: actions/checkout@v5\n"
                + "      - uses: actions/setup-java@v5\n"
                + "        with:\n"
                + "          distribution: temurin\n"
                + "          java-version: '17'\n"
                + "      - name: Compile\n"
                + "        run: javac -encoding UTF-8 -d out submission/Bench.java\n"
                + "      - name: Run\n"
                + "        run: java -cp out Bench\n";
    }

    /** 设置页用：检查仓库是否可用，并把工作流补上。 */
    public static void checkRepo(final Context c, final Cb cb) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Store st = Store.get(app);
                    String owner = st.ghOwner().trim();
                    String repo = st.ghRepo().trim();
                    String token = st.ghToken().trim();
                    if (token.length() == 0 || owner.length() == 0) {
                        cb.fail("先填用户名和 Token");
                        return;
                    }
                    String branch = ensureRepo(owner, repo, token);
                    ensureWorkflow(owner, repo, branch, token);
                    Result r = new Result();
                    r.total = 1;
                    r.ok = 1;
                    r.pass = true;
                    r.verdictText = "仓库可用：" + owner + "/" + repo;
                    cb.done(r);
                } catch (ApiEx e) {
                    cb.fail(mapError(e));
                } catch (Exception e) {
                    cb.fail("检查失败：" + e.getMessage());
                }
            }
        }).start();
    }
}
