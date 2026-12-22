/* Currents of Trade Wiki — Static Single-Page MediaWiki App */
(() => {
  "use strict";

  let DATA = null;
  let I18N = null;
  let CURRENT_LANG = "en_us";
  let SEARCH_INDEX = [];
  let RECIPES_BY_RESULT = new Map();
  let RECIPES_BY_ING = new Map();

  const REGIONS = ["arid", "cold", "tropical", "temperate"];
  const MARKET_EVENTS = [
    "calm_seas",
    "spice_shortage",
    "silk_porcelain_boom",
    "tea_cacao_craze",
    "wholesale_surge",
    "livestock_festival"
  ];
  const SPECIALIZATIONS = ["free_port", "guild_depot", "royal_drydock"];
  const RANKS = ["deckhand", "quartermaster", "merchant_captain", "admiral"];

  /* Helpers */
  function esc(str) {
    return String(str ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function stripMcFormat(str) {
    return String(str ?? "").replace(/§[0-9a-fk-or]/gi, "").trim();
  }

  function ui(key) {
    const bag = I18N.ui[CURRENT_LANG] || I18N.ui.en_us;
    return bag[key] !== undefined ? bag[key] : (I18N.ui.en_us[key] ?? key);
  }

  function guide(key) {
    const bag = (I18N.ui[CURRENT_LANG] && I18N.ui[CURRENT_LANG].guides) || I18N.ui.en_us.guides;
    return bag[key] !== undefined ? bag[key] : I18N.ui.en_us.guides[key];
  }

  function mlang(key, fallback = "") {
    const cur = DATA.mod_langs[CURRENT_LANG] || DATA.mod_langs.en_us;
    const raw = cur[key] !== undefined ? cur[key] : (DATA.mod_langs.en_us[key] ?? fallback);
    return stripMcFormat(raw);
  }

  function iconPath(fullId) {
    if (!fullId) return "";
    const clean = fullId.replace(/^#/, "");
    const parts = clean.includes(":") ? clean.split(":") : ["currents_of_trade", clean];
    const ns = parts[0];
    const nm = parts[1];
    const prefix = ns === "currents_of_trade" ? "cot_" : "mc_";
    return `assets/icons/${prefix}${nm}.png?v=3`;
  }

  function itemName(fullId, langOverride = null) {
    if (!fullId) return "";
    const lc = langOverride || CURRENT_LANG;
    const vmap = (DATA.vanilla_names && DATA.vanilla_names[lc]) || (DATA.vanilla_names && DATA.vanilla_names.en_us) || {};
    if (fullId.startsWith("#")) {
      return vmap[fullId] || fullId;
    }
    const parts = fullId.includes(":") ? fullId.split(":") : ["currents_of_trade", fullId];
    const [ns, id] = parts;
    if (ns === "currents_of_trade") {
      const langObj = DATA.mod_langs[lc] || DATA.mod_langs.en_us;
      const enObj = DATA.mod_langs.en_us;
      const keys = [
        `item.currents_of_trade.${id}`,
        `block.currents_of_trade.${id}`,
        `entity.currents_of_trade.${id}`
      ];
      for (const k of keys) {
        if (langObj[k]) return stripMcFormat(langObj[k]);
      }
      for (const k of keys) {
        if (enObj[k]) return stripMcFormat(enObj[k]);
      }
      if (id === "captains_almanac") {
        return stripMcFormat(langObj["patchouli.currents_of_trade.book_name"] || enObj["patchouli.currents_of_trade.book_name"] || "Captain's Almanac");
      }
      return id.replace(/_/g, " ").replace(/\b\w/g, c => c.toUpperCase());
    }
    return vmap[fullId] || id.replace(/_/g, " ").replace(/\b\w/g, c => c.toUpperCase());
  }

  function localizePrice(str) {
    if (!str || str === "-") return "—";
    const dbl = guide("doubloon_short") || "Dbl";
    return String(str)
      .replace(/\bDbl\b/g, dbl)
      .replace(/\bDoubloons\b/g, dbl)
      .replace(/\bEm\b/g, itemName("minecraft:emerald"))
      .replace(/\bCrate:/g, itemName("currents_of_trade:salt_crate") + ":")
      .replace(/\(Sailor\)/g, `(${mlang("entity.currents_of_trade.wandering_sailor", "Sailor")})`);
  }

  function commodityEffect(c) {
    const effects = guide("commodity_effects") || {};
    return effects[c.id] || "";
  }

  function pageHrefForModId(id) {
    if (DATA.ships.some(s => s.id === id)) return `#Ship:${id}`;
    if (DATA.blocks.some(b => b.id === id)) return `#Block:${id}`;
    if (DATA.commodities.some(c => c.id === id)) return `#Item:${id}`;
    if (DATA.tools.some(t => t.id === id)) return `#Item:${id}`;
    return null;
  }

  function itemHref(fullId) {
    if (!fullId || fullId.startsWith("#")) return null;
    if (fullId.startsWith("currents_of_trade:")) {
      return pageHrefForModId(fullId.split(":")[1]);
    }
    return null;
  }

  function renderItemLink(fullId) {
    const name = itemName(fullId);
    const href = itemHref(fullId);
    const img = `<img src="${esc(iconPath(fullId))}" alt="" class="pixel-icon" loading="lazy">`;
    if (href) {
      return `<a href="${esc(href)}" class="item-link">${img}<span>${esc(name)}</span></a>`;
    }
    return `<span class="item-link">${img}<span>${esc(name)}</span></span>`;
  }

  function regionPill(reg) {
    if (!reg) return "—";
    const lbl = mlang(`region.currents_of_trade.${reg}`, ui(`region_${reg}`));
    return `<span class="region-pill region-${esc(reg)}">${esc(lbl)}</span>`;
  }

  function getModJeiAndTooltips(id) {
    const lines = [];
    const seen = new Set();
    const pushClean = (raw) => {
      if (!raw) return;
      const clean = stripMcFormat(raw);
      if (!clean || clean.includes("%s") || clean.includes("%d") || clean.includes("%1$")) return;
      if (seen.has(clean.toLowerCase())) return;
      seen.add(clean.toLowerCase());
      lines.push(clean);
    };

    const jeiKey = `jei.currents_of_trade.info.${id}`;
    pushClean(mlang(jeiKey));

    const langObj = DATA.mod_langs[CURRENT_LANG] || DATA.mod_langs.en_us;
    const enObj = DATA.mod_langs.en_us;
    const allKeys = Object.keys(enObj).filter(k =>
      k === `tooltip.currents_of_trade.${id}` ||
      k.startsWith(`tooltip.currents_of_trade.${id}.`) ||
      k.startsWith(`tooltip.currents_of_trade.${id}_`)
    );
    allKeys.sort();
    for (const k of allKeys) {
      pushClean(langObj[k] || enObj[k]);
    }
    return lines;
  }

  /* Crafting Grid Renderer */
  function renderRecipeCard(rec) {
    const resultName = itemName(rec.result);
    const resultHref = itemHref(rec.result);
    const typeLabel = rec.shapeless ? ui("shapeless") : ui("shaped");
    const badge = rec.optional_mod ? `<span class="mc-recipe-tag">${esc(ui("optional_patchouli"))}</span>` : `<span class="mc-recipe-tag">${esc(typeLabel)}</span>`;

    const slotsHtml = rec.grid.map(cell => {
      if (!cell) return `<div class="mc-slot"></div>`;
      const name = itemName(cell);
      const href = itemHref(cell);
      const sub = cell.startsWith("#") ? cell : cell;
      const img = `<img src="${esc(iconPath(cell))}" alt="${esc(name)}" loading="lazy">`;
      const inner = href ? `<a href="${esc(href)}">${img}</a>` : img;
      return `<div class="mc-slot" data-tt-title="${esc(name)}" data-tt-sub="${esc(sub)}">${inner}</div>`;
    }).join("");

    const outImg = `<img src="${esc(iconPath(rec.result))}" alt="${esc(resultName)}" loading="lazy">`;
    const outInner = resultHref ? `<a href="${esc(resultHref)}">${outImg}</a>` : outImg;
    const countHtml = rec.count > 1 ? `<span class="mc-stack-count">${rec.count}</span>` : "";

    return `
      <div class="mc-recipe-card">
        <div class="mc-recipe-header">
          <span>${resultHref ? `<a href="${esc(resultHref)}" style="color:#222">${esc(resultName)}</a>` : esc(resultName)}</span>
          ${badge}
        </div>
        <div class="mc-crafting-row">
          <div class="mc-grid-3x3">${slotsHtml}</div>
          <div class="mc-arrow">&#10142;</div>
          <div class="mc-slot mc-slot-output" data-tt-title="${esc(resultName)}" data-tt-sub="${esc(rec.result)}">
            ${outInner}${countHtml}
          </div>
        </div>
      </div>`;
  }

  function renderRecipesForItem(fullId) {
    const makeRecs = RECIPES_BY_RESULT.get(fullId) || [];
    const useRecs = RECIPES_BY_ING.get(fullId) || [];
    let html = "";
    if (makeRecs.length) {
      html += `<h2 id="crafting">${esc(ui("sec_crafting"))}</h2>`;
      html += `<div class="recipes-grid">${makeRecs.map(renderRecipeCard).join("")}</div>`;
    }
    if (useRecs.length) {
      html += `<h2 id="used-in">${esc(ui("sec_used_in"))}</h2>`;
      html += `<div class="recipes-grid">${useRecs.map(renderRecipeCard).join("")}</div>`;
    }
    return html;
  }

  function renderInfobox(title, iconId, rows) {
    const trs = rows
      .filter(r => r && r[1] !== undefined && r[1] !== null && r[1] !== "")
      .map(([k, v]) => `<tr><th>${esc(k)}</th><td>${v}</td></tr>`)
      .join("");
    return `
      <aside class="infobox">
        <div class="infobox-title">${esc(title)}</div>
        <div class="infobox-image">
          <img src="${esc(iconPath(iconId))}" alt="${esc(title)}" class="pixel-icon">
        </div>
        <table class="infobox-table"><tbody>${trs}</tbody></table>
      </aside>`;
  }

  /* Page Renderers */
  function renderMainPage() {
    const portals = [
      {
        title: ui("page_ships"), href: "#Ships", icon: "currents_of_trade:galleon",
        items: DATA.ships.map(s => ({ id: "currents_of_trade:" + s.id, href: "#Ship:" + s.id }))
      },
      {
        title: ui("page_harbors"), href: "#Harbors", icon: "currents_of_trade:anchor_point",
        items: DATA.blocks.filter(b => b.kind === "harbor" || b.kind === "stall").map(b => ({ id: "currents_of_trade:" + b.id, href: "#Block:" + b.id }))
      },
      {
        title: ui("cat_crate"), href: "#Blocks", icon: "currents_of_trade:spice_crate",
        items: DATA.blocks.filter(b => b.kind === "crate").map(b => ({ id: "currents_of_trade:" + b.id, href: "#Block:" + b.id }))
      },
      {
        title: ui("page_commodities"), href: "#Commodities", icon: "currents_of_trade:saffron_bundle",
        items: ["spice_sack", "silk_bale", "tea_brick", "luminous_pearl", "jade_figurine", "damascus_steel", "lapis_scarab", "silver_goblet"]
          .map(id => ({ id: "currents_of_trade:" + id, href: "#Item:" + id }))
      },
      {
        title: ui("page_tools"), href: "#Tools", icon: "currents_of_trade:captains_spyglass",
        items: ["doubloon", "coin_bundle", "nautical_chart", "cannonball", "swivel_harpoon", "trawl_net", "ship_repair_kit", "captains_almanac"]
          .map(id => ({ id: "currents_of_trade:" + id, href: "#Item:" + id }))
      },
      {
        title: ui("page_corsairs"), href: "#Corsairs", icon: "currents_of_trade:cannonball",
        items: [
          { label: ui("page_corsairs"), icon: "currents_of_trade:cannonball", href: "#Corsairs" },
          { label: ui("page_shipwright"), icon: "currents_of_trade:swivel_harpoon", href: "#Shipwright" },
          { label: ui("page_economy"), icon: "currents_of_trade:doubloon", href: "#Economy" },
          { label: ui("page_npcs"), icon: "currents_of_trade:animal_cage", href: "#NPCs" },
          { label: ui("page_advancements"), icon: "currents_of_trade:captains_tricorne", href: "#Advancements" },
          { label: ui("page_commands"), icon: "currents_of_trade:chart_table", href: "#Commands" }
        ]
      }
    ];

    const portalHtml = portals.map(p => {
      const chips = p.items.map(it => {
        const lbl = it.label || itemName(it.id);
        const ic = it.icon || it.id;
        return `<a href="${esc(it.href)}" class="portal-chip"><img src="${esc(iconPath(ic))}" alt="" class="pixel-icon">${esc(lbl)}</a>`;
      }).join("");
      return `
        <div class="portal-box">
          <div class="portal-head">
            <img src="${esc(iconPath(p.icon))}" alt="" class="pixel-icon">
            <a href="${esc(p.href)}">${esc(p.title)}</a>
          </div>
          <div class="portal-body">${chips}</div>
        </div>`;
    }).join("");

    const steps = (ui("quickstart_steps") || []).map(s => `<li>${esc(s)}</li>`).join("");

    return `
      <div class="home-banner">
        <h1>
          <img src="assets/icons/cot_anchor_point.png" alt="" class="pixel-icon">
          ${esc(ui("home_welcome"))}
        </h1>
        <p style="margin-bottom:0;">${esc(ui("home_intro"))}</p>
        <div class="home-meta-bar">
          <a href="#Ships">${DATA.ships.length} ${esc(ui("stat_ships"))}</a>
          <a href="#Blocks">${DATA.blocks.length} ${esc(ui("stat_blocks"))}</a>
          <a href="#Commodities">${DATA.commodities.length} ${esc(ui("stat_goods"))}</a>
          <a href="#Tools">${DATA.tools.length} ${esc(ui("stat_tools"))}</a>
          <a href="#Recipes">${DATA.recipes.length} ${esc(ui("stat_recipes"))}</a>
          <a href="#Advancements">${DATA.advancements.length} ${esc(ui("stat_advancements"))}</a>
        </div>
      </div>

      <h2>${esc(ui("sec_portals"))}</h2>
      <div class="portal-grid">${portalHtml}</div>

      <h2>${esc(ui("sec_quickstart"))}</h2>
      <ol>${steps}</ol>

      <div class="notice-box">
        <img src="assets/icons/cot_captains_almanac.png" alt="" class="pixel-icon" style="width:20px;height:20px;margin-right:6px;">
        ${esc(ui("almanac_note"))}
      </div>`;
  }

  function renderShipsPage() {
    const rows = DATA.ships.map(s => `
      <tr>
        <td>${renderItemLink("currents_of_trade:" + s.id)}</td>
        <td><strong>${s.hp}</strong> (${s.copper_hp})</td>
        <td>${s.seats}</td>
        <td>${s.cargo} ${esc(ui("slots"))}</td>
        <td>${s.cannons ? `${s.cannons} ${esc(ui("per_side"))}` : esc(ui("none"))}</td>
        <td>${esc(ui("speed_" + s.speed_key))}</td>
        <td>${esc(ui("harpoon_" + s.harpoon_key))}</td>
        <td>${esc(s.auto_route ? ui("yes") : ui("no"))}</td>
      </tr>`).join("");

    const controls = (guide("ships_controls") || []).map(c => `<li>${esc(c)}</li>`).join("");

    return `
      <h1><img src="assets/icons/cot_galleon.png" alt="" class="pixel-icon">${esc(ui("page_ships"))}</h1>
      <p>${esc(guide("ships_intro"))}</p>

      <h2>${esc(ui("sec_stats"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead>
            <tr>
              <th>${esc(ui("col_ship"))}</th>
              <th>${esc(ui("col_hp"))}</th>
              <th>${esc(ui("col_seats"))}</th>
              <th>${esc(ui("col_cargo"))}</th>
              <th>${esc(ui("col_cannons"))}</th>
              <th>${esc(ui("ib_speed"))}</th>
              <th>${esc(ui("ib_harpoon"))}</th>
              <th>${esc(ui("ib_auto_route"))}</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_usage"))}</h2>
      <ul>${controls}</ul>`;
  }

  function renderShipDetail(id) {
    const s = DATA.ships.find(x => x.id === id);
    if (!s) return renderNotFound();
    const fullId = "currents_of_trade:" + s.id;
    const name = itemName(fullId);
    const notes = getModJeiAndTooltips(s.id).filter(n => !/\b(40|60|80|95|140)\s*(HP|Gövde|Can|LP|PV|PS|ОЗ|生命|체력)/i.test(n));

    const ib = renderInfobox(name, fullId, [
      [ui("ib_id"), `<code>${esc(fullId)}</code>`],
      [ui("ib_hp"), `<strong>${s.hp}</strong>`],
      [ui("ib_copper_hp"), `<strong>${s.copper_hp}</strong>`],
      [ui("ib_seats"), s.seats],
      [ui("ib_cargo"), `${s.cargo} ${esc(ui("slots"))}`],
      [ui("ib_cannons"), s.cannons ? `${s.cannons} ${esc(ui("per_side"))}` : esc(ui("none"))],
      [ui("ib_speed"), esc(ui("speed_" + s.speed_key))],
      [ui("ib_harpoon"), esc(ui("harpoon_" + s.harpoon_key))],
      [ui("ib_auto_route"), esc(s.auto_route ? ui("yes") : ui("no"))]
    ]);

    return `
      <div class="clearfix">
        ${ib}
        <h1><img src="${esc(iconPath(fullId))}" alt="" class="pixel-icon">${esc(name)}</h1>
        ${notes.length ? notes.map(n => `<p>${esc(n)}</p>`).join("") : `<p>${esc(guide("ships_intro"))}</p>`}
        <h2>${esc(ui("sec_usage"))}</h2>
        <ul>${(guide("ships_controls") || []).map(c => `<li>${esc(c)}</li>`).join("")}</ul>
        ${renderRecipesForItem(fullId)}
        <h2>${esc(ui("sec_see_also"))}</h2>
        <ul>
          <li><a href="#Ships">${esc(ui("page_ships"))}</a></li>
          <li><a href="#Shipwright">${esc(ui("page_shipwright"))}</a></li>
          <li><a href="#Corsairs">${esc(ui("page_corsairs"))}</a></li>
        </ul>
      </div>`;
  }

  function renderHarborsPage() {
    const lvlRows = (guide("harbors_levels") || []).map(l => `
      <tr>
        <td><strong>${esc(l.lvl)}</strong></td>
        <td>${esc(l.cost)}</td>
        <td>${esc(l.unlocks)}</td>
      </tr>`).join("");

    const specRows = SPECIALIZATIONS.map(sp => `
      <tr>
        <td><strong>${esc(mlang(`specialization.currents_of_trade.${sp}`))}</strong></td>
        <td>${esc(mlang(`specialization.currents_of_trade.${sp}.desc`))}</td>
      </tr>`).join("");

    const blocksHtml = DATA.blocks.filter(b => b.kind === "harbor").map(b => `
      <a href="#Block:${esc(b.id)}" class="catalog-card">
        <img src="${esc(iconPath("currents_of_trade:" + b.id))}" alt="" class="pixel-icon">
        <div>
          <div class="catalog-card-title">${esc(itemName("currents_of_trade:" + b.id))}</div>
        </div>
      </a>`).join("");

    return `
      <h1><img src="assets/icons/cot_anchor_point.png" alt="" class="pixel-icon">${esc(ui("page_harbors"))}</h1>
      <p>${esc(guide("harbors_intro"))}</p>

      <h2>${esc(ui("cat_harbor"))}</h2>
      <div class="catalog-grid">${blocksHtml}</div>

      <h2>${esc(ui("sec_harbor_tiers"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("col_level"))}</th><th>${esc(ui("col_cost"))}</th><th>${esc(ui("col_unlocks"))}</th></tr></thead>
          <tbody>${lvlRows}</tbody>
        </table>
      </div>

      <h2>${esc(mlang("jei.currents_of_trade.harbor_spec", "Harbor Specializations"))}</h2>
      <p>${esc(mlang("jei.currents_of_trade.harbor_spec.desc"))}</p>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("col_item"))}</th><th>${esc(ui("col_desc"))}</th></tr></thead>
          <tbody>${specRows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_auto_convoys"))}</h2>
      <p>${esc(guide("harbors_convoys"))}</p>`;
  }

  function renderEconomyPage() {
    const regRows = REGIONS.map(r => {
      const regMeta = (guide("economy_regions") || []).find(x => x.id === r) || {};
      return `
        <tr>
          <td>${regionPill(r)}</td>
          <td>${esc(regMeta.biomes || "")}</td>
          <td>${esc(mlang(`region.currents_of_trade.${r}.exports`, regMeta.exports || ""))}</td>
          <td>${esc(mlang(`region.currents_of_trade.${r}.imports`, ""))}</td>
        </tr>`;
    }).join("");

    const evRows = MARKET_EVENTS.map(ev => `
      <tr>
        <td><strong>${esc(mlang(`market.currents_of_trade.${ev}.name`))}</strong><br><code>${esc(ev)}</code></td>
        <td>${esc(mlang(`market.currents_of_trade.${ev}.desc`))}</td>
      </tr>`).join("");

    const leagueRows = [0, 1, 2, 3, 4, 5].map(idx => {
      const goods = DATA.commodities.filter(c => c.league === idx).map(c => renderItemLink("currents_of_trade:" + c.id)).join("<br>");
      return `
        <tr>
          <td><strong>#${idx}</strong></td>
          <td><strong>${esc(mlang(`league.currents_of_trade.${idx}`))}</strong></td>
          <td>${goods || "—"}</td>
        </tr>`;
    }).join("");

    const rankChips = RANKS.map(rk => `<span class="region-pill region-temperate">${esc(mlang(`rank.currents_of_trade.${rk}`))}</span>`).join(" ");

    const stallCards = DATA.blocks.filter(b => b.kind === "stall").map(b => `
      <a href="#Block:${esc(b.id)}" class="catalog-card">
        <img src="${esc(iconPath("currents_of_trade:" + b.id))}" alt="" class="pixel-icon">
        <div>
          <div class="catalog-card-title">${esc(itemName("currents_of_trade:" + b.id))}</div>
        </div>
      </a>`).join("");

    return `
      <h1><img src="assets/icons/cot_doubloon.png?v=3" alt="" class="pixel-icon">${esc(ui("page_economy"))}</h1>
      <p>${esc(guide("economy_intro"))}</p>

      <h2>${esc(ui("cat_stall"))}</h2>
      <p>${esc(guide("stalls_intro"))}</p>
      <div class="catalog-grid">${stallCards}</div>

      <h2>${esc(itemName("currents_of_trade:harbor_customs_house"))}</h2>
      <p>${esc(guide("customs_intro"))}</p>
      <p>${renderItemLink("currents_of_trade:harbor_customs_house")}</p>

      <h2>${esc(ui("sec_regions"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("col_region"))}</th><th>${esc(ui("col_biomes"))}</th><th>${esc(ui("col_exports"))}</th><th>${esc(ui("col_imports"))}</th></tr></thead>
          <tbody>${regRows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_events"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("ib_event"))}</th><th>${esc(ui("col_desc"))}</th></tr></thead>
          <tbody>${evRows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_leagues"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>#</th><th>${esc(ui("ib_league"))}</th><th>${esc(ui("page_commodities"))}</th></tr></thead>
          <tbody>${leagueRows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_ranks"))}</h2>
      <p>${rankChips}</p>
      <p><a href="#Commodities"><strong>&rarr; ${esc(ui("page_commodities"))} (${DATA.commodities.length})</strong></a></p>`;
  }

  function renderCorsairsPage() {
    const crowMap = guide("corsairs_rows") || {};
    const rows = DATA.corsairs.map(c => {
      const loc = crowMap[c.id] || c;
      return `
      <tr>
        <td>${renderItemLink("currents_of_trade:" + c.ship)}</td>
        <td><strong>${c.hp}</strong> (${c.eff_hp})</td>
        <td>${esc(loc.crew)}</td>
        <td>${esc(loc.cannons)}</td>
        <td>${esc(loc.tactic)}</td>
        <td>${esc(loc.loot)}</td>
      </tr>`;
    }).join("");

    const mechs = (guide("corsairs_mechanics") || []).map(m => `<li>${esc(m)}</li>`).join("");

    return `
      <h1><img src="assets/icons/cot_cannonball.png" alt="" class="pixel-icon">${esc(ui("page_corsairs"))}</h1>
      <p>${esc(guide("corsairs_intro"))}</p>

      <h2>${esc(ui("sec_corsair_classes"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead>
            <tr>
              <th>${esc(ui("col_ship"))}</th>
              <th>${esc(ui("col_hp"))}</th>
              <th>${esc(ui("col_crew"))}</th>
              <th>${esc(ui("col_cannons"))}</th>
              <th>${esc(ui("col_tactic"))}</th>
              <th>${esc(ui("col_loot"))}</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_usage"))}</h2>
      <ul>${mechs}</ul>

      ${renderRecipesForItem("currents_of_trade:cannonball")}`;
  }

  function renderShipwrightPage() {
    const rows = (guide("shipwright_list") || []).map(u => {
      const fullId = u.item === "copper_block" || u.item === "lantern"
        ? `minecraft:${u.item}`
        : `currents_of_trade:${u.item}`;
      return `
        <tr>
          <td>${renderItemLink(fullId)}</td>
          <td><strong>${esc(u.name)}</strong></td>
          <td>${esc(u.effect)}</td>
        </tr>`;
    }).join("");

    return `
      <h1><img src="assets/icons/cot_swivel_harpoon.png" alt="" class="pixel-icon">${esc(ui("page_shipwright"))}</h1>
      <p>${esc(guide("shipwright_intro"))}</p>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("col_item"))}</th><th>${esc(ui("col_upgrade"))}</th><th>${esc(ui("col_effect"))}</th></tr></thead>
          <tbody>${rows}</tbody>
        </table>
      </div>`;
  }

  function renderNpcsPage() {
    const items = (guide("npcs_list") || []).map(n => `
      <h3>${esc(n.name)}</h3>
      <p>${esc(n.desc)}</p>`).join("");

    return `
      <h1><img src="assets/icons/cot_animal_cage.png" alt="" class="pixel-icon">${esc(ui("page_npcs"))}</h1>
      <p>${esc(guide("npcs_intro"))}</p>
      ${items}`;
  }

  function renderBlocksPage() {
    const harborBlocks = DATA.blocks.filter(b => b.kind === "harbor");
    const stalls = DATA.blocks.filter(b => b.kind === "stall");
    const crates = DATA.blocks.filter(b => b.kind === "crate");

    const renderCards = (list) => `<div class="catalog-grid">${list.map(b => `
      <a href="#Block:${esc(b.id)}" class="catalog-card">
        <img src="${esc(iconPath("currents_of_trade:" + b.id))}" alt="" class="pixel-icon">
        <div>
          <div class="catalog-card-title">${esc(itemName("currents_of_trade:" + b.id))}</div>
          ${b.export ? `<div class="catalog-card-sub">${regionPill(b.export)}</div>` : ""}
        </div>
      </a>`).join("")}</div>`;

    return `
      <h1><img src="assets/icons/cot_spice_crate.png?v=3" alt="" class="pixel-icon">${esc(ui("page_blocks"))}</h1>
      <h2>${esc(ui("cat_stall"))} (${stalls.length})</h2>
      ${renderCards(stalls)}
      <h2>${esc(ui("cat_harbor"))} (${harborBlocks.length})</h2>
      ${renderCards(harborBlocks)}
      <h2>${esc(ui("cat_crate"))} (${crates.length})</h2>
      ${renderCards(crates)}`;
  }

  function renderBlockDetail(id) {
    const b = DATA.blocks.find(x => x.id === id);
    if (!b) return renderNotFound();
    const fullId = "currents_of_trade:" + b.id;
    const name = itemName(fullId);
    const notes = getModJeiAndTooltips(b.id);

    const rows = [
      [ui("ib_type"), esc(ui("cat_" + b.kind))],
      [ui("ib_id"), `<code>${esc(fullId)}</code>`],
      [ui("ib_stack"), b.stack],
      [ui("ib_light"), b.light],
      [ui("ib_craftable"), esc(b.craftable ? ui("yes") : ui("no"))]
    ];
    if (b.export) rows.push([ui("ib_export"), regionPill(b.export)]);
    if (b.demand && b.demand.length) rows.push([ui("ib_demand"), b.demand.map(regionPill).join(" ")]);
    if (b.sell) rows.push([ui("ib_sell"), localizePrice(`${b.sell} Doubloons`)]);

    return `
      <div class="clearfix">
        ${renderInfobox(name, fullId, rows)}
        <h1><img src="${esc(iconPath(fullId))}" alt="" class="pixel-icon">${esc(name)}</h1>
        ${notes.length ? notes.map(n => `<p>${esc(n)}</p>`).join("") : `<p>${esc(ui("cat_" + b.kind))}</p>`}
        ${renderRecipesForItem(fullId)}
        <h2>${esc(ui("sec_see_also"))}</h2>
        <ul>
          <li><a href="#Blocks">${esc(ui("page_blocks"))}</a></li>
          <li><a href="#Harbors">${esc(ui("page_harbors"))}</a></li>
        </ul>
      </div>`;
  }

  function renderCommoditiesPage() {
    const filterButtons = [`<button class="filter-btn active" data-region="all">${esc(ui("filter_all"))} (${DATA.commodities.length})</button>`]
      .concat(REGIONS.map(r => {
        const cnt = DATA.commodities.filter(c => c.export === r).length;
        const lbl = mlang(`region.currents_of_trade.${r}`, ui(`region_${r}`));
        return `<button class="filter-btn" data-region="${r}">${esc(lbl)} (${cnt})</button>`;
      })).join("");

    const rows = DATA.commodities.map(c => {
      const eff = commodityEffect(c);
      return `
      <tr data-region="${esc(c.export)}" data-search="${esc((itemName("currents_of_trade:" + c.id) + " " + c.id + " " + eff).toLowerCase())}">
        <td>${renderItemLink("currents_of_trade:" + c.id)}</td>
        <td>${regionPill(c.export)}</td>
        <td>${(c.demand || []).map(regionPill).join(" ")}</td>
        <td>${esc(localizePrice(c.buy))}</td>
        <td>${esc(localizePrice(c.sell))}</td>
        <td>${esc(localizePrice(c.bounty))}</td>
        <td>${esc(eff || "—")}</td>
      </tr>`;
    }).join("");

    return `
      <h1><img src="assets/icons/cot_saffron_bundle.png" alt="" class="pixel-icon">${esc(ui("page_commodities"))} (${DATA.commodities.length})</h1>
      <div class="filter-bar">
        <span>${esc(ui("filter_region"))}</span>
        ${filterButtons}
        <input type="search" id="comm-filter-input" class="filter-input" placeholder="${esc(ui("filter_search"))}">
      </div>
      <div class="wikitable-wrap">
        <table class="wikitable" id="comm-table">
          <thead>
            <tr>
              <th>${esc(ui("col_item"))}</th>
              <th>${esc(ui("col_export"))}</th>
              <th>${esc(ui("col_demand"))}</th>
              <th>${esc(ui("col_buy"))}</th>
              <th>${esc(ui("col_sell"))}</th>
              <th>${esc(ui("col_bounty"))}</th>
              <th>${esc(ui("col_effect"))}</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>`;
  }

  function renderToolsPage() {
    const groups = ["currency", "navigation", "commerce", "combat", "upgrade", "tool", "armor", "curio", "guide"];
    const sections = groups.map(g => {
      const list = DATA.tools.filter(t => t.kind === g);
      if (!list.length) return "";
      const cards = list.map(t => `
        <a href="#Item:${esc(t.id)}" class="catalog-card">
          <img src="${esc(iconPath("currents_of_trade:" + t.id))}" alt="" class="pixel-icon">
          <div>
            <div class="catalog-card-title">${esc(itemName("currents_of_trade:" + t.id))}</div>
          </div>
        </a>`).join("");
      return `<h2>${esc(ui("cat_" + g))} (${list.length})</h2><div class="catalog-grid">${cards}</div>`;
    }).join("");

    return `
      <h1><img src="assets/icons/cot_captains_spyglass.png" alt="" class="pixel-icon">${esc(ui("page_tools"))} (${DATA.tools.length})</h1>
      ${sections}`;
  }

  function renderItemDetail(id) {
    const comm = DATA.commodities.find(x => x.id === id);
    const tool = DATA.tools.find(x => x.id === id);
    if (!comm && !tool) return renderNotFound();

    const fullId = "currents_of_trade:" + id;
    const name = itemName(fullId);
    const notes = getModJeiAndTooltips(id);
    const hasRecipe = (RECIPES_BY_RESULT.get(fullId) || []).length > 0;

    const rows = [
      [ui("ib_type"), esc(comm ? ui("page_commodities") : ui("cat_" + tool.kind))],
      [ui("ib_id"), `<code>${esc(fullId)}</code>`],
      [ui("ib_stack"), comm ? comm.stack : tool.stack],
      [ui("ib_craftable"), esc(hasRecipe ? ui("yes") : ui("no"))]
    ];

    if (comm) {
      const eff = commodityEffect(comm);
      rows.push([ui("ib_export"), regionPill(comm.export)]);
      rows.push([ui("ib_demand"), (comm.demand || []).map(regionPill).join(" ")]);
      rows.push([ui("ib_buy"), esc(localizePrice(comm.buy))]);
      rows.push([ui("ib_sell"), esc(localizePrice(comm.sell))]);
      rows.push([ui("ib_bounty"), esc(localizePrice(comm.bounty))]);
      if (comm.league !== null && comm.league !== undefined) {
        rows.push([ui("ib_league"), esc(mlang(`league.currents_of_trade.${comm.league}`))]);
      }
      if (comm.event) {
        rows.push([ui("ib_event"), esc(mlang(`market.currents_of_trade.${comm.event}.name`))]);
      }
      if (eff) {
        rows.push([ui("ib_effect"), esc(eff)]);
      }
    }

    const extraNote = id === "captains_almanac"
      ? `<div class="notice-box">${esc(ui("almanac_note"))}</div>`
      : "";

    return `
      <div class="clearfix">
        ${renderInfobox(name, fullId, rows)}
        <h1><img src="${esc(iconPath(fullId))}" alt="" class="pixel-icon">${esc(name)}</h1>
        ${notes.length ? notes.map(n => `<p>${esc(n)}</p>`).join("") : `<p>${esc(comm ? (commodityEffect(comm) || ui("page_commodities")) : ui("cat_" + tool.kind))}</p>`}
        ${extraNote}
        ${renderRecipesForItem(fullId)}
        <h2>${esc(ui("sec_see_also"))}</h2>
        <ul>
          <li><a href="${comm ? "#Commodities" : "#Tools"}">${esc(comm ? ui("page_commodities") : ui("page_tools"))}</a></li>
          <li><a href="#Economy">${esc(ui("page_economy"))}</a></li>
          <li><a href="#Recipes">${esc(ui("page_recipes"))}</a></li>
        </ul>
      </div>`;
  }

  function renderRecipesPage() {
    const cards = DATA.recipes.map(r => {
      const searchStr = (itemName(r.result) + " " + r.id + " " + r.grid.filter(Boolean).map(g => itemName(g)).join(" ")).toLowerCase();
      return `<div class="recipe-item-wrap" data-search="${esc(searchStr)}">${renderRecipeCard(r)}</div>`;
    }).join("");

    return `
      <h1><img src="assets/icons/cot_chart_table.png" alt="" class="pixel-icon">${esc(ui("page_recipes"))} (${DATA.recipes.length})</h1>
      <div class="filter-bar">
        <input type="search" id="recipe-filter-input" class="filter-input" style="margin-left:0;width:300px;" placeholder="${esc(ui("filter_search"))}">
      </div>
      <div class="recipes-grid" id="all-recipes-grid">${cards}</div>`;
  }

  function renderAdvancementsPage() {
    const byId = new Map(DATA.advancements.map(a => [`currents_of_trade:${a.id}`, a]));
    const rows = DATA.advancements.map(a => {
      const title = mlang(a.title_key, a.id);
      const desc = mlang(a.desc_key, "");
      const parentAdv = byId.get(a.parent);
      const parentTitle = parentAdv ? mlang(parentAdv.title_key, parentAdv.id) : "—";
      return `
        <tr>
          <td style="width:46px;text-align:center;">
            <span class="adv-icon-box adv-frame-${esc(a.frame)}">
              <img src="${esc(iconPath(a.icon))}" alt="" class="pixel-icon" loading="lazy">
            </span>
          </td>
          <td><strong>${esc(title)}</strong><br><code>${esc(a.id)}</code></td>
          <td>${esc(desc)}</td>
          <td>${esc(parentTitle)}</td>
          <td><code>${esc(a.frame)}</code></td>
        </tr>`;
    }).join("");

    return `
      <h1><img src="assets/icons/cot_captains_tricorne.png?v=3" alt="" class="pixel-icon">${esc(ui("page_advancements"))} (${DATA.advancements.length})</h1>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead>
            <tr>
              <th></th>
              <th>${esc(ui("col_item"))}</th>
              <th>${esc(ui("col_desc"))}</th>
              <th>${esc(ui("col_parent"))}</th>
              <th>${esc(ui("col_frame"))}</th>
            </tr>
          </thead>
          <tbody>${rows}</tbody>
        </table>
      </div>`;
  }

  function renderCommandsPage() {
    const cmdRows = (guide("commands_list") || []).map(c => `
      <tr>
        <td><code>${esc(c.cmd)}</code></td>
        <td>${esc(c.perm)}</td>
        <td>${esc(c.desc)}</td>
      </tr>`).join("");

    const cfgRows = DATA.config.map(c => `
      <tr>
        <td><code>[${esc(c.section)}]</code></td>
        <td><code>${esc(c.key)}</code></td>
        <td><strong>${esc(c.default)}</strong></td>
        <td>${esc(c.range)}</td>
      </tr>`).join("");

    return `
      <h1><img src="assets/icons/cot_route_journal.png" alt="" class="pixel-icon">${esc(ui("page_commands"))}</h1>
      <p>${esc(guide("commands_intro"))}</p>

      <h2>${esc(ui("sec_commands"))}</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("col_command"))}</th><th>${esc(ui("col_perm"))}</th><th>${esc(ui("col_desc"))}</th></tr></thead>
          <tbody>${cmdRows}</tbody>
        </table>
      </div>

      <h2>${esc(ui("sec_config"))} (<code>config/currents_of_trade-server.toml</code>)</h2>
      <div class="wikitable-wrap">
        <table class="wikitable">
          <thead><tr><th>${esc(ui("col_section"))}</th><th>${esc(ui("col_key"))}</th><th>${esc(ui("col_default"))}</th><th>${esc(ui("col_range"))}</th></tr></thead>
          <tbody>${cfgRows}</tbody>
        </table>
      </div>`;
  }

  function renderNotFound() {
    return `
      <h1>Page not found</h1>
      <p>${esc(ui("no_results"))}</p>
      <p><a href="#Main_Page">&larr; ${esc(ui("page_main"))}</a></p>`;
  }

  /* Sidebar & Chrome */
  function renderSidebar(activeHash) {
    const groups = [
      {
        title: ui("nav_main"),
        links: [
          { href: "#Main_Page", label: ui("page_main"), icon: "currents_of_trade:anchor_point" },
          { href: "#Recipes", label: ui("page_recipes"), icon: "currents_of_trade:chart_table" },
          { href: "#Advancements", label: ui("page_advancements"), icon: "currents_of_trade:captains_tricorne" }
        ]
      },
      {
        title: ui("nav_guides"),
        links: [
          { href: "#Ships", label: ui("page_ships"), icon: "currents_of_trade:galleon" },
          { href: "#Harbors", label: ui("page_harbors"), icon: "currents_of_trade:lighthouse" },
          { href: "#Economy", label: ui("page_economy"), icon: "currents_of_trade:doubloon" },
          { href: "#Corsairs", label: ui("page_corsairs"), icon: "currents_of_trade:cannonball" },
          { href: "#Shipwright", label: ui("page_shipwright"), icon: "currents_of_trade:swivel_harpoon" },
          { href: "#NPCs", label: ui("page_npcs"), icon: "currents_of_trade:animal_cage" },
          { href: "#Commands", label: ui("page_commands"), icon: "currents_of_trade:route_journal" }
        ]
      },
      {
        title: ui("nav_catalog"),
        links: [
          { href: "#Blocks", label: ui("page_blocks"), icon: "currents_of_trade:spice_crate" },
          { href: "#Commodities", label: ui("page_commodities"), icon: "currents_of_trade:saffron_bundle" },
          { href: "#Tools", label: ui("page_tools"), icon: "currents_of_trade:captains_spyglass" }
        ]
      },
      {
        title: ui("nav_links"),
        links: [
          { href: "https://github.com/Lexovian/Currents-of-Trade", label: ui("source_github"), icon: "currents_of_trade:nautical_chart", ext: true },
          { href: "https://github.com/Lexovian/Currents-of-Trade/releases", label: ui("releases"), icon: "currents_of_trade:guild_strongbox", ext: true }
        ]
      }
    ];

    const navEl = document.getElementById("sidebar-nav");
    navEl.innerHTML = groups.map(g => `
      <div class="nav-group">
        <div class="nav-group-title">${esc(g.title)}</div>
        <ul class="nav-list">
          ${g.links.map(l => {
            const isAct = !l.ext && l.href === activeHash;
            const extAttr = l.ext ? ` target="_blank" rel="noopener"` : "";
            return `<li><a href="${esc(l.href)}" class="${isAct ? "active" : ""}"${extAttr}><img src="${esc(iconPath(l.icon))}" alt="" class="pixel-icon"><span>${esc(l.label)}</span></a></li>`;
          }).join("")}
        </ul>
      </div>`).join("");
  }

  function updateChrome() {
    document.getElementById("site-title").textContent = ui("site_title");
    document.getElementById("wiki-search").placeholder = ui("search_placeholder");
    document.getElementById("footer-text").textContent = ui("footer_text");
  }

  /* Search Index */
  function buildSearchIndex() {
    const idx = [];
    const addPage = (href, icon, key, cat) => {
      idx.push({
        href, icon, cat,
        title: ui(key),
        enTitle: I18N.ui.en_us[key] || key,
        id: href.slice(1).toLowerCase()
      });
    };
    addPage("#Main_Page", "currents_of_trade:anchor_point", "page_main", ui("nav_main"));
    addPage("#Ships", "currents_of_trade:galleon", "page_ships", ui("nav_guides"));
    addPage("#Harbors", "currents_of_trade:lighthouse", "page_harbors", ui("nav_guides"));
    addPage("#Economy", "currents_of_trade:doubloon", "page_economy", ui("nav_guides"));
    addPage("#Corsairs", "currents_of_trade:cannonball", "page_corsairs", ui("nav_guides"));
    addPage("#Shipwright", "currents_of_trade:swivel_harpoon", "page_shipwright", ui("nav_guides"));
    addPage("#NPCs", "currents_of_trade:animal_cage", "page_npcs", ui("nav_guides"));
    addPage("#Blocks", "currents_of_trade:spice_crate", "page_blocks", ui("nav_catalog"));
    addPage("#Commodities", "currents_of_trade:saffron_bundle", "page_commodities", ui("nav_catalog"));
    addPage("#Tools", "currents_of_trade:captains_spyglass", "page_tools", ui("nav_catalog"));
    addPage("#Recipes", "currents_of_trade:chart_table", "page_recipes", ui("nav_main"));
    addPage("#Advancements", "currents_of_trade:captains_tricorne", "page_advancements", ui("nav_main"));
    addPage("#Commands", "currents_of_trade:route_journal", "page_commands", ui("nav_guides"));

    for (const s of DATA.ships) {
      idx.push({ href: "#Ship:" + s.id, icon: "currents_of_trade:" + s.id, cat: ui("page_ships"), title: itemName("currents_of_trade:" + s.id), enTitle: itemName("currents_of_trade:" + s.id, "en_us"), id: s.id });
    }
    for (const b of DATA.blocks) {
      idx.push({ href: "#Block:" + b.id, icon: "currents_of_trade:" + b.id, cat: ui("page_blocks"), title: itemName("currents_of_trade:" + b.id), enTitle: itemName("currents_of_trade:" + b.id, "en_us"), id: b.id });
    }
    for (const c of DATA.commodities) {
      idx.push({ href: "#Item:" + c.id, icon: "currents_of_trade:" + c.id, cat: ui("page_commodities"), title: itemName("currents_of_trade:" + c.id), enTitle: itemName("currents_of_trade:" + c.id, "en_us"), id: c.id });
    }
    for (const t of DATA.tools) {
      idx.push({ href: "#Item:" + t.id, icon: "currents_of_trade:" + t.id, cat: ui("page_tools"), title: itemName("currents_of_trade:" + t.id), enTitle: itemName("currents_of_trade:" + t.id, "en_us"), id: t.id });
    }
    SEARCH_INDEX = idx;
  }

  /* Post-Render Interactive Hooks */
  function attachPageHandlers() {
    // Commodities filter
    const commTable = document.getElementById("comm-table");
    if (commTable) {
      let activeRegion = "all";
      const searchIn = document.getElementById("comm-filter-input");
      const btns = document.querySelectorAll(".filter-btn[data-region]");
      const applyFilter = () => {
        const q = (searchIn.value || "").trim().toLowerCase();
        commTable.querySelectorAll("tbody tr").forEach(tr => {
          const regOk = activeRegion === "all" || tr.dataset.region === activeRegion;
          const qOk = !q || tr.dataset.search.includes(q);
          tr.style.display = regOk && qOk ? "" : "none";
        });
      };
      btns.forEach(btn => btn.addEventListener("click", () => {
        btns.forEach(b => b.classList.remove("active"));
        btn.classList.add("active");
        activeRegion = btn.dataset.region;
        applyFilter();
      }));
      searchIn.addEventListener("input", applyFilter);
    }

    // Recipes filter
    const recInput = document.getElementById("recipe-filter-input");
    if (recInput) {
      recInput.addEventListener("input", () => {
        const q = recInput.value.trim().toLowerCase();
        document.querySelectorAll("#all-recipes-grid .recipe-item-wrap").forEach(el => {
          el.style.display = !q || el.dataset.search.includes(q) ? "" : "none";
        });
      });
    }
  }

  /* Router */
  function renderRoute() {
    const rawHash = window.location.hash || "#Main_Page";
    const hash = decodeURIComponent(rawHash);
    let html = "";
    let tabTitle = ui("page_main");

    if (hash === "#Main_Page" || hash === "#" || hash === "") {
      html = renderMainPage();
      tabTitle = ui("page_main");
    } else if (hash === "#Ships") {
      html = renderShipsPage(); tabTitle = ui("page_ships");
    } else if (hash === "#Harbors") {
      html = renderHarborsPage(); tabTitle = ui("page_harbors");
    } else if (hash === "#Economy") {
      html = renderEconomyPage(); tabTitle = ui("page_economy");
    } else if (hash === "#Corsairs") {
      html = renderCorsairsPage(); tabTitle = ui("page_corsairs");
    } else if (hash === "#Shipwright") {
      html = renderShipwrightPage(); tabTitle = ui("page_shipwright");
    } else if (hash === "#NPCs") {
      html = renderNpcsPage(); tabTitle = ui("page_npcs");
    } else if (hash === "#Blocks") {
      html = renderBlocksPage(); tabTitle = ui("page_blocks");
    } else if (hash === "#Commodities") {
      html = renderCommoditiesPage(); tabTitle = ui("page_commodities");
    } else if (hash === "#Tools") {
      html = renderToolsPage(); tabTitle = ui("page_tools");
    } else if (hash === "#Recipes") {
      html = renderRecipesPage(); tabTitle = ui("page_recipes");
    } else if (hash === "#Advancements") {
      html = renderAdvancementsPage(); tabTitle = ui("page_advancements");
    } else if (hash === "#Commands") {
      html = renderCommandsPage(); tabTitle = ui("page_commands");
    } else if (hash.startsWith("#Ship:")) {
      const id = hash.slice(6);
      html = renderShipDetail(id);
      tabTitle = itemName("currents_of_trade:" + id);
    } else if (hash.startsWith("#Block:")) {
      const id = hash.slice(7);
      html = renderBlockDetail(id);
      tabTitle = itemName("currents_of_trade:" + id);
    } else if (hash.startsWith("#Item:")) {
      const id = hash.slice(6);
      html = renderItemDetail(id);
      tabTitle = itemName("currents_of_trade:" + id);
    } else {
      html = renderNotFound();
      tabTitle = "404";
    }

    document.getElementById("wiki-article").innerHTML = html;
    document.getElementById("breadcrumb-tab").textContent = tabTitle;
    document.title = `${tabTitle} — ${ui("site_title")}`;
    renderSidebar(hash);
    attachPageHandlers();
    window.scrollTo(0, 0);

    // Close mobile drawer after navigation
    document.getElementById("mw-sidebar").classList.remove("open");
  }

  /* Minecraft Hover Tooltip for Crafting Slots */
  function initTooltip() {
    const tt = document.getElementById("mc-tooltip");
    document.addEventListener("mousemove", e => {
      const slot = e.target.closest(".mc-slot[data-tt-title]");
      if (!slot) {
        tt.hidden = true;
        return;
      }
      tt.innerHTML = `<strong>${esc(slot.dataset.ttTitle)}</strong><span class="mc-tooltip-sub">${esc(slot.dataset.ttSub)}</span>`;
      tt.hidden = false;
      const x = Math.min(window.innerWidth - tt.offsetWidth - 12, e.clientX + 14);
      const y = Math.min(window.innerHeight - tt.offsetHeight - 12, e.clientY + 14);
      tt.style.left = Math.max(8, x) + "px";
      tt.style.top = Math.max(8, y) + "px";
    });
  }

  /* Live Search */
  function initSearch() {
    const input = document.getElementById("wiki-search");
    const drop = document.getElementById("search-dropdown");

    input.addEventListener("input", () => {
      const q = input.value.trim().toLowerCase();
      if (!q) { drop.hidden = true; return; }
      const hits = SEARCH_INDEX.filter(it =>
        it.title.toLowerCase().includes(q) ||
        it.enTitle.toLowerCase().includes(q) ||
        it.id.includes(q)
      ).slice(0, 14);

      if (!hits.length) {
        drop.innerHTML = `<div class="search-empty">${esc(ui("no_results"))}</div>`;
      } else {
        drop.innerHTML = hits.map(h => `
          <a href="${esc(h.href)}" class="search-item">
            <img src="${esc(iconPath(h.icon))}" alt="" class="pixel-icon">
            <div class="search-item-meta">
              <span class="search-item-name">${esc(h.title)}</span>
              <span class="search-item-sub">${esc(h.cat)}</span>
            </div>
          </a>`).join("");
      }
      drop.hidden = false;
    });

    document.addEventListener("click", e => {
      if (!e.target.closest(".mw-search-wrap")) drop.hidden = true;
      if (e.target.closest(".search-item")) { drop.hidden = true; input.value = ""; }
    });
  }

  /* Init */
  async function init() {
    const [dRes, iRes] = await Promise.all([
      fetch("data/wiki_data.json?v=3"),
      fetch("data/wiki_i18n.json?v=3")
    ]);
    DATA = await dRes.json();
    I18N = await iRes.json();

    // Index recipes
    for (const r of DATA.recipes) {
      if (!RECIPES_BY_RESULT.has(r.result)) RECIPES_BY_RESULT.set(r.result, []);
      RECIPES_BY_RESULT.get(r.result).push(r);
      const uniqueIngs = new Set(r.grid.filter(Boolean));
      for (const ing of uniqueIngs) {
        if (!RECIPES_BY_ING.has(ing)) RECIPES_BY_ING.set(ing, []);
        RECIPES_BY_ING.get(ing).push(r);
      }
    }

    // Detect initial language
    const validCodes = new Set(I18N.languages.map(l => l.code));
    const urlLang = new URLSearchParams(window.location.search).get("lang");
    const savedLang = localStorage.getItem("cot_wiki_lang");
    const navLang = (navigator.language || "en").toLowerCase().slice(0, 2);
    const navMap = { tr: "tr_tr", de: "de_de", fr: "fr_fr", es: "es_es", ru: "ru_ru", pt: "pt_br", zh: "zh_cn", ko: "ko_kr", ja: "ja_jp" };

    if (urlLang && validCodes.has(urlLang)) CURRENT_LANG = urlLang;
    else if (savedLang && validCodes.has(savedLang)) CURRENT_LANG = savedLang;
    else if (navMap[navLang]) CURRENT_LANG = navMap[navLang];

    // Populate language selector
    const sel = document.getElementById("lang-select");
    sel.innerHTML = I18N.languages.map(l => `<option value="${l.code}">${l.label} (${l.short})</option>`).join("");
    sel.value = CURRENT_LANG;
    sel.addEventListener("change", () => {
      CURRENT_LANG = sel.value;
      localStorage.setItem("cot_wiki_lang", CURRENT_LANG);
      updateChrome();
      buildSearchIndex();
      renderRoute();
    });

    // Mobile menu toggle
    document.getElementById("menu-toggle").addEventListener("click", () => {
      document.getElementById("mw-sidebar").classList.toggle("open");
    });

    updateChrome();
    buildSearchIndex();
    initSearch();
    initTooltip();
    window.addEventListener("hashchange", renderRoute);
    renderRoute();
  }

  init().catch(err => {
    document.getElementById("wiki-article").innerHTML = `<div class="notice-box">Failed to load wiki data: ${esc(err.message)}</div>`;
  });
})();
