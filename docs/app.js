(function () {
  "use strict";

  const DNS_HOST = "family.cloudflare-dns.com";

  // Auto-point all Download buttons directly to this repository's latest APK release on GitHub Pages.
  if (window.location.hostname.endsWith(".github.io")) {
    const owner = window.location.hostname.replace(".github.io", "");
    const repoSegment = window.location.pathname.split("/").filter(Boolean)[0];
    if (owner && repoSegment) {
      const releasesUrl = `https://github.com/${owner}/${repoSegment}/releases/latest`;
      const apkUrl = `${releasesUrl}/download/SteadyGuard.apk`;
      document.querySelectorAll("[data-download-apk]").forEach((el) => {
        el.href = apkUrl;
      });
      document.querySelectorAll("[data-releases-page]").forEach((el) => {
        el.href = releasesUrl;
      });
    }
  }

  function showCopied(msg) {
    const feedback = document.getElementById("copy-feedback");
    if (feedback) {
      feedback.textContent = msg;
      window.setTimeout(() => {
        if (feedback.textContent === msg) feedback.textContent = "";
      }, 3200);
    }
  }

  async function copyDns() {
    try {
      await navigator.clipboard.writeText(DNS_HOST);
      showCopied("Copied family.cloudflare-dns.com — paste into Settings → Private DNS.");
    } catch (_) {
      const temp = document.createElement("textarea");
      temp.value = DNS_HOST;
      temp.style.position = "fixed";
      temp.style.opacity = "0";
      document.body.appendChild(temp);
      temp.select();
      try {
        document.execCommand("copy");
        showCopied("Copied family.cloudflare-dns.com — paste into Settings → Private DNS.");
      } catch (__) {
        showCopied("Copy manually: " + DNS_HOST);
      }
      document.body.removeChild(temp);
    }
  }

  document.getElementById("basic-dns-btn")?.addEventListener("click", copyDns);
  document.getElementById("copy-dns-inline")?.addEventListener("click", copyDns);

  const brandGuides = {
    samsung: {
      name: "Samsung Galaxy (One UI)",
      dns: "Settings → Connections → More connection settings → Private DNS",
      dev: "Settings → About phone → Software information → tap Build number 7 times",
      wireless: "Settings → Developer options → Wireless debugging (toggle ON)",
      accounts: "Settings → Accounts and backup → Manage accounts (remove Google, Samsung, and any email accounts temporarily)",
      profiles: "Check Secure Folder & Work Profile: back up anything inside Secure Folder before removing it if Android says another user exists.",
    },
    pixel: {
      name: "Google Pixel (Stock Android)",
      dns: "Settings → Network & internet → Private DNS",
      dev: "Settings → About phone → tap Build number 7 times",
      wireless: "Settings → System → Developer options → Wireless debugging",
      accounts: "Settings → Passwords & accounts → remove accounts temporarily",
      profiles: "Settings → System → Users → delete Guest/extra users if present",
    },
    xiaomi: {
      name: "Xiaomi / Redmi / POCO (MIUI / HyperOS)",
      dns: "Settings → Connection & sharing → Private DNS",
      dev: "Settings → About phone → tap MIUI version (or OS version) 7 times",
      wireless: "Settings → Additional settings → Developer options → Wireless debugging",
      accounts: "Settings → Accounts & sync → remove Google & Mi accounts temporarily",
      profiles: "Also check Second Space and Dual Apps — delete them if Android says extra users exist (back up data first!).",
    },
    oneplus: {
      name: "OnePlus / OPPO / Realme (OxygenOS / ColorOS)",
      dns: "Settings → Connection & sharing → Private DNS",
      dev: "Settings → About device → Version → tap Build number 7 times",
      wireless: "Settings → System settings → Developer options → Wireless debugging",
      accounts: "Settings → Users & accounts → remove accounts temporarily",
      profiles: "Check System Cloner / App Cloner if Device Owner complains about extra users.",
    },
    motorola: {
      name: "Motorola",
      dns: "Settings → Network & internet → Private DNS",
      dev: "Settings → About phone → tap Build number 7 times",
      wireless: "Settings → System → Developer options → Wireless debugging",
      accounts: "Settings → Passwords & accounts → remove accounts temporarily",
      profiles: "Settings → System → Multiple users → remove extra profiles if present.",
    },
    huawei: {
      name: "Huawei / Honor",
      dns: "Settings → More connections → Private DNS",
      dev: "Settings → About phone → tap Build number 7 times",
      wireless: "Settings → System & updates → Developer options → Wireless debugging (Android 11+ builds only)",
      accounts: "Settings → Users & accounts → remove accounts temporarily",
      profiles: "Check PrivateSpace — remove only after backing up files stored inside it.",
    },
  };

  const panel = document.getElementById("brand-panel");
  const tabs = Array.from(document.querySelectorAll(".tab-btn"));

  function renderBrand(key) {
    const info = brandGuides[key];
    if (!info || !panel) return;
    panel.innerHTML = "";
    const title = document.createElement("h3");
    title.textContent = info.name;
    const dl = document.createElement("dl");
    [
      ["Private DNS", info.dns],
      ["Developer options", info.dev],
      ["Wireless debugging", info.wireless],
      ["Accounts", info.accounts],
      ["Extra profiles / clones", info.profiles],
    ].forEach(([term, desc]) => {
      const dt = document.createElement("dt");
      dt.textContent = term;
      const dd = document.createElement("dd");
      dd.textContent = desc;
      dl.appendChild(dt);
      dl.appendChild(dd);
    });
    panel.appendChild(title);
    panel.appendChild(dl);
  }

  tabs.forEach((btn) => {
    btn.addEventListener("click", () => {
      tabs.forEach((t) => {
        const active = t === btn;
        t.classList.toggle("active", active);
        t.setAttribute("aria-selected", String(active));
      });
      renderBrand(btn.dataset.brand);
    });
  });

  renderBrand("samsung");
})();
