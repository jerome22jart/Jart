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
      name: "Samsung Galaxy (One UI / Android 16)",
      restricted: "Settings → Apps → SteadyGuard → tap ⋮ (top-right) → Allow restricted settings",
      accessibility: "Settings → Accessibility → Installed apps → SteadyGuard Blocker → ON",
      dns: "Settings → Connections → More connection settings → Private DNS → family.cloudflare-dns.com",
      updates: "Software updates & Factory data reset stay completely open and are never blocked.",
    },
    pixel: {
      name: "Google Pixel (Android 16)",
      restricted: "Settings → Apps → SteadyGuard → tap ⋮ (top-right) → Allow restricted settings",
      accessibility: "Settings → Accessibility → Downloaded apps → SteadyGuard Blocker → ON",
      dns: "Settings → Network & internet → Private DNS → family.cloudflare-dns.com",
      updates: "System updates & Factory reset stay completely open.",
    },
    xiaomi: {
      name: "Xiaomi / Redmi / POCO (HyperOS)",
      restricted: "Settings → Apps → Manage apps → SteadyGuard → ⋮ → Allow restricted settings",
      accessibility: "Settings → Additional settings → Accessibility → Downloaded apps → SteadyGuard Blocker → ON",
      dns: "Settings → Connection & sharing → Private DNS → family.cloudflare-dns.com",
      updates: "Updates & Factory reset stay completely open.",
    },
    oneplus: {
      name: "OnePlus / OPPO / Realme (OxygenOS / ColorOS)",
      restricted: "Settings → Apps → App management → SteadyGuard → ⋮ → Allow restricted settings",
      accessibility: "Settings → Accessibility & convenience → Accessibility → Downloaded apps → SteadyGuard Blocker → ON",
      dns: "Settings → Connection & sharing → Private DNS → family.cloudflare-dns.com",
      updates: "Updates & Factory reset stay completely open.",
    },
    motorola: {
      name: "Motorola",
      restricted: "Settings → Apps → SteadyGuard → tap ⋮ (top-right) → Allow restricted settings",
      accessibility: "Settings → Accessibility → Downloaded apps → SteadyGuard Blocker → ON",
      dns: "Settings → Network & internet → Private DNS → family.cloudflare-dns.com",
      updates: "Updates & Factory reset stay completely open.",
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
      ["Restricted settings", info.restricted],
      ["Accessibility", info.accessibility],
      ["Private DNS", info.dns],
      ["Safety note", info.updates],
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
