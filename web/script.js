/**
 * মেসের হিসাব (Messer Hisab) — Read-Only Responsive Web Dashboard
 * Pure Vanilla JavaScript (ES Module) — No frameworks, no database, no mock data.
 *
 * Reads the single JSON backup from Firebase Storage (`backups/MesserHisab_Backup_December_2026.json`)
 * and reproduces the exact Android FinancialCalculator.kt logic.
 */

import {
  BACKUP_FILE_NAME,
  BACKUP_STORAGE_PATH,
  BackupLoadError,
  fetchLatestBackupFromFirebase,
} from "./firebase-config.js";

// ============================================================================
// Application State (Read-Only)
// ============================================================================

const state = {
  backup: null,
  selectedPeriodId: null,
  activeTab: "home",
  activeExpensesSubtab: "market",
  memberSearch: "",
  expenseSearch: "",
  expensePayerFilter: "",
  expenseDateFilter: "",
  currencySymbol: "₹",
  isLoading: false,
  lastLoadedAt: null,
};

const KNOWN_MEMBER_KEYS = new Set(["id", "name", "initialBalance", "createdAt", "isActive"]);
const KNOWN_EXPENSE_KEYS = new Set([
  "id",
  "periodId",
  "description",
  "amount",
  "paidByMemberId",
  "date",
  "notes",
  "createdAt",
]);

const BENGALI_DAYS = [
  "রবিবার",
  "সোমবার",
  "মঙ্গলবার",
  "বুধবার",
  "বৃহস্পতিবার",
  "শুক্রবার",
  "শনিবার",
];

const MONTHS_EN = [
  "January", "February", "March", "April", "May", "June",
  "July", "August", "September", "October", "November", "December",
];

const MONTHS_SHORT = [
  "Jan", "Feb", "Mar", "Apr", "May", "Jun",
  "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
];

// ============================================================================
// DOM References
// ============================================================================

const dom = {
  headerWelcome: document.getElementById("headerWelcome"),
  currentMonthLabel: document.getElementById("currentMonthLabel"),
  currentDateLabel: document.getElementById("currentDateLabel"),
  refreshDataBtn: document.getElementById("refreshDataBtn"),
  retryLoadBtn: document.getElementById("retryLoadBtn"),
  infoRefreshBtn: document.getElementById("infoRefreshBtn"),
  railLastSync: document.getElementById("railLastSync"),
  statusBarContainer: document.getElementById("statusBarContainer"),
  loadingView: document.getElementById("loadingView"),
  errorView: document.getElementById("errorView"),
  errorTitle: document.getElementById("errorTitle"),
  errorDetail: document.getElementById("errorDetail"),
  loadedApp: document.getElementById("loadedApp"),
  periodSelectorSection: document.getElementById("periodSelectorSection"),
  periodChips: document.getElementById("periodChips"),
  backupTimestampPill: document.getElementById("backupTimestampPill"),

  // Home
  dashMealRateSub: document.getElementById("dashMealRateSub"),
  dashMealRateValue: document.getElementById("dashMealRateValue"),
  dashboardSummaryGrid: document.getElementById("dashboardSummaryGrid"),
  teamActiveCountLabel: document.getElementById("teamActiveCountLabel"),
  memberSearchWrap: document.getElementById("memberSearchWrap"),
  memberSearchInput: document.getElementById("memberSearchInput"),
  teamMembersList: document.getElementById("teamMembersList"),
  homePeriodCards: document.getElementById("homePeriodCards"),
  openDepositsFromHomeBtn: document.getElementById("openDepositsFromHomeBtn"),

  // Expenses & Meals
  expTotalExpense: document.getElementById("expTotalExpense"),
  expTotalMeals: document.getElementById("expTotalMeals"),
  expMealRate: document.getElementById("expMealRate"),
  openDepositsFromExpBtn: document.getElementById("openDepositsFromExpBtn"),
  subtabMarketBtn: document.getElementById("subtabMarketBtn"),
  subtabMealsBtn: document.getElementById("subtabMealsBtn"),
  subtabMarketCount: document.getElementById("subtabMarketCount"),
  subtabMealsCount: document.getElementById("subtabMealsCount"),
  subpanelMarket: document.getElementById("subpanel-market"),
  subpanelDailyMeals: document.getElementById("subpanel-daily-meals"),
  expenseSearchInput: document.getElementById("expenseSearchInput"),
  expenseMemberFilter: document.getElementById("expenseMemberFilter"),
  expenseDateFilter: document.getElementById("expenseDateFilter"),
  memberExpenseSummaryChips: document.getElementById("memberExpenseSummaryChips"),
  groupedExpensesList: document.getElementById("groupedExpensesList"),
  memberMealBreakdownStrip: document.getElementById("memberMealBreakdownStrip"),
  groupedMealsList: document.getElementById("groupedMealsList"),

  // Meal Bill
  billPeriodLabel: document.getElementById("billPeriodLabel"),
  billMembersCount: document.getElementById("billMembersCount"),
  billTotalMeals: document.getElementById("billTotalMeals"),
  billTotalExpense: document.getElementById("billTotalExpense"),
  billMealRate: document.getElementById("billMealRate"),
  billTableBody: document.getElementById("billTableBody"),
  billTableFoot: document.getElementById("billTableFoot"),
  billFooterSummary: document.getElementById("billFooterSummary"),
  printBillBtn: document.getElementById("printBillBtn"),

  // Info
  infoProfileBody: document.getElementById("infoProfileBody"),
  infoBackupBody: document.getElementById("infoBackupBody"),
  infoPdfsCard: document.getElementById("infoPdfsCard"),
  infoPdfsBody: document.getElementById("infoPdfsBody"),

  // Modal
  modalBackdrop: document.getElementById("modalBackdrop"),
  modalTitle: document.getElementById("modalTitle"),
  modalBadge: document.getElementById("modalBadge"),
  modalBody: document.getElementById("modalBody"),
  modalCloseBtn: document.getElementById("modalCloseBtn"),
  modalOkBtn: document.getElementById("modalOkBtn"),
};

// ============================================================================
// Security & Formatting Helpers
// ============================================================================

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

/**
 * Matches Kotlin BigDecimal RoundingMode.HALF_UP to 2 decimal places.
 */
function roundHalfUp(num, decimals = 2) {
  if (!Number.isFinite(num)) return 0;
  const factor = Math.pow(10, decimals);
  const sign = num < 0 ? -1 : 1;
  // Tiny epsilon guards IEEE-754 half-point artifacts (e.g., 1.005 * 100 = 100.49999999999999)
  const scaled = Math.abs(num) * factor + 1e-9;
  const rounded = Math.floor(scaled + 0.5) / factor;
  const result = sign * rounded;
  return Object.is(result, -0) ? 0 : result;
}

function parseMoney(raw) {
  if (raw === null || raw === undefined || raw === "") return 0;
  const num = Number(raw);
  return Number.isFinite(num) ? num : 0;
}

function formatIndianNumber(absNum, decimals) {
  const fixed = absNum.toFixed(decimals);
  const [intPart, decPart] = fixed.split(".");
  let formattedInt = intPart;
  if (intPart.length > 3) {
    const last3 = intPart.slice(-3);
    const rest = intPart.slice(0, -3).replace(/\B(?=(\d{2})+(?!\d))/g, ",");
    formattedInt = `${rest},${last3}`;
  }
  return decimals > 0 ? `${formattedInt}.${decPart}` : formattedInt;
}

function formatRupee(amount) {
  const sym = state.currencySymbol || "₹";
  const rounded = roundHalfUp(amount, 2);
  const sign = rounded < 0 ? "-" : "";
  return `${sign}${sym}${formatIndianNumber(Math.abs(rounded), 2)}`;
}

function formatCompactRupee(amount) {
  const sym = state.currencySymbol || "₹";
  const rounded = roundHalfUp(amount, 2);
  const sign = rounded < 0 ? "-" : "";
  const isWhole = Math.abs(rounded - Math.round(rounded)) < 0.001;
  return `${sign}${sym}${formatIndianNumber(Math.abs(rounded), isWhole ? 0 : 2)}`;
}

function formatSignedBalance(dueAmount) {
  const sym = state.currencySymbol || "₹";
  const rounded = roundHalfUp(dueAmount, 2);
  if (rounded < 0) {
    return `-${sym}${formatIndianNumber(Math.abs(rounded), 2)} (Get)`;
  }
  if (rounded > 0) {
    return `+${sym}${formatIndianNumber(rounded, 2)} (Pay)`;
  }
  return `${sym}0.00 (Settled)`;
}

function pad2(n) {
  return String(n).padStart(2, "0");
}

function formatSlashDateUtc(epochMs) {
  const d = new Date(Number(epochMs));
  if (Number.isNaN(d.getTime())) return "--";
  return `${pad2(d.getUTCDate())}/${pad2(d.getUTCMonth() + 1)}/${d.getUTCFullYear()}`;
}

function formatDateWithBengaliDayUtc(epochMs) {
  const d = new Date(Number(epochMs));
  if (Number.isNaN(d.getTime())) return "--";
  const dayBn = BENGALI_DAYS[d.getUTCDay()] || "";
  return `${pad2(d.getUTCDate())} ${MONTHS_SHORT[d.getUTCMonth()]} ${d.getUTCFullYear()} (${dayBn})`;
}

function formatPeriodRangeUtc(startMs, endMs) {
  const s = new Date(Number(startMs));
  const e = new Date(Number(endMs));
  if (Number.isNaN(s.getTime()) || Number.isNaN(e.getTime())) return "";
  return `${pad2(s.getUTCDate())} ${MONTHS_SHORT[s.getUTCMonth()]} – ${pad2(e.getUTCDate())} ${MONTHS_SHORT[e.getUTCMonth()]} ${e.getUTCFullYear()}`;
}

function formatTimestampLocal(epochMs) {
  const d = new Date(Number(epochMs));
  if (Number.isNaN(d.getTime())) return "--";
  let hours = d.getHours();
  const ampm = hours >= 12 ? "PM" : "AM";
  hours = hours % 12 || 12;
  return `${pad2(d.getDate())} ${MONTHS_SHORT[d.getMonth()]} ${d.getFullYear()}, ${pad2(hours)}:${pad2(d.getMinutes())} ${ampm}`;
}

function updateHeaderClock() {
  const now = new Date();
  dom.currentMonthLabel.textContent = `${MONTHS_EN[now.getMonth()]} ${now.getFullYear()}`;
  dom.currentDateLabel.textContent = `${pad2(now.getDate())}-${pad2(now.getMonth() + 1)}-${now.getFullYear()}`;
}

function extractCustomFields(obj, knownKeys) {
  if (!obj || typeof obj !== "object") return [];
  return Object.entries(obj)
    .filter(([k, v]) => !knownKeys.has(k) && v !== null && v !== undefined && String(v).trim() !== "")
    .map(([k, v]) => ({ key: k, value: typeof v === "object" ? JSON.stringify(v) : String(v) }));
}

// ============================================================================
// JSON Validation (Matches Android BackupRestoreService.kt)
// ============================================================================

function validateBackupData(data) {
  if (!data || typeof data !== "object" || Array.isArray(data)) {
    throw new BackupLoadError("INVALID_JSON", "Invalid JSON file.", "Root JSON must be an object.");
  }
  if (data.app !== "MesserHisab") {
    throw new BackupLoadError(
      "INVALID_JSON",
      "Invalid JSON file.",
      "File does not match MesserHisab backup signature."
    );
  }
  if (
    !Array.isArray(data.teamMembers) ||
    !Array.isArray(data.mealPeriods) ||
    !Array.isArray(data.marketExpenses) ||
    !Array.isArray(data.mealEntries) ||
    !Array.isArray(data.mealParticipants)
  ) {
    throw new BackupLoadError(
      "INVALID_JSON",
      "Invalid JSON file.",
      "Required arrays (teamMembers, mealPeriods, marketExpenses, mealEntries, mealParticipants) are missing."
    );
  }

  return {
    app: data.app,
    schemaVersion: Number(data.schemaVersion || 1),
    exportedAt: Number(data.exportedAt || Date.now()),
    userProfile: data.userProfile && typeof data.userProfile === "object" ? data.userProfile : null,
    appSettings: data.appSettings && typeof data.appSettings === "object" ? data.appSettings : null,
    teamMembers: data.teamMembers.map((m) => ({
      ...m,
      id: Number(m.id),
      name: String(m.name || "Unnamed"),
      initialBalance: parseMoney(m.initialBalance),
      createdAt: Number(m.createdAt || 0),
      isActive: m.isActive !== false,
    })),
    mealPeriods: data.mealPeriods.map((p) => ({
      ...p,
      id: Number(p.id),
      periodName: String(p.periodName || "Period"),
      startDate: Number(p.startDate || 0),
      endDate: Number(p.endDate || 0),
      createdAt: Number(p.createdAt || 0),
    })),
    marketExpenses: data.marketExpenses.map((e) => ({
      ...e,
      id: Number(e.id),
      periodId: Number(e.periodId),
      description: String(e.description || ""),
      amount: parseMoney(e.amount),
      paidByMemberId: Number(e.paidByMemberId),
      date: Number(e.date || 0),
      notes: String(e.notes || ""),
      createdAt: Number(e.createdAt || 0),
    })),
    mealEntries: data.mealEntries.map((me) => ({
      ...me,
      id: Number(me.id),
      periodId: Number(me.periodId),
      date: Number(me.date || 0),
      mealSession: String(me.mealSession || "DINNER").toUpperCase(),
      createdAt: Number(me.createdAt || 0),
    })),
    mealParticipants: data.mealParticipants.map((mp) => ({
      ...mp,
      id: Number(mp.id),
      mealEntryId: Number(mp.mealEntryId),
      memberId: Number(mp.memberId),
    })),
    exportedPdfs: Array.isArray(data.exportedPdfs) ? data.exportedPdfs : [],
  };
}

// ============================================================================
// Financial Calculator (Exact 1:1 Port of FinancialCalculator.kt)
// ============================================================================

function calculatePeriodSummary(period, allMembers, periodExpenses, periodMealsWithParticipants) {
  const expenseMemberIds = new Set(periodExpenses.map((e) => e.paidByMemberId));
  const mealMemberIds = new Set();
  for (const item of periodMealsWithParticipants) {
    for (const p of item.participants) {
      mealMemberIds.add(p.memberId);
    }
  }

  const relevantMembers = allMembers.filter(
    (m) => m.isActive || expenseMemberIds.has(m.id) || mealMemberIds.has(m.id)
  );

  // Sum expenses in integer paise to prevent floating-point drift
  const totalExpensePaise = periodExpenses.reduce((acc, e) => acc + Math.round(e.amount * 100), 0);
  const totalExpenseExact = totalExpensePaise / 100;
  const totalMeals = periodMealsWithParticipants.reduce((acc, m) => acc + m.participants.length, 0);

  const mealRateExact = totalMeals > 0 ? totalExpenseExact / totalMeals : 0;
  const mealRateDisplay = roundHalfUp(mealRateExact, 2);

  const expensesByMember = new Map();
  for (const exp of periodExpenses) {
    if (!expensesByMember.has(exp.paidByMemberId)) {
      expensesByMember.set(exp.paidByMemberId, []);
    }
    expensesByMember.get(exp.paidByMemberId).push(exp);
  }

  const lunchCounts = new Map();
  const dinnerCounts = new Map();
  for (const item of periodMealsWithParticipants) {
    const targetMap = item.entry.mealSession === "LUNCH" ? lunchCounts : dinnerCounts;
    for (const p of item.participants) {
      targetMap.set(p.memberId, (targetMap.get(p.memberId) || 0) + 1);
    }
  }

  const rows = relevantMembers.map((member) => {
    const lunchMeals = lunchCounts.get(member.id) || 0;
    const dinnerMeals = dinnerCounts.get(member.id) || 0;
    const memberMeals = lunchMeals + dinnerMeals;
    const memberExpenses = expensesByMember.get(member.id) || [];
    const marketPaymentsPaise = memberExpenses.reduce((acc, e) => acc + Math.round(e.amount * 100), 0);
    const marketPayments = marketPaymentsPaise / 100;
    const totalDeposit = roundHalfUp(member.initialBalance + marketPayments, 2);

    const exactMealCost = totalMeals > 0 ? mealRateExact * memberMeals : 0;
    const displayMealCost = roundHalfUp(exactMealCost, 2);

    // Due = Meal Cost - Total Deposit (Negative = Get, Positive = Pay)
    const displayDue = roundHalfUp(displayMealCost - totalDeposit, 2);

    return {
      member,
      totalMeals: memberMeals,
      lunchMeals,
      dinnerMeals,
      initialBalance: member.initialBalance,
      marketPayments,
      totalDeposit,
      displayMealCost,
      displayDue,
      isGet: displayDue < 0,
      isPay: displayDue > 0,
      isSettled: displayDue === 0,
      memberExpenses,
    };
  });

  const totalDeposits = roundHalfUp(rows.reduce((a, r) => a + r.totalDeposit, 0), 2);
  const totalMealCostDisplay = roundHalfUp(rows.reduce((a, r) => a + r.displayMealCost, 0), 2);
  const totalDueToPay = roundHalfUp(
    rows.filter((r) => r.displayDue > 0).reduce((a, r) => a + r.displayDue, 0),
    2
  );
  const totalGetBack = roundHalfUp(
    rows.filter((r) => r.displayDue < 0).reduce((a, r) => a + Math.abs(r.displayDue), 0),
    2
  );
  const netBalanceDisplay = roundHalfUp(rows.reduce((a, r) => a + r.displayDue, 0), 2);

  return {
    period,
    totalMembers: relevantMembers.length,
    totalMeals,
    totalExpense: roundHalfUp(totalExpenseExact, 2),
    mealRateExact,
    mealRateDisplay,
    totalDeposits,
    totalMealCostDisplay,
    totalDueToPay,
    totalGetBack,
    netBalanceDisplay,
    rows,
  };
}

function computeAllPeriodData(backup) {
  const participantsByEntry = new Map();
  for (const mp of backup.mealParticipants) {
    if (!participantsByEntry.has(mp.mealEntryId)) {
      participantsByEntry.set(mp.mealEntryId, []);
    }
    participantsByEntry.get(mp.mealEntryId).push(mp);
  }

  const mealsWithParticipants = backup.mealEntries.map((entry) => ({
    entry,
    participants: participantsByEntry.get(entry.id) || [],
  }));

  const expensesByPeriod = new Map();
  for (const exp of backup.marketExpenses) {
    if (!expensesByPeriod.has(exp.periodId)) expensesByPeriod.set(exp.periodId, []);
    expensesByPeriod.get(exp.periodId).push(exp);
  }

  const mealsByPeriod = new Map();
  for (const item of mealsWithParticipants) {
    const pid = item.entry.periodId;
    if (!mealsByPeriod.has(pid)) mealsByPeriod.set(pid, []);
    mealsByPeriod.get(pid).push(item);
  }

  const sortedPeriods = [...backup.mealPeriods].sort((a, b) => b.startDate - a.startDate);
  const summariesByPeriod = new Map();
  for (const period of sortedPeriods) {
    summariesByPeriod.set(
      period.id,
      calculatePeriodSummary(
        period,
        backup.teamMembers,
        expensesByPeriod.get(period.id) || [],
        mealsByPeriod.get(period.id) || []
      )
    );
  }

  return {
    sortedPeriods,
    expensesByPeriod,
    mealsByPeriod,
    summariesByPeriod,
    membersMap: new Map(backup.teamMembers.map((m) => [m.id, m])),
  };
}

// ============================================================================
// UI Status & Loading Management
// ============================================================================

let statusAutoHideTimer = null;

function showStatusBanner(type, message, autoDismissMs = 0) {
  if (statusAutoHideTimer) {
    clearTimeout(statusAutoHideTimer);
    statusAutoHideTimer = null;
  }
  dom.statusBarContainer.innerHTML = `
    <div class="status-banner ${type}" role="${type === "error" ? "alert" : "status"}">
      <span>${escapeHtml(message)}</span>
      <button class="status-banner-dismiss" type="button" aria-label="Dismiss">&times;</button>
    </div>
  `;
  const dismissBtn = dom.statusBarContainer.querySelector(".status-banner-dismiss");
  if (dismissBtn) {
    dismissBtn.addEventListener("click", () => {
      dom.statusBarContainer.innerHTML = "";
    });
  }
  if (autoDismissMs > 0) {
    statusAutoHideTimer = setTimeout(() => {
      dom.statusBarContainer.innerHTML = "";
    }, autoDismissMs);
  }
}

function setLoadingUi(isLoading) {
  state.isLoading = isLoading;
  dom.refreshDataBtn.disabled = isLoading;
  dom.refreshDataBtn.classList.toggle("loading", isLoading);
  if (dom.infoRefreshBtn) dom.infoRefreshBtn.disabled = isLoading;

  if (isLoading && !state.backup) {
    dom.loadingView.classList.remove("hidden");
    dom.errorView.classList.add("hidden");
    dom.loadedApp.classList.add("hidden");
  } else if (isLoading && state.backup) {
    showStatusBanner("info", "Loading data...");
  }
}

function showFatalError(title, detail) {
  dom.loadingView.classList.add("hidden");
  dom.loadedApp.classList.add("hidden");
  dom.errorView.classList.remove("hidden");
  dom.errorTitle.textContent = title;
  dom.errorDetail.textContent = detail || "অনুগ্রহ করে আবার চেষ্টা করুন।";
  dom.railLastSync.textContent = title;
  showStatusBanner("error", title);
}

// ============================================================================
// Data Loading Flow
// ============================================================================

async function loadBackupData(isManualRefresh = false) {
  if (state.isLoading) return;
  setLoadingUi(true);

  try {
    const rawJson = await fetchLatestBackupFromFirebase();
    const validated = validateBackupData(rawJson);

    state.backup = validated;
    state.currencySymbol = validated.appSettings?.currencySymbol || "₹";
    state.lastLoadedAt = Date.now();

    const preferredPeriodId =
      state.selectedPeriodId ??
      validated.appSettings?.lastSelectedPeriodId ??
      validated.mealPeriods[0]?.id ??
      null;

    const validPeriod = validated.mealPeriods.find((p) => p.id === preferredPeriodId);
    state.selectedPeriodId = validPeriod
      ? validPeriod.id
      : (validated.mealPeriods[0]?.id ?? null);

    dom.loadingView.classList.add("hidden");
    dom.errorView.classList.add("hidden");
    dom.loadedApp.classList.remove("hidden");

    renderAll();

    showStatusBanner("success", "Successfully loaded.", isManualRefresh ? 3500 : 2800);
  } catch (err) {
    const userMsg = err instanceof BackupLoadError ? err.userMessage : "Failed to load data.";
    const detail = err instanceof BackupLoadError ? err.detail : (err?.message || "");

    if (state.backup) {
      // Keep previously loaded data visible if a manual refresh fails, and clearly report the error
      showStatusBanner("error", `${userMsg}${detail ? ` (${detail})` : ""}`);
    } else {
      showFatalError(userMsg, detail);
    }
  } finally {
    setLoadingUi(false);
  }
}

// ============================================================================
// Rendering Functions
// ============================================================================

function getActiveContext() {
  const backup = state.backup;
  const computed = computeAllPeriodData(backup);
  const activePeriod =
    computed.sortedPeriods.find((p) => p.id === state.selectedPeriodId) ||
    computed.sortedPeriods[0] ||
    null;

  const activeSummary = activePeriod
    ? computed.summariesByPeriod.get(activePeriod.id)
    : calculatePeriodSummary(null, backup.teamMembers, [], []);

  const activeExpenses = activePeriod ? computed.expensesByPeriod.get(activePeriod.id) || [] : [];
  const activeMeals = activePeriod ? computed.mealsByPeriod.get(activePeriod.id) || [] : [];

  return { backup, computed, activePeriod, activeSummary, activeExpenses, activeMeals };
}

function renderAll() {
  if (!state.backup) return;
  const ctx = getActiveContext();

  // Header welcome
  const userName = ctx.backup.userProfile?.name?.trim();
  dom.headerWelcome.textContent = userName ? `স্বাগতম, ${userName}` : "Messer Hisab";

  const exportedText = formatTimestampLocal(ctx.backup.exportedAt);
  dom.backupTimestampPill.textContent = `Backup: ${exportedText}`;
  dom.railLastSync.textContent = `Updated: ${exportedText}`;

  renderPeriodSelector(ctx);
  renderHomeView(ctx);
  renderExpensesView(ctx);
  renderMealBillView(ctx);
  renderInfoView(ctx);
}

function renderPeriodSelector(ctx) {
  if (ctx.computed.sortedPeriods.length === 0) {
    dom.periodChips.innerHTML = `<span class="section-sub">কোনো Period পাওয়া যায়নি</span>`;
    return;
  }

  dom.periodChips.innerHTML = ctx.computed.sortedPeriods
    .map((p) => {
      const active = p.id === ctx.activePeriod?.id;
      return `
        <button
          type="button"
          class="period-chip ${active ? "active" : ""}"
          data-period-id="${p.id}"
          role="tab"
          aria-selected="${active}"
        >
          ${escapeHtml(p.periodName)}
        </button>
      `;
    })
    .join("");

  dom.periodChips.querySelectorAll(".period-chip").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.selectedPeriodId = Number(btn.dataset.periodId);
      state.expenseDateFilter = "";
      state.expensePayerFilter = "";
      renderAll();
    });
  });
}

function renderHomeView(ctx) {
  const { backup, computed, activePeriod, activeSummary } = ctx;
  const activeMemberCount = backup.teamMembers.filter((m) => m.isActive).length;

  // Meal Rate Highlight Banner
  dom.dashMealRateValue.textContent = formatRupee(activeSummary.mealRateDisplay);
  dom.dashMealRateSub.textContent =
    activeSummary.totalMeals === 0
      ? "এখনও কোনো মিল যোগ হয়নি"
      : `${activeSummary.totalMeals} টি মিলের গড় হিসাব`;

  // 6 Summary Cards (Exact mirror of DashboardSummaryGrid)
  const cards = [
    {
      title: "Total Team",
      subtitle: "মোট সদস্য সংখ্যা",
      value: String(activeMemberCount),
      iconClass: "blue",
      valClass: "",
      svg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path><circle cx="9" cy="7" r="4"></circle><path d="M23 21v-2a4 4 0 0 0-3-3.87"></path><path d="M16 3.13a4 4 0 0 1 0 7.75"></path></svg>`,
    },
    {
      title: "Total Meals",
      subtitle: "মোট মিল সংখ্যা",
      value: String(activeSummary.totalMeals),
      iconClass: "accent",
      valClass: "",
      svg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 2v7c0 1.1.9 2 2 2h4a2 2 0 0 0 2-2V2"></path><path d="M7 2v20"></path><path d="M21 15V2v0a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2h3Zm0 0v7"></path></svg>`,
    },
    {
      title: "Total Expense",
      subtitle: "মোট বাজার খরচ",
      value: formatCompactRupee(activeSummary.totalExpense),
      iconClass: "amber",
      valClass: "",
      svg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="9" cy="21" r="1"></circle><circle cx="20" cy="21" r="1"></circle><path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6"></path></svg>`,
    },
    {
      title: "Total Deposit",
      subtitle: "মোট জমা",
      value: formatCompactRupee(activeSummary.totalDeposits),
      iconClass: "accent",
      valClass: "",
      svg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12V7H5a2 2 0 0 1 0-4h14v4"></path><path d="M3 5v14a2 2 0 0 0 2 2h16v-5"></path><path d="M18 12a2 2 0 0 0 0 4h4v-4Z"></path></svg>`,
    },
    {
      title: "Total Due (Pay)",
      subtitle: "মোট বাকি টাকা",
      value: formatRupee(activeSummary.totalDueToPay),
      iconClass: "red",
      valClass: "red",
      svg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 18 13.5 8.5 8.5 13.5 1 6"></polyline><polyline points="17 18 23 18 23 12"></polyline></svg>`,
    },
    {
      title: "Total Get",
      subtitle: "মোট ফেরতযোগ্য টাকা",
      value: formatRupee(activeSummary.totalGetBack),
      iconClass: "green",
      valClass: "green",
      svg: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 6 13.5 15.5 8.5 10.5 1 18"></polyline><polyline points="17 6 23 6 23 12"></polyline></svg>`,
    },
  ];

  dom.dashboardSummaryGrid.innerHTML = cards
    .map(
      (c) => `
      <article class="metric-card">
        <div class="metric-top">
          <span class="metric-title">${escapeHtml(c.title)}</span>
          <span class="metric-icon ${c.iconClass}" aria-hidden="true">${c.svg}</span>
        </div>
        <div class="metric-value ${c.valClass}">${escapeHtml(c.value)}</div>
        <div class="metric-subtitle">${escapeHtml(c.subtitle)}</div>
      </article>
    `
    )
    .join("");

  // Team Members Section
  dom.teamActiveCountLabel.textContent = `মোট ${activeMemberCount} জন সক্রিয় সদস্য`;
  dom.memberSearchWrap.classList.toggle("hidden", backup.teamMembers.length < 4);

  const rowsByMemberId = new Map(activeSummary.rows.map((r) => [r.member.id, r]));
  const query = state.memberSearch.trim().toLowerCase();
  const filteredMembers = query
    ? backup.teamMembers.filter((m) => m.name.toLowerCase().includes(query))
    : backup.teamMembers;

  if (filteredMembers.length === 0) {
    dom.teamMembersList.innerHTML = `<div class="empty-box">কোনো সদস্য পাওয়া যায়নি।</div>`;
  } else {
    dom.teamMembersList.innerHTML = filteredMembers
      .map((member) => {
        const row = rowsByMemberId.get(member.id);
        const mealsCount = row ? row.totalMeals : 0;
        const depositText = row ? formatCompactRupee(row.totalDeposit) : formatCompactRupee(member.initialBalance);
        const pillClass = row ? (row.isGet ? "get" : row.isPay ? "pay" : "settled") : "settled";
        const balanceLabel = row ? formatSignedBalance(row.displayDue) : "₹0.00 (Settled)";
        const customFields = extractCustomFields(member, KNOWN_MEMBER_KEYS);
        const customHtml = customFields
          .map((cf) => `<span class="custom-field-pill">${escapeHtml(cf.key)}: ${escapeHtml(cf.value)}</span>`)
          .join("");

        return `
          <button type="button" class="member-card ${member.isActive ? "" : "inactive"}" data-member-id="${member.id}">
            <div class="member-avatar" aria-hidden="true">${escapeHtml(member.name.slice(0, 1).toUpperCase())}</div>
            <div class="member-info">
              <div class="member-name-row">
                <span class="member-name">${escapeHtml(member.name)}</span>
                ${member.isActive ? "" : `<span class="inactive-badge">Inactive</span>`}
              </div>
              <div class="member-meta">জমা: ${escapeHtml(depositText)} • Initial: ${escapeHtml(formatCompactRupee(member.initialBalance))}</div>
              ${customHtml ? `<div class="expense-meta-row">${customHtml}</div>` : ""}
            </div>
            <div class="member-right">
              <span class="balance-pill ${pillClass}">${escapeHtml(balanceLabel)}</span>
              <span class="member-meals-mini">${mealsCount} Meals</span>
            </div>
          </button>
        `;
      })
      .join("");

    dom.teamMembersList.querySelectorAll(".member-card").forEach((card) => {
      card.addEventListener("click", () => {
        const id = Number(card.dataset.memberId);
        const row = rowsByMemberId.get(id);
        if (row) openMemberDetailModal(row, activeSummary);
      });
    });
  }

  // Monthly Meal & Expenses Period Cards
  if (computed.sortedPeriods.length === 0) {
    dom.homePeriodCards.innerHTML = `<div class="empty-box">কোনো Meal &amp; Expenses period পাওয়া যায়নি।</div>`;
  } else {
    dom.homePeriodCards.innerHTML = computed.sortedPeriods
      .map((period) => {
        const s = computed.summariesByPeriod.get(period.id);
        const isSelected = period.id === activePeriod?.id;
        return `
          <article class="period-card ${isSelected ? "selected" : ""}">
            <div class="period-card-top">
              <div>
                <div class="period-card-name">${escapeHtml(period.periodName)}</div>
                <div class="period-card-range">${escapeHtml(formatPeriodRangeUtc(period.startDate, period.endDate))}</div>
              </div>
              ${isSelected ? `<span class="sync-meta-pill">Active</span>` : ""}
            </div>
            <div class="period-mini-stats">
              <div>
                <span class="mini-stat-label">মোট বাজার</span>
                <span class="mini-stat-val">${escapeHtml(formatCompactRupee(s?.totalExpense || 0))}</span>
              </div>
              <div>
                <span class="mini-stat-label">Total Meals</span>
                <span class="mini-stat-val">${s?.totalMeals || 0}</span>
              </div>
              <div>
                <span class="mini-stat-label">Meal Rate</span>
                <span class="mini-stat-val">${escapeHtml(formatRupee(s?.mealRateDisplay || 0))}</span>
              </div>
            </div>
            <div class="period-card-actions">
              <button type="button" class="outline-btn" data-open-expenses="${period.id}">বাজার ও মিল</button>
              <button type="button" class="primary-btn" data-open-bill="${period.id}">হিসাব দেখুন →</button>
            </div>
          </article>
        `;
      })
      .join("");

    dom.homePeriodCards.querySelectorAll("[data-open-expenses]").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.selectedPeriodId = Number(btn.dataset.openExpenses);
        switchTab("expenses");
        renderAll();
      });
    });

    dom.homePeriodCards.querySelectorAll("[data-open-bill]").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.selectedPeriodId = Number(btn.dataset.openBill);
        switchTab("meals");
        renderAll();
      });
    });
  }
}

function renderExpensesView(ctx) {
  const { computed, activeSummary, activeExpenses, activeMeals } = ctx;

  dom.expTotalExpense.textContent = formatCompactRupee(activeSummary.totalExpense);
  dom.expTotalMeals.textContent = String(activeSummary.totalMeals);
  dom.expMealRate.textContent = formatRupee(activeSummary.mealRateDisplay);
  dom.subtabMarketCount.textContent = String(activeExpenses.length);
  dom.subtabMealsCount.textContent = String(activeSummary.totalMeals);

  // Populate payer & date filter selects safely preserving current choice
  const payerIds = [...new Set(activeExpenses.map((e) => e.paidByMemberId))];
  dom.expenseMemberFilter.innerHTML =
    `<option value="">সব সদস্য (All Payers)</option>` +
    payerIds
      .map((id) => {
        const name = computed.membersMap.get(id)?.name || `Member #${id}`;
        const sel = String(id) === state.expensePayerFilter ? "selected" : "";
        return `<option value="${id}" ${sel}>${escapeHtml(name)}</option>`;
      })
      .join("");

  const uniqueDates = [...new Set(activeExpenses.map((e) => e.date))].sort((a, b) => b - a);
  dom.expenseDateFilter.innerHTML =
    `<option value="">সব তারিখ (All Dates)</option>` +
    uniqueDates
      .map((d) => {
        const sel = String(d) === state.expenseDateFilter ? "selected" : "";
        return `<option value="${d}" ${sel}>${escapeHtml(formatSlashDateUtc(d))}</option>`;
      })
      .join("");

  // Individual payer expense summary chips
  dom.memberExpenseSummaryChips.innerHTML = activeSummary.rows
    .filter((r) => r.marketPayments > 0)
    .sort((a, b) => b.marketPayments - a.marketPayments)
    .map(
      (r) =>
        `<span class="payer-chip">${escapeHtml(r.member.name)}: ${escapeHtml(formatCompactRupee(r.marketPayments))}</span>`
    )
    .join("");

  // Filter market expenses
  const q = state.expenseSearch.trim().toLowerCase();
  const filteredExpenses = activeExpenses.filter((exp) => {
    if (state.expensePayerFilter && String(exp.paidByMemberId) !== state.expensePayerFilter) {
      return false;
    }
    if (state.expenseDateFilter && String(exp.date) !== state.expenseDateFilter) {
      return false;
    }
    if (!q) return true;
    const payerName = (computed.membersMap.get(exp.paidByMemberId)?.name || "").toLowerCase();
    return (
      exp.description.toLowerCase().includes(q) ||
      exp.notes.toLowerCase().includes(q) ||
      payerName.includes(q)
    );
  });

  // Group expenses by date descending
  if (filteredExpenses.length === 0) {
    dom.groupedExpensesList.innerHTML = `<div class="empty-box">${
      activeExpenses.length === 0
        ? "এই Period-এ এখনও কোনো বাজারের এন্ট্রি নেই।"
        : "খোঁজা অনুযায়ী কোনো বাজারের হিসাব পাওয়া যায়নি।"
    }</div>`;
  } else {
    const byDate = new Map();
    for (const exp of filteredExpenses) {
      if (!byDate.has(exp.date)) byDate.set(exp.date, []);
      byDate.get(exp.date).push(exp);
    }
    const sortedDates = [...byDate.keys()].sort((a, b) => b - a);

    dom.groupedExpensesList.innerHTML = sortedDates
      .map((dateUtc) => {
        const dayItems = byDate.get(dateUtc);
        const dayTotalPaise = dayItems.reduce((acc, e) => acc + Math.round(e.amount * 100), 0);
        const rowsHtml = dayItems
          .map((exp) => {
            const payerName = computed.membersMap.get(exp.paidByMemberId)?.name || "Unknown";
            const customFields = extractCustomFields(exp, KNOWN_EXPENSE_KEYS);
            const customHtml = customFields
              .map(
                (cf) =>
                  `<span class="custom-field-pill">${escapeHtml(cf.key)}: ${escapeHtml(cf.value)}</span>`
              )
              .join("");

            return `
              <div class="expense-row">
                <div>
                  <div class="expense-desc">${escapeHtml(exp.description)}</div>
                  <div class="expense-meta-row">
                    <span class="payer-pill">Paid by: ${escapeHtml(payerName)}</span>
                    ${exp.notes ? `<span class="expense-notes">${escapeHtml(exp.notes)}</span>` : ""}
                    ${customHtml}
                  </div>
                </div>
                <div class="expense-amount">${escapeHtml(formatCompactRupee(exp.amount))}</div>
              </div>
            `;
          })
          .join("");

        return `
          <article class="day-card">
            <div class="day-card-header">
              <span class="day-card-date">${escapeHtml(formatDateWithBengaliDayUtc(dateUtc))}</span>
              <span class="day-total-badge">${escapeHtml(formatCompactRupee(dayTotalPaise / 100))}</span>
            </div>
            <div>${rowsHtml}</div>
          </article>
        `;
      })
      .join("");
  }

  // Member-wise Meal Breakdown Strip
  dom.memberMealBreakdownStrip.innerHTML = `
    <h3 class="meal-summary-heading">সদস্য অনুযায়ী মোট মিল (${activeSummary.totalMeals} টি)</h3>
    <div class="meal-counts-grid">
      ${activeSummary.rows
        .map(
          (r) =>
            `<span class="meal-count-pill">${escapeHtml(r.member.name)}: ${r.totalMeals} (দুপুর ${r.lunchMeals}, রাত ${r.dinnerMeals})</span>`
        )
        .join("")}
    </div>
  `;

  // Daily Meals Grouped by Date
  if (activeMeals.length === 0) {
    dom.groupedMealsList.innerHTML = `<div class="empty-box">এই Period-এ এখনও কোনো দৈনিক মিলের রেকর্ড নেই।</div>`;
  } else {
    const mealsByDate = new Map();
    for (const item of activeMeals) {
      const d = item.entry.date;
      if (!mealsByDate.has(d)) mealsByDate.set(d, []);
      mealsByDate.get(d).push(item);
    }
    const sortedMealDates = [...mealsByDate.keys()].sort((a, b) => b - a);

    dom.groupedMealsList.innerHTML = sortedMealDates
      .map((dateUtc) => {
        const entries = mealsByDate.get(dateUtc);
        const lunch = entries.find((e) => e.entry.mealSession === "LUNCH");
        const dinner = entries.find((e) => e.entry.mealSession === "DINNER");
        const lunchNames = (lunch?.participants || [])
          .map((p) => computed.membersMap.get(p.memberId)?.name)
          .filter(Boolean);
        const dinnerNames = (dinner?.participants || [])
          .map((p) => computed.membersMap.get(p.memberId)?.name)
          .filter(Boolean);
        const dayCount = lunchNames.length + dinnerNames.length;

        const renderChips = (names) =>
          names.length === 0
            ? `<span class="meal-none-text">কেউ খায়নি (0)</span>`
            : `<div class="meal-chips">${names
                .map((n) => `<span class="meal-member-chip">${escapeHtml(n)}</span>`)
                .join("")}</div>`;

        return `
          <article class="day-card">
            <div class="day-card-header">
              <span class="day-card-date">${escapeHtml(formatDateWithBengaliDayUtc(dateUtc))}</span>
              <span class="day-total-badge">${dayCount} Meals</span>
            </div>
            <div class="meal-day-body">
              <div>
                <div class="meal-session-label lunch">দুপুর (Lunch) — ${lunchNames.length} টি</div>
                ${renderChips(lunchNames)}
              </div>
              <div class="session-divider"></div>
              <div>
                <div class="meal-session-label dinner">রাত (Dinner) — ${dinnerNames.length} টি</div>
                ${renderChips(dinnerNames)}
              </div>
            </div>
          </article>
        `;
      })
      .join("");
  }
}

function renderMealBillView(ctx) {
  const { activePeriod, activeSummary } = ctx;

  dom.billPeriodLabel.textContent = activePeriod
    ? `${activePeriod.periodName} (${formatPeriodRangeUtc(activePeriod.startDate, activePeriod.endDate)})`
    : "No Period Selected";
  dom.billMembersCount.textContent = String(activeSummary.totalMembers);
  dom.billTotalMeals.textContent = String(activeSummary.totalMeals);
  dom.billTotalExpense.textContent = formatCompactRupee(activeSummary.totalExpense);
  dom.billMealRate.textContent = formatRupee(activeSummary.mealRateDisplay);

  if (activeSummary.rows.length === 0) {
    dom.billTableBody.innerHTML = `<tr><td colspan="5" style="text-align:center;padding:20px;color:#475569;">কোনো সদস্যের তথ্য নেই</td></tr>`;
    dom.billTableFoot.innerHTML = "";
    dom.billFooterSummary.textContent = "";
    return;
  }

  dom.billTableBody.innerHTML = activeSummary.rows
    .map((row) => {
      const dueClass = row.isGet ? "due-text-get" : row.isPay ? "due-text-pay" : "due-text-settled";
      return `
        <tr data-bill-member-id="${row.member.id}">
          <td class="col-name">${escapeHtml(row.member.name)}</td>
          <td class="col-meal">${row.totalMeals}</td>
          <td class="col-num">${escapeHtml(formatCompactRupee(row.totalDeposit))}</td>
          <td class="col-num">${escapeHtml(formatRupee(row.displayMealCost))}</td>
          <td class="col-due ${dueClass}">${escapeHtml(formatSignedBalance(row.displayDue))}</td>
        </tr>
      `;
    })
    .join("");

  dom.billTableBody.querySelectorAll("tr[data-bill-member-id]").forEach((tr) => {
    tr.addEventListener("click", () => {
      const id = Number(tr.dataset.billMemberId);
      const row = activeSummary.rows.find((r) => r.member.id === id);
      if (row) openMemberDetailModal(row, activeSummary);
    });
  });

  dom.billTableFoot.innerHTML = `
    <tr>
      <td class="col-name">Total</td>
      <td class="col-meal">${activeSummary.totalMeals}</td>
      <td class="col-num">${escapeHtml(formatCompactRupee(activeSummary.totalDeposits))}</td>
      <td class="col-num">${escapeHtml(formatRupee(activeSummary.totalMealCostDisplay))}</td>
      <td class="col-due">${escapeHtml(formatIndianNumber(Math.abs(activeSummary.netBalanceDisplay), 2))}</td>
    </tr>
  `;

  dom.billFooterSummary.innerHTML = `
    মোট ফেরত (Total Get): <span class="due-text-get">${escapeHtml(formatRupee(activeSummary.totalGetBack))}</span>
    &nbsp;•&nbsp;
    মোট বাকি (Total Pay): <span class="due-text-pay">${escapeHtml(formatRupee(activeSummary.totalDueToPay))}</span>
  `;
}

function renderInfoView(ctx) {
  const { backup } = ctx;
  const profile = backup.userProfile;

  dom.infoProfileBody.innerHTML = `
    <div class="kv-row">
      <span class="kv-label">User Name</span>
      <span class="kv-val">${escapeHtml(profile?.name || "Not Available")}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Mobile Number</span>
      <span class="kv-val">${escapeHtml(profile?.mobileNumber || "-")}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Profile Updated</span>
      <span class="kv-val">${profile?.updatedAt ? escapeHtml(formatTimestampLocal(profile.updatedAt)) : "-"}</span>
    </div>
  `;

  dom.infoBackupBody.innerHTML = `
    <div class="kv-row">
      <span class="kv-label">Backup Filename</span>
      <span class="kv-val">${escapeHtml(BACKUP_FILE_NAME)}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Firebase Storage Path</span>
      <span class="kv-val">${escapeHtml(BACKUP_STORAGE_PATH)}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Schema Version</span>
      <span class="kv-val">v${backup.schemaVersion}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Last Exported (App)</span>
      <span class="kv-val">${escapeHtml(formatTimestampLocal(backup.exportedAt))}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Last Loaded (Web)</span>
      <span class="kv-val">${state.lastLoadedAt ? escapeHtml(formatTimestampLocal(state.lastLoadedAt)) : "-"}</span>
    </div>
    <div class="kv-row">
      <span class="kv-label">Total Records</span>
      <span class="kv-val">${backup.teamMembers.length} Members • ${backup.mealPeriods.length} Periods • ${backup.marketExpenses.length} Expenses • ${backup.mealEntries.length} Meal Sessions</span>
    </div>
  `;

  if (backup.exportedPdfs.length > 0) {
    dom.infoPdfsCard.classList.remove("hidden");
    dom.infoPdfsBody.innerHTML = backup.exportedPdfs
      .map(
        (pdf) => `
        <div class="pdf-meta-item">
          <div class="pdf-meta-name">${escapeHtml(pdf.fileName || "Report.pdf")}</div>
          <div class="pdf-meta-sub">${pdf.includesMarketDetails ? "Full Details" : "Summary Only"} • ${escapeHtml(formatTimestampLocal(pdf.exportedAt))}</div>
        </div>
      `
      )
      .join("");
  } else {
    dom.infoPdfsCard.classList.add("hidden");
  }
}

// ============================================================================
// Read-Only Modals
// ============================================================================

function openModal(title, badgeHtml, bodyHtml) {
  dom.modalTitle.textContent = title;
  dom.modalBadge.innerHTML = badgeHtml || "";
  dom.modalBody.innerHTML = bodyHtml;
  dom.modalBackdrop.classList.remove("hidden");
  document.body.style.overflow = "hidden";
}

function closeModal() {
  dom.modalBackdrop.classList.add("hidden");
  document.body.style.overflow = "";
}

function openMemberDetailModal(row, summary) {
  const pillClass = row.isGet ? "get" : row.isPay ? "pay" : "settled";
  const badgeHtml = `<span class="balance-pill ${pillClass}">${escapeHtml(formatSignedBalance(row.displayDue))}</span>`;

  const expensesSorted = [...row.memberExpenses].sort((a, b) => b.date - a.date);
  const expensesListHtml =
    expensesSorted.length === 0
      ? `<p class="section-sub">এই period-এ কোনো বাজারের এন্ট্রি নেই।</p>`
      : expensesSorted
          .map(
            (exp) => `
            <div class="modal-expense-item">
              <div>
                <div class="expense-desc">${escapeHtml(exp.description)}</div>
                <div class="section-sub">${escapeHtml(formatSlashDateUtc(exp.date))}${exp.notes ? ` • ${escapeHtml(exp.notes)}` : ""}</div>
              </div>
              <div class="expense-amount">${escapeHtml(formatCompactRupee(exp.amount))}</div>
            </div>
          `
          )
          .join("");

  const bodyHtml = `
    <div class="breakdown-box">
      <div class="breakdown-row"><span>Initial Balance</span><span>${escapeHtml(formatCompactRupee(row.initialBalance))}</span></div>
      <div class="breakdown-row"><span>Total Market Payments</span><span>${escapeHtml(formatCompactRupee(row.marketPayments))}</span></div>
      <div class="breakdown-row bold"><span>Total Deposit</span><span>${escapeHtml(formatCompactRupee(row.totalDeposit))}</span></div>
      <div class="breakdown-divider"></div>
      <div class="breakdown-row"><span>Total Meals</span><span>${row.totalMeals} (দুপুর ${row.lunchMeals}, রাত ${row.dinnerMeals})</span></div>
      <div class="breakdown-row"><span>Meal Rate</span><span>${escapeHtml(formatRupee(summary.mealRateDisplay))}</span></div>
      <div class="breakdown-row bold"><span>Total Meal Cost</span><span>${escapeHtml(formatRupee(row.displayMealCost))}</span></div>
      <div class="breakdown-divider"></div>
      <div class="breakdown-row bold"><span>Final Get / Pay</span><span>${escapeHtml(formatSignedBalance(row.displayDue))}</span></div>
    </div>
    <div>
      <h4 class="section-title" style="margin-bottom:8px;">বাজারের ইতিহাস (${expensesSorted.length})</h4>
      <div style="display:flex;flex-direction:column;gap:8px;">${expensesListHtml}</div>
    </div>
  `;

  openModal(row.member.name, badgeHtml, bodyHtml);
}

function openDepositsSummaryModal() {
  if (!state.backup) return;
  const { activeSummary } = getActiveContext();
  const rowsHtml = activeSummary.rows
    .map(
      (r) => `
      <div class="deposit-summary-row">
        <div>
          <div class="expense-desc">${escapeHtml(r.member.name)}</div>
          <div class="section-sub">Initial: ${escapeHtml(formatCompactRupee(r.initialBalance))} + বাজার: ${escapeHtml(formatCompactRupee(r.marketPayments))}</div>
        </div>
        <div class="expense-amount">${escapeHtml(formatCompactRupee(r.totalDeposit))}</div>
      </div>
    `
    )
    .join("");

  const bodyHtml = `
    <div style="display:flex;flex-direction:column;gap:8px;">
      ${rowsHtml || `<p class="section-sub">কোনো তথ্য নেই।</p>`}
    </div>
    <div class="breakdown-box">
      <div class="breakdown-row bold">
        <span>মোট জমা (Total Deposit)</span>
        <span>${escapeHtml(formatCompactRupee(activeSummary.totalDeposits))}</span>
      </div>
    </div>
  `;

  openModal("কে কত টাকা জমা দিয়েছে", "", bodyHtml);
}

// ============================================================================
// Navigation & Event Wiring
// ============================================================================

function switchTab(tabName) {
  state.activeTab = tabName;

  document.querySelectorAll(".tab-view").forEach((view) => {
    view.classList.toggle("hidden", view.dataset.view !== tabName);
  });

  document.querySelectorAll("[data-tab]").forEach((btn) => {
    const active = btn.dataset.tab === tabName;
    btn.classList.toggle("active", active);
    if (active) {
      btn.setAttribute("aria-current", "page");
    } else {
      btn.removeAttribute("aria-current");
    }
  });

  // Hide period selector on the Info tab for clean layout matching Android Settings
  dom.periodSelectorSection.classList.toggle("hidden", tabName === "info");
  window.scrollTo({ top: 0, behavior: "instant" });
}

function switchExpensesSubtab(subtab) {
  state.activeExpensesSubtab = subtab;
  const isMarket = subtab === "market";
  dom.subtabMarketBtn.classList.toggle("active", isMarket);
  dom.subtabMealsBtn.classList.toggle("active", !isMarket);
  dom.subtabMarketBtn.setAttribute("aria-selected", String(isMarket));
  dom.subtabMealsBtn.setAttribute("aria-selected", String(!isMarket));
  dom.subpanelMarket.classList.toggle("hidden", !isMarket);
  dom.subpanelDailyMeals.classList.toggle("hidden", isMarket);
}

function bindEvents() {
  document.querySelectorAll("[data-tab]").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  dom.subtabMarketBtn.addEventListener("click", () => switchExpensesSubtab("market"));
  dom.subtabMealsBtn.addEventListener("click", () => switchExpensesSubtab("daily-meals"));

  dom.refreshDataBtn.addEventListener("click", () => loadBackupData(true));
  dom.retryLoadBtn.addEventListener("click", () => loadBackupData(true));
  dom.infoRefreshBtn.addEventListener("click", () => loadBackupData(true));

  dom.memberSearchInput.addEventListener("input", (e) => {
    state.memberSearch = e.target.value;
    if (state.backup) renderHomeView(getActiveContext());
  });

  dom.expenseSearchInput.addEventListener("input", (e) => {
    state.expenseSearch = e.target.value;
    if (state.backup) renderExpensesView(getActiveContext());
  });

  dom.expenseMemberFilter.addEventListener("change", (e) => {
    state.expensePayerFilter = e.target.value;
    if (state.backup) renderExpensesView(getActiveContext());
  });

  dom.expenseDateFilter.addEventListener("change", (e) => {
    state.expenseDateFilter = e.target.value;
    if (state.backup) renderExpensesView(getActiveContext());
  });

  dom.openDepositsFromHomeBtn.addEventListener("click", openDepositsSummaryModal);
  dom.openDepositsFromExpBtn.addEventListener("click", openDepositsSummaryModal);
  dom.printBillBtn.addEventListener("click", () => window.print());

  dom.modalCloseBtn.addEventListener("click", closeModal);
  dom.modalOkBtn.addEventListener("click", closeModal);
  dom.modalBackdrop.addEventListener("click", (e) => {
    if (e.target === dom.modalBackdrop) closeModal();
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && !dom.modalBackdrop.classList.contains("hidden")) {
      closeModal();
    }
  });
}

// ============================================================================
// Bootstrap
// ============================================================================

updateHeaderClock();
setInterval(updateHeaderClock, 60_000);
bindEvents();
loadBackupData(false);
