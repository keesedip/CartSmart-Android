"use strict";

(function () {
  /* ---------------- Theme Toggle (System + LocalStorage) ---------------- */
  const root = document.documentElement;
  const themeBtn = document.getElementById("theme-toggle");
  const sunIcon = document.getElementById("icon-sun");
  const moonIcon = document.getElementById("icon-moon");

  function applyTheme(theme) {
    root.setAttribute("data-theme", theme);
    const isDark = theme === "dark";
    if (sunIcon && moonIcon) {
      sunIcon.style.display = isDark ? "block" : "none";
      moonIcon.style.display = isDark ? "none" : "block";
    }
    if (themeBtn) {
      themeBtn.setAttribute(
        "aria-label",
        isDark ? "Zum hellen Design wechseln" : "Zum dunklen Design wechseln"
      );
    }
  }

  const savedTheme = localStorage.getItem("cartsmart_web_theme");
  const prefersDark =
    window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(savedTheme || (prefersDark ? "dark" : "light"));

  if (themeBtn) {
    themeBtn.addEventListener("click", () => {
      const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
      localStorage.setItem("cartsmart_web_theme", next);
      applyTheme(next);
    });
  }

  /* ---------------- Mobile Navigation Drawer ---------------- */
  const menuBtn = document.getElementById("menu-toggle");
  const drawer = document.getElementById("mobile-drawer");
  if (menuBtn && drawer) {
    menuBtn.addEventListener("click", () => {
      const open = drawer.classList.toggle("open");
      menuBtn.setAttribute("aria-expanded", String(open));
    });
    drawer.querySelectorAll("a").forEach((link) => {
      link.addEventListener("click", () => {
        drawer.classList.remove("open");
        menuBtn.setAttribute("aria-expanded", "false");
      });
    });
  }

  /* ---------------- Dynamic Latest APK Release Lookup ---------------- */
  const RELEASES_FALLBACK = "https://github.com/keesedip/CartSmart-Android/releases/latest";
  const downloadButtons = document.querySelectorAll("[data-apk-download]");
  const releaseMetaEl = document.getElementById("release-meta");

  fetch("https://api.github.com/repos/keesedip/CartSmart-Android/releases/latest", {
    headers: { Accept: "application/vnd.github+json" },
  })
    .then((res) => (res.ok ? res.json() : null))
    .then((release) => {
      if (!release) return;
      const tag = release.tag_name || "";
      const apkAsset = Array.isArray(release.assets)
        ? release.assets.find((a) => a.name && a.name.toLowerCase().endsWith(".apk"))
        : null;

      if (apkAsset && apkAsset.browser_download_url) {
        downloadButtons.forEach((btn) => {
          btn.setAttribute("href", apkAsset.browser_download_url);
        });
      }
      if (releaseMetaEl) {
        const sizeMb =
          apkAsset && apkAsset.size
            ? ` · ${(apkAsset.size / (1024 * 1024)).toFixed(1).replace(".", ",")} MB`
            : "";
        const versionPart = tag ? `Aktuelles Release: ${tag}${sizeMb} · ` : "";
        releaseMetaEl.textContent = `${versionPart}Android 8.0+ · Signierte APK · Open Source (MIT)`;
      }
    })
    .catch(() => {
      downloadButtons.forEach((btn) => btn.setAttribute("href", RELEASES_FALLBACK));
    });

  /* ---------------- Interactive CartSmart Live-Demo ---------------- */
  const CATEGORIES = [
    {
      id: "Obst & Gemüse",
      icon: "🥦",
      color: "#22a06b",
      keywords: [
        "apfel", "äpfel", "banane", "tomate", "gurke", "salat", "avocado",
        "paprika", "kartoffel", "zwiebel", "möhre", "karotte", "brokkoli",
        "beeren", "erdbeere", "trauben", "zitrone", "orange", "knoblauch", "pilze",
      ],
    },
    {
      id: "Backwaren",
      icon: "🥖",
      color: "#c8862b",
      keywords: ["brot", "brötchen", "toast", "croissant", "baguette", "brezel", "kuchen"],
    },
    {
      id: "Kühlregal",
      icon: "🥛",
      color: "#2c82c9",
      keywords: [
        "milch", "hafermilch", "butter", "käse", "joghurt", "quark", "sahne",
        "eier", "ei", "mozzarella", "frischkäse", "parmesan", "tofu",
      ],
    },
    {
      id: "Fleisch & Fisch",
      icon: "🥩",
      color: "#cf4a4a",
      keywords: ["hackfleisch", "hähnchen", "lachs", "wurst", "schinken", "steak", "fisch", "salami"],
    },
    {
      id: "Vorrat",
      icon: "🍝",
      color: "#d97b29",
      keywords: ["nudeln", "pasta", "reis", "mehl", "zucker", "öl", "olivenöl", "pesto", "müsli", "haferflocken", "kaffee"],
    },
    {
      id: "Getränke",
      icon: "🥤",
      color: "#1e96a8",
      keywords: ["wasser", "saft", "cola", "bier", "wein", "tee", "limo", "sprudel"],
    },
    {
      id: "Drogerie & Haushalt",
      icon: "🫧",
      color: "#5b7c99",
      keywords: ["spülmaschinen", "tabs", "toilettenpapier", "klopapier", "shampoo", "zahnpasta", "seife", "waschmittel", "küchenrolle", "müllbeutel"],
    },
    {
      id: "Sonstiges",
      icon: "📦",
      color: "#6b7d75",
      keywords: [],
    },
  ];

  const PRODUCT_ICONS = [
    ["apfel", "🍎"], ["äpfel", "🍎"], ["banane", "🍌"], ["tomate", "🍅"],
    ["avocado", "🥑"], ["gurke", "🥒"], ["salat", "🥬"], ["paprika", "🫑"],
    ["kartoffel", "🥔"], ["brokkoli", "🥦"], ["möhre", "🥕"], ["karotte", "🥕"],
    ["zwiebel", "🧅"], ["knoblauch", "🧄"], ["zitrone", "🍋"], ["erdbeere", "🍓"],
    ["brot", "🍞"], ["baguette", "🥖"], ["brötchen", "🥐"], ["croissant", "🥐"], ["brezel", "🥨"],
    ["hafermilch", "🥛"], ["milch", "🥛"], ["butter", "🧈"], ["käse", "🧀"],
    ["mozzarella", "🧀"], ["eier", "🥚"], ["joghurt", "🥣"], ["sahne", "🥛"],
    ["hackfleisch", "🥩"], ["steak", "🥩"], ["hähnchen", "🍗"], ["lachs", "🐟"], ["fisch", "🐟"],
    ["nudeln", "🍝"], ["pasta", "🍝"], ["reis", "🍚"], ["kaffee", "☕"], ["pesto", "🫙"],
    ["wasser", "💧"], ["saft", "🧃"], ["bier", "🍺"], ["wein", "🍷"], ["tee", "🍵"],
    ["spülmaschinen", "🫧"], ["tabs", "🫧"], ["waschmittel", "🧺"], ["toilettenpapier", "🧻"],
    ["klopapier", "🧻"], ["zahnpasta", "🪥"], ["seife", "🧼"], ["shampoo", "🧴"],
  ];

  function parseQuantity(raw) {
    const trimmed = raw.trim();
    const prefix = trimmed.match(/^(\d+(?:[.,/]\d+)?\s*(?:kg|g|mg|l|ml|x|stk|stück|pack|pck|bund|dose|dosen|flaschen|fl)?)\s+(.+)$/i);
    if (prefix) {
      return { quantity: prefix[1].trim(), name: prefix[2].trim() };
    }
    const suffix = trimmed.match(/^(.+?)\s+(\d+(?:[.,/]\d+)?\s*(?:kg|g|l|ml|x|stk)?)$/i);
    if (suffix) {
      return { quantity: suffix[2].trim(), name: suffix[1].trim() };
    }
    return { quantity: "", name: trimmed };
  }

  function guessCategory(text) {
    const lower = text.toLowerCase();
    for (const cat of CATEGORIES) {
      if (cat.keywords.some((kw) => lower.includes(kw))) {
        return cat;
      }
    }
    return CATEGORIES[CATEGORIES.length - 1];
  }

  function resolveProductIcon(text, fallback) {
    const lower = text.toLowerCase();
    for (const [kw, icon] of PRODUCT_ICONS) {
      if (lower.includes(kw)) return icon;
    }
    return fallback || "🛒";
  }

  let demoCategorized = true;
  let nextId = 10;
  let demoItems = [
    { id: 1, summary: "500g Tomaten", inCart: false },
    { id: 2, summary: "2 Avocados", inCart: true },
    { id: 3, summary: "2 l Hafermilch", inCart: false },
    { id: 4, summary: "1 Baguette", inCart: false },
    { id: 5, summary: "Spülmaschinentabs", inCart: false },
  ];

  const demoInput = document.getElementById("demo-input");
  const demoForm = document.getElementById("demo-form");
  const demoCatPreview = document.getElementById("demo-cat-preview");
  const demoListArea = document.getElementById("demo-list-area");
  const demoCatToggle = document.getElementById("demo-cat-toggle");
  const demoProgressText = document.getElementById("demo-progress-text");
  const demoProgressBar = document.getElementById("demo-progress-bar");
  const demoDockBtn = document.getElementById("demo-dock-btn");

  function updatePreviewPill() {
    if (!demoInput || !demoCatPreview) return;
    const val = demoInput.value.trim();
    if (!val || !demoCategorized) {
      demoCatPreview.style.display = "none";
      return;
    }
    const cat = guessCategory(val);
    demoCatPreview.textContent = `${cat.icon} ${cat.id}`;
    demoCatPreview.style.display = "inline-block";
  }

  function renderDemo() {
    if (!demoListArea) return;
    const total = demoItems.length;
    const inCartCount = demoItems.filter((i) => i.inCart).length;

    if (demoProgressText) {
      demoProgressText.textContent =
        inCartCount > 0 ? `${inCartCount} / ${total}` : `${total} Artikel`;
    }
    if (demoProgressBar) {
      demoProgressBar.style.width = total > 0 ? `${Math.round((inCartCount / total) * 100)}%` : "0%";
    }
    if (demoDockBtn) {
      if (inCartCount > 0) {
        demoDockBtn.textContent = `Einkauf abschließen (${inCartCount})`;
        demoDockBtn.classList.add("checkout");
      } else {
        demoDockBtn.textContent =
          total === 0 ? "Demo zurücksetzen" : "Artikel oben hinzufügen oder antippen";
        demoDockBtn.classList.remove("checkout");
      }
    }
    if (demoCatToggle) {
      demoCatToggle.textContent = demoCategorized ? "Kategorien: An" : "Kategorien: Aus";
      demoCatToggle.classList.toggle("active", demoCategorized);
    }

    demoListArea.innerHTML = "";
    if (total === 0) {
      const empty = document.createElement("div");
      empty.className = "demo-group-card";
      empty.style.textAlign = "center";
      empty.style.padding = "26px 14px";
      empty.innerHTML =
        '<div style="font-size:1.8rem;margin-bottom:6px">🛒</div><strong>Alles erledigt!</strong><div style="font-size:0.82rem;color:var(--text-muted);margin-top:4px">Füge oben einen neuen Artikel hinzu oder tippe unten auf Zurücksetzen.</div>';
      demoListArea.appendChild(empty);
      return;
    }

    const groups = [];
    if (demoCategorized) {
      const byCat = new Map();
      demoItems.forEach((item) => {
        const cat = guessCategory(item.summary);
        if (!byCat.has(cat.id)) byCat.set(cat.id, { cat, items: [] });
        byCat.get(cat.id).items.push(item);
      });
      CATEGORIES.forEach((cat) => {
        if (byCat.has(cat.id)) groups.push(byCat.get(cat.id));
      });
    } else {
      groups.push({
        cat: { id: "Alle Artikel", icon: "🛒", color: "#1fa368" },
        items: [...demoItems],
      });
    }

    groups.forEach(({ cat, items }) => {
      const sorted = [...items].sort((a, b) => Number(a.inCart) - Number(b.inCart));
      const card = document.createElement("div");
      card.className = "demo-group-card";

      if (demoCategorized) {
        const header = document.createElement("div");
        header.className = "demo-group-header";
        const checkedInGroup = sorted.filter((i) => i.inCart).length;
        const badge = checkedInGroup > 0 ? `${checkedInGroup}/${sorted.length}` : `${sorted.length}`;
        header.innerHTML = `
          <div class="demo-group-title">
            <span class="demo-group-bar" style="background:${cat.color}"></span>
            <span>${cat.id}</span>
          </div>
          <span class="demo-group-count">${badge}</span>
        `;
        card.appendChild(header);
      }

      sorted.forEach((item) => {
        const parsed = parseQuantity(item.summary);
        const icon = resolveProductIcon(item.summary, demoCategorized ? cat.icon : "🛒");
        const row = document.createElement("div");
        row.className = `demo-item-row${item.inCart ? " in-cart" : ""}`;
        row.setAttribute("role", "button");
        row.setAttribute("tabindex", "0");

        const check = document.createElement("span");
        check.className = "demo-check";
        check.textContent = item.inCart ? "✓" : "";

        const tile = document.createElement("span");
        tile.className = "demo-icon-tile";
        tile.textContent = icon;

        const main = document.createElement("div");
        main.className = "demo-item-main";

        const nameEl = document.createElement("span");
        nameEl.className = "demo-item-name";
        nameEl.textContent = parsed.name || item.summary;
        main.appendChild(nameEl);

        if (parsed.quantity) {
          const qty = document.createElement("span");
          qty.className = "demo-qty-pill";
          qty.textContent = parsed.quantity;
          main.appendChild(qty);
        }

        const grip = document.createElement("span");
        grip.className = "demo-grip";
        grip.setAttribute("aria-hidden", "true");
        grip.textContent = "⋮⋮";

        row.append(check, tile, main, grip);

        const toggle = () => {
          item.inCart = !item.inCart;
          renderDemo();
        };
        row.addEventListener("click", toggle);
        row.addEventListener("keydown", (e) => {
          if (e.key === "Enter" || e.key === " ") {
            e.preventDefault();
            toggle();
          }
        });

        card.appendChild(row);
      });

      demoListArea.appendChild(card);
    });
  }

  function addDemoItem(text) {
    const clean = text.trim();
    if (!clean) return;
    const exists = demoItems.find(
      (i) => i.summary.toLowerCase() === clean.toLowerCase()
    );
    if (exists) {
      exists.inCart = false;
    } else {
      demoItems.unshift({ id: nextId++, summary: clean, inCart: false });
    }
    if (demoInput) demoInput.value = "";
    updatePreviewPill();
    renderDemo();
  }

  if (demoInput) {
    demoInput.addEventListener("input", updatePreviewPill);
  }
  if (demoForm) {
    demoForm.addEventListener("submit", (e) => {
      e.preventDefault();
      if (demoInput) addDemoItem(demoInput.value);
    });
  }
  if (demoCatToggle) {
    demoCatToggle.addEventListener("click", () => {
      demoCategorized = !demoCategorized;
      updatePreviewPill();
      renderDemo();
    });
  }
  if (demoDockBtn) {
    demoDockBtn.addEventListener("click", () => {
      const inCartCount = demoItems.filter((i) => i.inCart).length;
      if (inCartCount > 0) {
        demoItems = demoItems.filter((i) => !i.inCart);
        renderDemo();
      } else if (demoItems.length === 0) {
        demoItems = [
          { id: nextId++, summary: "500g Tomaten", inCart: false },
          { id: nextId++, summary: "2 Avocados", inCart: true },
          { id: nextId++, summary: "2 l Hafermilch", inCart: false },
          { id: nextId++, summary: "1 Baguette", inCart: false },
          { id: nextId++, summary: "Spülmaschinentabs", inCart: false },
        ];
        renderDemo();
      } else if (demoInput) {
        demoInput.focus();
      }
    });
  }

  document.querySelectorAll("[data-demo-chip]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const text = btn.getAttribute("data-demo-chip");
      if (text) addDemoItem(text);
    });
  });

  renderDemo();

  /* ---------------- Subtle Scroll Reveal ---------------- */
  if ("IntersectionObserver" in window) {
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12 }
    );
    document.querySelectorAll(".reveal").forEach((el) => observer.observe(el));
  } else {
    document.querySelectorAll(".reveal").forEach((el) => el.classList.add("visible"));
  }
})();
