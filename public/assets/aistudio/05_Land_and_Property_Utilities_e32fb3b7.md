# JAMABANDI — PART 5: LAND & PROPERTY UTILITIES

**Repository:** `Shubham312600/Jamabandi-`

## Mission
Improve land measurement and property cost tools with transparent formulas and verified rates. Do not imply an estimate is an official valuation or legal advice.

## Audit calculator
Inspect current Stamp Duty screen, calculation logic, input models, localization and tests. Document every formula and rate. Identify hardcoded assumptions, silent zero defaults, rounding and unsupported categories.

## Validation
Blank/malformed values must be invalid, not zero. Reject negative/unreasonable inputs; parse locale-aware numbers; show units; preserve state; prevent overflow/precision loss; provide field-specific errors. Test decimals, boundaries and large values.

## Stamp Duty estimator
Separate official rate data from formula logic. Store source, jurisdiction, effective date and verification status for each rate. Never label a hardcoded/unverified rate as current. If not verified, allow clearly labelled user assumptions and mark output as an estimate.
Show inputs, rate, formula and each cost component. Verify any rule comparing declared transaction value and guideline/collector value before implementing. Never imply an estimate is an official demand.

## Land conversion
Support appropriate Haryana units such as acre, kanal, marla, square yard, square foot, square metre and hectare. Do not assume bigha has one universal size; if included, make regional basis explicit and configurable. Show assumptions.

## Measurement and cost tools
Consider length × width, multiple plot/shape areas, add/subtract areas, saved calculation history, export, and a property cost breakdown. Label rough measurements as non-survey/legal measurements. Include other fees only when verified or explicitly user-entered.

## Tests and acceptance
Test conversions, rounding, locale parsing, invalid input, overflow, missing/stale rates and historical results. Every result must be reproducible from visible inputs/formula; rate source/date shown; unverified assumptions labelled. Create `docs/PART_5_LAND_PROPERTY_UTILITIES_REPORT.md`.
