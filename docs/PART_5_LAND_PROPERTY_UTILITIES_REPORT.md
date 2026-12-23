# JAMABANDI — Part 5: Land & Property Utilities Report

- **Date:** 2026-12-23
- **Application:** Jamabandi Haryana (`com.aistudio.jamabandiharyana.mvrkpx`)
- **Repository:** `https://github.com/Shubham312600/Jamabandi-`
- **Version:** `v1.1.42` (`versionCode = 44`, bumped from `1.1.41` / `versionCode = 43`)

> **Truthfulness Statement:** Reference Haryana stamp duty and registration fee slabs stored in this app are explicitly labeled **`unverified_reference`** (`effectiveDate = null`). They are **not** live-fetched from `jamabandi.nic.in`, **not** verified against the latest gazette notification, and **not** official valuations, tax demands, legal surveys, or legal advice.

---

## 1. Audit of Pre-Part-5 Calculator Issues

| Area | Before Part 5 (`calculator.ts`, `StampDutyCalculatorScreen.kt`) | Fixed in Part 5 |
|---|---|---|
| **Silent zero defaults** | `parseFloat(x) || 0` and `toDoubleOrNull() ?: 0.0` silently turned blank or invalid text into `₹0`. | Replaced with strict `parseLocalePositiveDecimal()` returning field-specific errors for blank (when required), negative, malformed, non-finite, and overflow values. |
| **Locale parsing** | Stripped commas ad-hoc without validation; negative inputs could slip through in raw state. | Supports Indian/Western thousands commas (`25,00,000.50`, `₹1,250,000`), rejects negative/junk inputs, and caps monetary values at `₹10,000 Crore` (`100,000,000,000`) and areas at `100,000,000`. |
| **Hardcoded rates mixed with formulas** | Urban `7%/6%/5%`, Rural `5%/4%/3%`, and registration slabs capped at `₹50,000` were embedded inside calculation functions with no source, effective date, or verification metadata. | Separated rate data into `HARYANA_STAMP_DUTY_RATE_SCHEDULE` (Web) and `HaryanaRateScheduleData.REFERENCE` (Android) with explicit `jurisdiction`, `source`, `effectiveDate: null`, `verificationStatus: 'unverified_reference'`, and `disclaimer`. |
| **No override or extra fees** | Users could not enter updated local stamp duty rates or separate legal/deed/mutation expenses. | Added optional **Custom Duty Rate % override** (`verificationStatus: 'user_override'`) and optional **user-entered additional fees** (clearly labeled as user-entered, not official demands). |
| **No Land Unit Converter** | Neither Web nor Android included Haryana land unit conversions. | Added full converter covering **Acre, Kanal, Marla, Sq Yard (Gaj), Sq Foot, Sq Metre, Hectare**, and **Bigha** with explicit **Pucca (3,025 sq yd) / Kacha (1,008.33 sq yd) / Custom Bigha** basis. |
| **No Measurement, History, or Export Tools** | No rough `Length × Width`, multi-shape add/subtract, history, or export existed. | Added multi-shape rough measurement builder (`m`/`ft`/`yd`, add/subtract, negative-net-area rejection, non-survey disclaimer), Web local history (`jamabandi_utility_history_v1`), and plain-text export. |
| **Web Discoverability** | Web `calculator.ts` had no dedicated screen in `TopNav`. | Added `src/screens/UtilitiesScreen.tsx` mounted on the new `Tools` tab in `TopNav.tsx` and `App.tsx`. |

---

## 2. Documented Formulas, Rates & Conversion Basis

### A. Stamp Duty & Registration Fee Reference Estimator
- **Assessed Basis Value:** `max(declaredTransactionValue, round(areaSqYd × collectorRatePerSqYd))` — accompanied by an explicit comparison-rule verification note advising users to confirm applicability for their deed category with the Sub-Registrar.
- **Reference Duty Percentages (`unverified_reference`, `effectiveDate: null`):**
  - Urban: Male `7%`, Joint `6%`, Female `5%`
  - Rural: Male `5%`, Joint `4%`, Female `3%`
- **Reference Registration Fee Slabs (`unverified_reference`, `effectiveDate: null`):**
  - `≤ ₹50,000` → `₹100`
  - `≤ ₹5,00,000` → `₹1,000`
  - `≤ ₹10,00,000` → `₹5,000`
  - `≤ ₹20,00,000` → `₹10,000`
  - `≤ ₹25,00,000` → `₹12,500`
  - `≤ ₹30,00,000` → `₹15,000`
  - `≤ ₹40,00,000` → `₹20,000`
  - `≤ ₹50,00,000` → `₹25,000`
  - `≤ ₹60,00,000` → `₹30,000`
  - `≤ ₹70,00,000` → `₹35,000`
  - `≤ ₹80,00,000` → `₹40,000`
  - `≤ ₹90,00,000` → `₹45,000`
  - `> ₹90,00,000` → `₹50,000` (cap)
- **Rounding & Formula:** `stampDuty = round(assessedBasisValue × dutyRatePercent / 100)`; `totalEstimatedCost = stampDuty + registrationFee + userEnteredExtraFees`.
- **Reproducibility:** Every calculation prints the exact formula string, rate source, verification status, inputs snapshot, and disclaimer.

### B. Exact Land Conversion Constants
Rooted in exact international yard/foot definitions (`1 sq yd = 0.83612736 m²`, `1 sq ft = 0.09290304 m²`):
- `1 Marla = 30.25 sq yd` (`272.25 sq ft`)
- `1 Kanal = 20 Marla = 605 sq yd` (`5,445 sq ft`)
- `1 Acre = 8 Kanal = 160 Marla = 4,840 sq yd` (`43,560 sq ft`)
- `1 Hectare = 10,000 m²`
- **Bigha (Never Assumed Universal — Configurable Explicitly):**
  - `pucca_bigha`: `3,025 sq yd` (`5 kanal`)
  - `kacha_bigha`: `3,025 / 3 ≈ 1,008.3333 sq yd` (`1/3 Pucca Bigha`)
  - `custom_bigha`: explicit user-entered `sq yd` per Bigha (validated positive and bounded)

### C. Rough Multi-Shape Measurement Builder
- Computes rectangular `Length × Width` (`m`, `ft`, `yd`) or direct-area shapes with `+ Add` / `− Subtract` operations.
- Rejects negative net area explicitly and displays: *"Rough non-survey calculation for planning only — not valid for legal boundary or official survey measurements."*

---

## 3. Files Created / Modified in Part 5

- `/src/utils/calculator.ts` — separated rate schedule metadata, strict locale parser, `estimateStampDutyDetailed()`, Haryana land conversion engine with configurable Bigha basis, multi-shape rough area calculator, and history/export helpers (preserving legacy `calculateStampDuty()` & `calculateHaryanaRegFee()` signatures).
- `/src/screens/UtilitiesScreen.tsx` — interactive Web UI for Stamp Duty Estimator, Land Converter, Rough Area Builder, and Saved History & Export.
- `/src/components/TopNav.tsx`, `/src/App.tsx` — added `Tools` tab mounting `UtilitiesScreen`.
- `/app/src/main/java/com/example/data/utilities/LandUtilities.kt` — pure Kotlin mirror of separated rate metadata, strict validation, Haryana conversions, and rough multi-shape calculations.
- `/app/src/main/java/com/example/ui/screens/StampDutyCalculatorScreen.kt` — upgraded with 3-section switcher (`Stamp Duty`, `Land Converter`, `Rough Area`), inline field errors, rate-status warning banner, custom rate override, user-entered extra fees, and transparent formula/source/disclaimer output.
- `/src/utils/landUtilities.test.ts` & `/app/src/test/java/com/example/VaultAndUtilitiesTest.kt` — synthetic unit tests for Part 5.
- `/app/build.gradle.kts`, `/package.json`, `/docs/NIC_HARYANA_AUTHORIZATION_REQUEST.md` — version bumped to **`v1.1.42` (`versionCode = 44`)**.

---

## 4. Verification & Remaining Blockers

- **Verified Here:** `tsc --noEmit`, `tsx --test` (including `src/utils/landUtilities.test.ts` and existing `src/utils/jamabandi.test.ts`), Kotlin delimiter balance check, `compile_applet`, and `lint_applet`.
- **Unverified / External Blockers:**
  1. Official current Haryana Stamp Duty rates & collector-rate comparison rules remain **unverified** live (requires checking the latest Haryana Revenue Department notification or authorized `jamabandi.nic.in` access).
  2. Android `VaultAndUtilitiesTest.kt` and Compose UI rendering of `StampDutyCalculatorScreen.kt` must be compiled and verified in a local Android SDK or GitHub Actions CI environment (no `.git/`, JDK, Gradle, or Android SDK exists in this container).
