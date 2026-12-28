<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Roi TV — إعداد مشغّل IPTV</title>
  <style>
    :root {
      --bg-top: #141021;
      --bg-bottom: #0a090f;
      --card: #1a1628;
      --surface: #120f1d;
      --border: #2d2742;
      --violet: #8e52c4;
      --violet-light: #a975db;
      --lavender: #ede6f9;
      --muted: #b3adc2;
      --error: #ff6e6e;
      --ok: #34d399;
      --ok-bg: rgba(16, 185, 129, 0.14);
      --ok-bd: rgba(52, 211, 153, 0.45);
    }
    * { box-sizing: border-box; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Tahoma, sans-serif; }
    body {
      margin: 0;
      min-height: 100vh;
      background: linear-gradient(180deg, var(--bg-top), var(--bg-bottom));
      color: #fff;
      display: flex;
      align-items: flex-start;
      justify-content: center;
      padding: 20px 16px 40px;
    }
    .card {
      width: 100%;
      max-width: 480px;
      background: var(--card);
      border: 1px solid var(--border);
      border-radius: 20px;
      padding: 22px;
      box-shadow: 0 22px 60px rgba(0, 0, 0, 0.48);
    }
    .brand {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      margin-bottom: 16px;
    }
    .brand-left { display: flex; align-items: center; gap: 12px; }
    .badge {
      width: 42px;
      height: 42px;
      border-radius: 11px;
      background: var(--lavender);
      color: #724ba6;
      display: flex;
      align-items: center;
      justify-content: center;
      font-weight: 800;
      font-family: Georgia, serif;
      font-size: 17px;
      flex-shrink: 0;
    }
    h1 { margin: 0; font-size: 19px; }
    .sub { color: var(--muted); font-size: 12px; margin-top: 2px; }
    .code-pill {
      padding: 6px 10px;
      border-radius: 9px;
      background: var(--surface);
      border: 1px solid var(--border);
      color: var(--violet-light);
      font-size: 12px;
      font-weight: 700;
      white-space: nowrap;
    }
    .tabs {
      display: flex;
      gap: 8px;
      margin-bottom: 14px;
      background: var(--surface);
      padding: 4px;
      border-radius: 12px;
      border: 1px solid var(--border);
    }
    .tab {
      flex: 1;
      padding: 10px;
      border-radius: 9px;
      border: none;
      background: transparent;
      color: var(--muted);
      font-size: 14px;
      font-weight: 600;
      cursor: pointer;
    }
    .tab.active { background: var(--violet); color: #fff; }
    label { display: block; font-size: 12.5px; color: var(--lavender); margin: 11px 0 5px; font-weight: 600; }
    input[type="text"], input[type="url"], input[type="password"] {
      width: 100%;
      padding: 12px 13px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: var(--surface);
      color: #fff;
      font-size: 14px;
      outline: none;
    }
    input:focus { border-color: var(--violet-light); }
    .row-2 { display: flex; gap: 10px; }
    .row-2 > div { flex: 1; }
    .fmt-row {
      display: flex;
      gap: 8px;
      margin-top: 6px;
    }
    .fmt-btn {
      flex: 1;
      padding: 9px;
      border-radius: 9px;
      border: 1px solid var(--border);
      background: var(--surface);
      color: var(--muted);
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
    }
    .fmt-btn.active {
      border-color: var(--violet-light);
      background: rgba(142, 82, 196, 0.25);
      color: #fff;
    }
    .btn {
      width: 100%;
      margin-top: 14px;
      padding: 12.5px;
      border: none;
      border-radius: 12px;
      font-size: 14.5px;
      font-weight: 700;
      cursor: pointer;
    }
    .btn:disabled { opacity: 0.55; cursor: not-allowed; }
    .btn-test {
      background: #251e3b;
      color: var(--lavender);
      border: 1px solid var(--border);
    }
    .btn-submit {
      background: var(--violet);
      color: #fff;
    }
    .status-box {
      margin-top: 12px;
      padding: 11px 13px;
      border-radius: 11px;
      font-size: 13px;
      line-height: 1.55;
      background: var(--ok-bg);
      border: 1px solid var(--ok-bd);
      color: #a7f3d0;
    }
    .status-box.err {
      background: rgba(255, 110, 110, 0.12);
      border-color: rgba(255, 110, 110, 0.45);
      color: #fecaca;
    }
    .cats-section {
      margin-top: 16px;
      padding-top: 14px;
      border-top: 1px solid var(--border);
    }
    .cats-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      margin: 8px 0;
      font-size: 12.5px;
      color: var(--muted);
    }
    .cats-actions { display: flex; gap: 10px; }
    .link-btn {
      background: none;
      border: none;
      color: var(--violet-light);
      font-size: 12.5px;
      font-weight: 700;
      cursor: pointer;
      padding: 0;
    }
    .cats-list {
      max-height: 240px;
      overflow-y: auto;
      border: 1px solid var(--border);
      border-radius: 11px;
      background: var(--surface);
      padding: 6px;
    }
    .cat-item {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 9px 10px;
      border-radius: 8px;
      cursor: pointer;
      font-size: 13.5px;
      color: var(--lavender);
    }
    .cat-item:hover { background: rgba(142, 82, 196, 0.16); }
    .cat-item input { width: 17px; height: 17px; accent-color: var(--violet); margin: 0; flex-shrink: 0; }
    .msg { margin-top: 12px; font-size: 13px; text-align: center; min-height: 18px; line-height: 1.5; }
    .msg.err { color: var(--error); }
    .msg.ok { color: var(--ok); }
    .hidden { display: none; }
    .hint { font-size: 11.5px; color: var(--muted); margin-top: 8px; line-height: 1.5; }
  </style>
</head>
<body>
  <div class="card">
    <div class="brand">
      <div class="brand-left">
        <div class="badge">Roi</div>
        <div>
          <h1>إعداد مشغّل IPTV</h1>
          <div class="sub">اختبر الاشتراك واختر تصنيفاتك وأرسلها للتلفزيون</div>
        </div>
      </div>
      <div id="codePill" class="code-pill">—</div>
    </div>

    <div class="tabs">
      <button class="tab active" id="tabXtream" type="button">Xtream Codes</button>
      <button class="tab" id="tabM3u" type="button">تفعيل الإضافة</button>
    </div>

    <form id="iptvForm">
      <div id="xtreamFields">
        <label for="xtreamHost">رابط السيرفر</label>
        <input id="xtreamHost" type="url" placeholder="http://server.com:8080" dir="ltr" />
        <div class="row-2">
          <div>
            <label for="xtreamUser">اسم المستخدم</label>
            <input id="xtreamUser" type="text" placeholder="username" dir="ltr" />
          </div>
          <div>
            <label for="xtreamPass">كلمة المرور</label>
            <input id="xtreamPass" type="password" placeholder="password" dir="ltr" />
          </div>
        </div>
      </div>

      <div id="m3uFields" class="hidden">
        <label for="m3uUrl">رابط الإضافة (manifest.json)</label>
        <input id="m3uUrl" type="url" placeholder="https://example.com/.../manifest.json" dir="ltr" />
        <div class="hint" style="margin-top:6px;text-align:right">أدخل رابط manifest.json لأي إضافة Stremio/Nuvio وسيتم تفعيلها وإضافتها تلقائياً للتطبيق (مستقلة عن IPTV).</div>
      </div>

      <label>صيغة التشغيل المفضّلة</label>
      <div class="fmt-row">
        <button type="button" class="fmt-btn active" id="fmtHls">HLS (.m3u8) — أسرع للتلفزيون</button>
        <button type="button" class="fmt-btn" id="fmtTs">TS (.ts)</button>
      </div>

      <button class="btn btn-test" id="testBtn" type="button">اختبار الاتصال وجلب التصنيفات</button>
      <div id="statusBox" class="status-box hidden"></div>

      <div id="catsSection" class="cats-section hidden">
        <label for="catSearch">التصنيفات (اختياري)</label>
        <input id="catSearch" type="text" placeholder="ابحث عن تصنيف..." />
        <div class="cats-head">
          <span id="catsCount">لم يتم تحديد تصنيف — ستظهر كلها</span>
          <div class="cats-actions">
            <button type="button" class="link-btn" id="selectAllBtn">تحديد الكل</button>
            <button type="button" class="link-btn" id="clearCatsBtn">مسح</button>
          </div>
        </div>
        <div id="catsList" class="cats-list"></div>
      </div>

      <button class="btn btn-submit" id="submitBtn" type="submit">إرسال إلى التلفزيون</button>
      <div class="msg" id="msg"></div>
      <div class="hint">ملاحظة: Roi TV هو مشغّل فقط ولا يوفّر قنوات. استخدم فقط قوائم وروابط مصرّح بها.</div>
    </form>
  </div>

  <script>
    const SUPABASE_URL = "https://sxkxcxaxlotkuqysndll.supabase.co";
    const SUPABASE_ANON_KEY = "sb_publishable_HoYD4ILZo5Ut_ofHCgGe3A_0Jejngfd";

    const params = new URLSearchParams(window.location.search);
    const code = (params.get("code") || "").trim();
    const codePill = document.getElementById("codePill");
    const msg = document.getElementById("msg");
    const statusBox = document.getElementById("statusBox");
    const testBtn = document.getElementById("testBtn");
    const submitBtn = document.getElementById("submitBtn");
    const catsSection = document.getElementById("catsSection");
    const catsList = document.getElementById("catsList");
    const catsCount = document.getElementById("catsCount");
    const catSearch = document.getElementById("catSearch");

    codePill.textContent = code ? code : "بدون رمز";

    let mode = "xtream";
    let format = "hls";
    let categories = []; // { id, name }
    const selected = new Set();

    const tabXtream = document.getElementById("tabXtream");
    const tabM3u = document.getElementById("tabM3u");
    const xtreamFields = document.getElementById("xtreamFields");
    const m3uFields = document.getElementById("m3uFields");
    const fmtHls = document.getElementById("fmtHls");
    const fmtTs = document.getElementById("fmtTs");

    function resetTest() {
      statusBox.classList.add("hidden");
      catsSection.classList.add("hidden");
      categories = [];
      selected.clear();
      catsList.innerHTML = "";
    }

    const fmtSection = fmtHls.parentElement;
    const fmtLabel = fmtSection.previousElementSibling;
    tabXtream.onclick = () => {
      mode = "xtream";
      tabXtream.classList.add("active");
      tabM3u.classList.remove("active");
      xtreamFields.classList.remove("hidden");
      m3uFields.classList.add("hidden");
      fmtSection.classList.remove("hidden");
      if (fmtLabel) fmtLabel.classList.remove("hidden");
      testBtn.textContent = "اختبار الاتصال وجلب التصنيفات";
      submitBtn.textContent = "إرسال إلى التلفزيون";
      resetTest();
    };
    tabM3u.onclick = () => {
      mode = "addon";
      tabM3u.classList.add("active");
      tabXtream.classList.remove("active");
      m3uFields.classList.remove("hidden");
      xtreamFields.classList.add("hidden");
      fmtSection.classList.add("hidden");
      if (fmtLabel) fmtLabel.classList.add("hidden");
      testBtn.textContent = "فحص رابط الإضافة (manifest.json)";
      submitBtn.textContent = "تفعيل وإرسال الإضافة للتلفزيون";
      resetTest();
    };
    fmtHls.onclick = () => {
      format = "hls";
      fmtHls.classList.add("active");
      fmtTs.classList.remove("active");
    };
    fmtTs.onclick = () => {
      format = "ts";
      fmtTs.classList.add("active");
      fmtHls.classList.remove("active");
    };

    function showMsg(text, type) {
      msg.textContent = text;
      msg.className = "msg " + (type || "");
    }
    function showStatus(text, isErr) {
      statusBox.textContent = text;
      statusBox.className = "status-box" + (isErr ? " err" : "");
    }

    function normalizeHost(raw) {
      let h = raw.trim().replace(/\/+$/, "");
      if (h && !/^https?:\/\//i.test(h)) h = "http://" + h;
      return h;
    }

    function updateCount() {
      catsCount.textContent = selected.size === 0
        ? `لم يتم تحديد تصنيف — ستظهر كلها (${categories.length})`
        : `تم اختيار ${selected.size} من ${categories.length} تصنيف`;
    }

    function renderCats() {
      const q = catSearch.value.trim().toLowerCase();
      catsList.innerHTML = "";
      const list = categories.filter(c => !q || c.name.toLowerCase().includes(q));
      for (const c of list) {
        const row = document.createElement("label");
        row.className = "cat-item";
        const cb = document.createElement("input");
        cb.type = "checkbox";
        cb.checked = selected.has(c.id);
        cb.onchange = () => {
          if (cb.checked) selected.add(c.id);
          else selected.delete(c.id);
          updateCount();
        };
        const span = document.createElement("span");
        span.textContent = c.name;
        row.appendChild(cb);
        row.appendChild(span);
        catsList.appendChild(row);
      }
      updateCount();
    }

    catSearch.oninput = renderCats;
    document.getElementById("selectAllBtn").onclick = () => {
      const q = catSearch.value.trim().toLowerCase();
      categories.filter(c => !q || c.name.toLowerCase().includes(q)).forEach(c => selected.add(c.id));
      renderCats();
    };
    document.getElementById("clearCatsBtn").onclick = () => {
      selected.clear();
      renderCats();
    };

    testBtn.onclick = async () => {
      showMsg("");
      resetTest();
      testBtn.disabled = true;
      testBtn.textContent = "جاري الفحص...";
      try {
        if (mode === "xtream") {
          const host = normalizeHost(document.getElementById("xtreamHost").value);
          const user = document.getElementById("xtreamUser").value.trim();
          const pass = document.getElementById("xtreamPass").value;
          if (!host || !user || !pass) throw new Error("أكمل جميع بيانات Xtream أولاً.");

          const eu = encodeURIComponent(user);
          const ep = encodeURIComponent(pass);
          const infoRes = await fetch(`${host}/player_api.php?username=${eu}&password=${ep}`);
          if (!infoRes.ok) throw new Error(`السيرفر رفض الطلب (HTTP ${infoRes.status}).`);
          const info = await infoRes.json();
          const ui = info && info.user_info;
          if (!ui || String(ui.auth) === "0") throw new Error("بيانات الدخول غير صحيحة أو الاشتراك غير فعّال.");

          const exp = ui.exp_date && Number(ui.exp_date) > 0
            ? new Date(Number(ui.exp_date) * 1000).toISOString().slice(0, 10)
            : "غير محدد";
          const active = ui.active_cons ?? "0";
          const maxC = ui.max_connections ?? "؟";

          const catRes = await fetch(`${host}/player_api.php?username=${eu}&password=${ep}&action=get_live_categories`);
          const catJson = catRes.ok ? await catRes.json() : [];
          categories = Array.isArray(catJson)
            ? catJson.map(c => ({ id: String(c.category_id || "").trim(), name: String(c.category_name || "").trim() }))
                .filter(c => c.id && c.name)
            : [];

          showStatus(`متصل! الحالة: ${ui.status || "Active"} · الانتهاء: ${exp} · الاتصالات: ${active}/${maxC} · التصنيفات: ${categories.length}`);
          if (categories.length) {
            catsSection.classList.remove("hidden");
            renderCats();
          }
        } else {
          let url = document.getElementById("m3uUrl").value.trim();
          if (!url) throw new Error("أدخل رابط manifest.json أولاً.");
          if (!/^https?:\/\//i.test(url)) url = "https://" + url;
          if (!url.toLowerCase().includes("manifest.json")) {
            url = url.replace(/\/+$/, "") + "/manifest.json";
          }
          const res = await fetch(url);
          if (!res.ok) throw new Error(`تعذّر فتح الإضافة (HTTP ${res.status}).`);
          const data = await res.json();
          if (!data || !data.id || !data.name) {
            throw new Error("الرابط لا يحتوي ملف manifest.json صالح.");
          }
          const catCount = Array.isArray(data.catalogs) ? data.catalogs.length : 0;
          showStatus(`الإضافة صالحة! الاسم: ${data.name} · الإصدار: ${data.version || "—"} · الكتالوجات: ${catCount}`);
        }
      } catch (err) {
        const extra = (location.protocol === "https:" && /^http:\/\//i.test(document.getElementById("xtreamHost").value.trim() || document.getElementById("m3uUrl").value.trim())) ? " (المتصفح يمنع فحص روابط http من صفحة https — تقدر تضغط إرسال للتلفزيون مباشرة)" : ""; showStatus("فشل الاتصال: " + err.message + extra, true);
      } finally {
        testBtn.disabled = false;
        testBtn.textContent = mode === "addon" ? "فحص رابط الإضافة (manifest.json)" : "اختبار الاتصال وجلب التصنيفات";
      }
    };

    document.getElementById("iptvForm").onsubmit = async (e) => {
      e.preventDefault();
      if (!code) return showMsg("افتح الصفحة عن طريق مسح الباركود من التلفزيون.", "err");

      let finalUrl = "";
      const catsParam = selected.size > 0
        ? `&roi_cats=${encodeURIComponent(Array.from(selected).join(","))}`
        : "";

      if (mode === "addon") {
        let addonUrl = document.getElementById("m3uUrl").value.trim();
        if (!addonUrl) return showMsg("أدخل رابط الإضافة (manifest.json) أولاً.", "err");
        if (!/^https?:\/\//i.test(addonUrl)) addonUrl = "https://" + addonUrl;
        finalUrl = "roi-addon:" + addonUrl;
      } else {
        const host = normalizeHost(document.getElementById("xtreamHost").value);
        const user = document.getElementById("xtreamUser").value.trim();
        const pass = document.getElementById("xtreamPass").value;
        if (!host || !user || !pass) return showMsg("أكمل جميع بيانات Xtream.", "err");
        const out = format === "hls" ? "m3u8" : "ts";
        finalUrl = `${host}/get.php?username=${encodeURIComponent(user)}&password=${encodeURIComponent(pass)}&type=m3u_plus&output=${out}${catsParam}`;
      }

      submitBtn.disabled = true;
      showMsg("جاري الإرسال إلى التلفزيون...");

      try {
        const res = await fetch(`${SUPABASE_URL}/rest/v1/rpc/roi_submit_iptv_qr`, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "apikey": SUPABASE_ANON_KEY,
            "Authorization": "Bearer " + SUPABASE_ANON_KEY
          },
          body: JSON.stringify({
            p_code: code,
            p_m3u_url: finalUrl
          })
        });
        if (!res.ok) {
          const errText = await res.text();
          throw new Error(errText || ("HTTP " + res.status));
        }
        showMsg("تم الإرسال بنجاح! شوف شاشة التلفزيون الحين.", "ok");
      } catch (err) {
        showMsg("تعذّر الإرسال: " + err.message, "err");
      } finally {
        submitBtn.disabled = false;
      }
    };
  </script>
</body>
</html>
