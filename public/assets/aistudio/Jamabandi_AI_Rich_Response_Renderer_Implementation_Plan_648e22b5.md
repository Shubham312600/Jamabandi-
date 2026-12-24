# Jamabandi AI — Rich ChatGPT-Style Response Renderer
## Complete Google AI Studio Implementation Plan

**Purpose:** Upgrade the existing Jamabandi AI chat so its answers are presented like a modern ChatGPT-style assistant: rich typography, structured tables, information cards, charts, diagrams, document images, citations, and interactive actions—not long, unformatted text bubbles.

**Implementation target:** Existing Android app in `Shubham312600/Jamabandi-`  
**Primary screen:** AI Assistant / Chat  
**Design direction:** Preserve the existing soft-blue Jamabandi visual identity and current chat navigation. Improve the response content area substantially without replacing the entire application shell.

---

# 1. Product objective

The current chat UI renders answers as large, plain blue text bubbles. Markdown markers such as `**bold**` may appear literally, and complex answers become difficult to scan.

Build a reusable **Rich Response Renderer** that can display an answer as a sequence of typed content blocks. The model should decide which blocks best communicate the answer, while the app—not arbitrary model-generated UI code—renders those blocks using trusted native components.

The result should feel like ChatGPT's rich answers while remaining native, fast, accessible, responsive, and grounded in actual Jamabandi data.

## Success criteria

- Markdown is rendered, never shown as raw syntax.
- Long answers are broken into readable sections.
- Tables, cards, charts, diagrams and images render correctly.
- Each displayed land-record fact can be traced to a source when source data exists.
- No invented land details, photos, legal conclusions, or fabricated source references.
- Existing chat actions and app navigation continue to work.
- Answers stream progressively without layout jumps or broken partial components.
- Hindi, English and Hinglish are supported throughout.

---

# 2. Feature set

## 2.1 Rich typography and text

Support:
- H1/H2/H3-style headings using a controlled typography scale.
- Paragraphs, bold, italic, underline, strikethrough and inline code.
- Ordered and unordered lists with proper indentation.
- Blockquotes, callouts, definitions and footnotes.
- Inline links with safe URL handling.
- Syntax-highlighted code blocks with horizontal scrolling and copy action.
- Text colors for semantic meaning: primary, secondary, success, warning, danger and informational.
- Selective emphasis and highlighted terms, not rainbow-colored paragraphs.
- Proper Devanagari shaping and line spacing.
- Dynamic font scaling and accessibility font sizes.

Do not allow the model to specify arbitrary fonts, arbitrary colors, HTML, CSS, JavaScript or Compose source. Map semantic styles to an app-owned design token system.

## 2.2 Tables

Support:
- Standard data tables with header rows.
- Horizontal scrolling on narrow screens.
- Sticky header where practical.
- Alternating subtle row backgrounds.
- Numeric alignment and units.
- Copy table / copy row.
- Empty and unavailable values represented explicitly.
- Comparison tables with highlighted differences.

Jamabandi use cases:
- Owner/share tables.
- Khewat, Khatauni and Khasra fields.
- Cultivation details.
- Mutation entry comparisons.
- Area and unit summaries.
- Extracted-vs-corrected OCR values, clearly labelled.

Never invent a missing value to complete a table. Use “Not present in source”, “Unreadable”, or “Not available” as appropriate.

## 2.3 Information cards and metric cards

Create reusable card variants:
- Summary card.
- Record identity card.
- Person/owner card.
- Land parcel card.
- Status card.
- Calculation card.
- Warning / limitation card.
- Source / provenance card.
- Confidence card.

Each card should have a restrained icon, title, optional subtitle, labelled fields and optional action. Avoid oversized gradients and excessive shadows. Follow the existing soft-blue theme.

## 2.4 Charts and data visualization

Support only when the answer contains suitable numerical data:
- Bar chart.
- Line chart.
- Pie/donut chart.
- Progress/percentage visualization.
- Area comparison.
- Timeline chart where chronological data exists.

Chart requirements:
- Include title, units, labels, legend and a short plain-language interpretation.
- Use accessible colors and do not rely on color alone.
- Show the underlying values on tap or in a data table.
- Provide a text/table alternative for screen readers.
- Do not create charts from qualitative or missing values.
- Mark derived calculations as calculated and expose the formula or method.

## 2.5 Workflow and diagram blocks

Support:
- Sequential process flow.
- Decision tree.
- Checklist.
- Timeline.
- Relationship diagram.
- Simple comparison flow.

Jamabandi examples:
- Select district → tehsil → village → enter CAPTCHA manually → retrieve available record.
- Document upload → OCR → field extraction → user review → explanation.
- Mutation explanation workflow.
- “What to check next” decision tree.

Diagrams must be generated from a validated structured schema and rendered natively. Do not render arbitrary Mermaid, HTML or SVG supplied by the model as executable content. If a diagram is too complex or invalid, fall back to a numbered list.

## 2.6 Images and document evidence

Support:
- User-uploaded document page previews.
- Cropped evidence regions, when the OCR pipeline supplies verified page coordinates.
- Images from trusted, authorized sources.
- Image zoom / full-screen viewing.
- Captions, page number, document identifier and source.
- Clear distinction between a real source image and an illustrative image.

Rules:
- Never fabricate a Jamabandi Nakal, government seal, signature, owner photo or land image.
- Never present a generic illustration as evidence from the user's record.
- If no image exists, render text/cards instead.
- Preserve image source metadata and access permissions.
- Do not expose private document images to unrelated users.

## 2.7 Citations, provenance and confidence

For extracted facts, show:
- Source document name/type.
- Page number.
- Field name or OCR region where available.
- Whether value was directly extracted, normalized, inferred, or calculated.
- Confidence score only if the underlying service provides a meaningful calibrated score.
- “Needs review” when OCR confidence is low or fields conflict.

Do not manufacture confidence percentages. Do not claim that a record proves legal ownership or authenticity. Explain that the app is an informational aid and the official record/authority remains authoritative.

## 2.8 Interactive response actions

Depending on the block type, provide:
- Copy answer.
- Copy table.
- Copy individual value.
- Export answer as PDF.
- Expand/collapse section.
- Open source document page.
- Open saved record.
- Open Smart Fetch with a relevant section preselected.
- Ask a follow-up question.
- Retry failed image/chart rendering.
- Report incorrect extraction.

Actions must be wired to real app callbacks. Hide actions that are not supported; never show decorative buttons that do nothing.

---

# 3. Example response experience

When a user asks “Explain this Jamabandi record”, the answer should be composed in this order where the source supports it:

1. Clear title: “Your Jamabandi Record Explained”.
2. One-paragraph plain-language summary.
3. Record overview card with village, year, Khewat, Khatauni and Khasra.
4. Owner/share table, if present in the document.
5. Land parcel/cultivation details card.
6. Chart only if useful numeric comparisons exist.
7. Explanation of difficult terms.
8. Workflow or checklist showing what the user can check next.
9. Source citations with page references.
10. A concise limitation note and relevant follow-up actions.

This is a template, not a requirement to show every block for every answer. Simple questions should remain concise.

---

# 4. Architecture

## 4.1 Rendering pipeline

```text
User message / uploaded document / fetched record
                    |
                    v
       Existing AI orchestration layer
                    |
                    v
       Grounding + source context builder
                    |
                    v
       AI response generation
                    |
                    v
     Structured response contract (JSON)
                    |
                    v
       Schema validation + sanitization
                    |
          +---------+---------+
          |                   |
          v                   v
   Valid block list       Invalid/unknown block
          |                   |
          v                   v
 Native Rich Response     Safe text fallback
 Renderer
          |
          v
 Text / Table / Card / Chart / Diagram /
 Image / Citation / Action components
          |
          v
 Existing chat actions: copy, PDF, details,
 history, attachments and navigation
```

## 4.2 Android implementation

First inspect the existing repository and identify:
- Current AI chat screen and message model.
- Existing Markdown dependencies, if any.
- AI response API and streaming mechanism.
- Existing copy, PDF, details and history callbacks.
- Existing document/OCR models and source metadata.
- Current Compose theme and reusable components.

Do not duplicate existing functionality. Extend the existing architecture.

Recommended implementation areas (adapt names to the actual repository):
- `ai/model/RichResponse.kt` — typed response and block models.
- `ai/model/RichResponseSerializer.kt` — JSON parsing and serialization.
- `ai/validation/RichResponseValidator.kt` — schema and size validation.
- `ui/chat/RichMessageContent.kt` — dispatcher for message blocks.
- `ui/chat/blocks/` — text, table, card, chart, diagram, image, citation and action renderers.
- `ui/chat/theme/ResponseTypography.kt` — semantic typography tokens.
- `ui/chat/theme/ResponseColors.kt` — semantic colors.
- `ui/chat/blocks/BlockFallback.kt` — safe fallback renderer.

Use the repository's actual package structure and conventions. Do not create duplicate models if equivalents already exist.

## 4.3 Structured response contract

Use a versioned JSON contract. The AI returns data, not UI code.

Illustrative shape:

```json
{
  "schemaVersion": 1,
  "language": "en",
  "blocks": [
    {
      "type": "heading",
      "level": 1,
      "text": "Your Jamabandi Record Explained"
    },
    {
      "type": "paragraph",
      "spans": [
        {"text": "Here is a summary based on the document you provided."}
      ]
    },
    {
      "type": "info_card",
      "title": "Record overview",
      "fields": [
        {"label": "Village", "value": "Source value", "sourceId": "src-1"},
        {"label": "Khewat", "value": "Source value", "sourceId": "src-1"}
      ]
    },
    {
      "type": "table",
      "title": "Extracted details",
      "columns": ["Field", "Value"],
      "rows": [
        ["Khatauni", "Source value"],
        ["Khasra", "Source value"]
      ],
      "sourceIds": ["src-1"]
    },
    {
      "type": "source",
      "sourceId": "src-1",
      "label": "Uploaded Jamabandi Nakal",
      "page": 1
    }
  ],
  "sources": [
    {
      "id": "src-1",
      "kind": "uploaded_document",
      "displayName": "Uploaded record",
      "pageCount": 2
    }
  ]
}
```

The example values above are placeholders. The model must populate factual fields only from supplied records or trusted retrieval results.

### Required block types

- `heading`
- `paragraph`
- `bullet_list`
- `numbered_list`
- `quote`
- `callout`
- `divider`
- `table`
- `info_card`
- `metric_card`
- `chart`
- `workflow`
- `timeline`
- `image`
- `source`
- `disclaimer`
- `action_group`
- `code`

Each block must have a strict typed model. Unknown block types must degrade gracefully to a safe text fallback.

## 4.4 Validation and safety

Validate:
- Schema version.
- Required fields and data types.
- Maximum number of blocks.
- Maximum text length per block and total response size.
- Table row/column limits.
- Chart series and data point limits.
- Workflow node and edge limits.
- Image URL/source allowlist and authorization.
- Link protocols (`https` and approved internal routes only).
- Source IDs must resolve to supplied source metadata.
- Action IDs must map to app-defined callbacks.

Reject or safely downgrade:
- Raw HTML, JavaScript, CSS, arbitrary Compose, arbitrary SVG and executable content.
- Unknown action names.
- Untrusted external image URLs.
- Invalid chart data.
- Broken or circular workflow edges.
- Claims with source IDs that do not exist.

Do not let model output invoke arbitrary Android intents, open arbitrary deep links, or access local files.

---

# 5. AI generation instructions

Update the existing AI system prompt / response formatter so it follows these rules:

1. Answer the user's actual question first.
2. Choose the clearest presentation; do not force every answer into a table or chart.
3. Use headings and short paragraphs for longer explanations.
4. Use tables for genuinely tabular comparisons and structured records.
5. Use cards for concise summaries and important fields.
6. Use charts only when numeric data supports them.
7. Use workflows for processes and ordered decisions.
8. Use images only when a real image is available from the uploaded document or a trusted authorized source.
9. Cite the source of every material record fact when source metadata is available.
10. Distinguish extracted facts, calculations, interpretations and general guidance.
11. If a field is missing, say it is missing; do not infer a plausible value.
12. If OCR is uncertain, mark it for user review.
13. Never claim legal ownership, title validity, authenticity or legal certainty.
14. Never bypass CAPTCHA, OTP, login, access controls or official portal restrictions.
15. If structured output cannot be produced reliably, return a normal text answer that the app can render safely.

The AI should return valid JSON matching the contract. If the current provider supports constrained JSON/schema output, use it. Otherwise parse and validate the response, retry once with a correction instruction when appropriate, and fall back to safe text if still invalid.

---

# 6. Visual design system

Preserve the existing Jamabandi soft-blue identity. Use the current app tokens where available; do not introduce an unrelated dark navy visual redesign.

Suggested semantic styling:
- Main heading: strong, dark readable text.
- Section heading: blue accent.
- Body: high-contrast neutral text.
- Muted metadata: subdued grey-blue.
- Success: green.
- Warning: amber.
- Error: red.
- Informational: soft blue.
- Card backgrounds: white or very light blue with subtle border.
- Code: distinct neutral surface with monospace text.

Typography:
- Use a consistent scale for title, section heading, body, caption, label and code.
- Use system-compatible font fallback for Hindi/Devanagari.
- Avoid tiny text and excessive font variation.
- Use color sparingly to convey meaning, not decoration.
- Respect Android font scaling.

Layout:
- Keep assistant responses aligned to the left.
- User messages remain visually distinct and compact.
- Rich response blocks should have their own surfaces and spacing; do not force a long answer into one giant rounded rectangle.
- Tables scroll horizontally when necessary.
- Images preserve aspect ratio and open in a zoomable viewer.
- Diagrams must fit phone width and support vertical scrolling if needed.
- Keep message timestamp and assistant avatar behavior consistent with the current screen.
- Keep the existing bottom composer and bottom navigation intact.

---

# 7. Streaming and loading behavior

If AI output streams:
- Show a subtle typing/working state.
- Buffer incomplete JSON; never render half a JSON object as raw text.
- Render validated completed blocks progressively when safe.
- Keep already-rendered blocks stable.
- Show a clear retry state if generation or parsing fails.
- Avoid flicker, repeated animations and sudden scroll jumps.
- Allow the user to scroll while streaming without forcibly snapping them to the bottom.

For non-streaming responses, show a lightweight skeleton only while waiting. Do not use a fake completed answer.

---

# 8. Existing features that must remain intact

Do not remove or break:
- Chat and chat history.
- Gemini/provider selector if currently supported.
- Nakal, AI Tools and other existing shortcuts.
- Attachment picker.
- Copy answer.
- PDF export.
- Details/source action.
- Message timestamps.
- Existing bottom navigation: Home, Smart Fetch, Web Portal, Settings.
- Existing app language setting.
- Existing saved records and record-opening behavior.

Keep AI Assistant within the Home/chat experience; do not add a fifth bottom-navigation tab.

---

# 9. PDF export

Extend the existing PDF export to understand rich blocks:
- Preserve headings, paragraphs, lists and tables.
- Include charts as static rendered images or accessible tabular data.
- Include document thumbnails only when the user has permission.
- Include source references and page numbers.
- Add a generated-on timestamp.
- Keep page breaks sensible and prevent table rows from being clipped.
- If a block cannot be exported, include a readable text equivalent.

Do not export invisible internal prompts, private credentials or unrelated conversation data.

---

# 10. Performance, accessibility and privacy

Performance:
- Use lazy rendering for long messages.
- Cache parsed block models for a message.
- Avoid recomputing charts on every recomposition.
- Load document images asynchronously and cache only according to existing privacy policy.
- Limit chart and diagram complexity.
- Test on low-memory Android devices.

Accessibility:
- Meaningful content descriptions for charts and images.
- Screen-reader-friendly table labels.
- Touch targets at least the platform-recommended size.
- Sufficient contrast.
- Dynamic font scaling.
- Do not communicate status by color alone.

Privacy/security:
- Keep private records scoped to the signed-in user and existing data ownership rules.
- Do not send unnecessary document contents to analytics or logs.
- Redact sensitive data from crash logs.
- Validate URLs and actions.
- Do not trust model-produced source metadata without matching it to the actual request context.
- Respect document permissions and deletion behavior.

---

# 11. Testing plan

## Unit tests
- JSON schema parsing.
- Every block type parses correctly.
- Unknown block type fallback.
- Missing optional and required fields.
- Invalid source ID rejection.
- Invalid URL/action rejection.
- Table/chart/workflow size limits.
- Hindi and mixed-language text.
- Raw Markdown/JSON fallback behavior.

## UI tests
- Text hierarchy and spacing.
- Tables on narrow screens.
- Long response scrolling.
- Image loading, error and zoom.
- Chart labels and accessible descriptions.
- Workflow rendering and fallback.
- Expand/collapse and copy actions.
- PDF export action.
- Dark/light theme if both are supported.
- Font scaling and Hindi rendering.
- Streaming partial response behavior.

## Regression tests
- Send a user message and receive a plain text answer.
- Receive a rich answer with multiple block types.
- Open chat history and render old messages.
- Attach a document and show source-linked extracted details.
- Copy and export a response.
- Open a source record from a response action.
- Navigate to Smart Fetch from a workflow action.
- Verify bottom navigation and composer remain unchanged.

## Acceptance checklist
- [ ] No raw `**`, `##`, Markdown table pipes or JSON are visible in normal responses.
- [ ] Rich blocks render in the correct order.
- [ ] Tables are readable on phone screens.
- [ ] Charts only appear with valid numeric data.
- [ ] Workflows are understandable and interactive where supported.
- [ ] Images are real, authorized and source-labelled.
- [ ] Every record fact is grounded in supplied source data.
- [ ] Missing or uncertain fields are clearly labelled.
- [ ] Copy and PDF work for rich responses.
- [ ] Old chat history remains compatible.
- [ ] No existing navigation or chat feature is broken.
- [ ] Automated tests and Android build pass.

---

# 12. Phased implementation

## Phase 1 — Repository audit and response contract
- Inspect current chat screen, message model, AI provider, Markdown handling and PDF export.
- Record existing reusable components and callbacks.
- Define versioned typed response contract.
- Add schema validation and safe fallback.
- Add unit tests before changing the UI.

## Phase 2 — Rich text foundation
- Implement typography and semantic colors.
- Render headings, paragraphs, inline formatting, lists, quotes, links and code.
- Ensure raw Markdown is parsed or safely converted.
- Verify Hindi/English/Hinglish.

## Phase 3 — Structured data components
- Implement tables, information cards, metric cards and callouts.
- Add copy actions and source references.
- Add compact and wide table behavior.

## Phase 4 — Visual blocks
- Implement charts, workflow, timeline and image/document blocks.
- Add safe fallbacks and accessibility descriptions.
- Verify no unsupported or fabricated visuals appear.

## Phase 5 — AI prompt and grounding integration
- Update the existing AI response instructions.
- Connect source metadata from uploaded/fetched records.
- Validate model output.
- Add retry/fallback behavior.
- Keep calculations deterministic and source-linked.

## Phase 6 — Streaming, history and PDF
- Add safe progressive rendering.
- Maintain compatibility with old stored messages.
- Update PDF export for rich blocks.
- Test history, copy, details and attachment workflows.

## Phase 7 — Polish and release verification
- Tune spacing, typography, colors and animations.
- Run unit, UI and regression tests.
- Run lint and production build.
- Run Android Gradle build and relevant tests.
- Fix all failures and rerun the workflow.
- Report exact changed files, tests and final CI status. Never report success while a workflow is queued or running.

---

# 13. Google AI Studio implementation prompt

**Paste the following instructions into Google AI Studio when implementing this plan:**

> Implement the Jamabandi AI Rich ChatGPT-Style Response Renderer in the existing repository. First inspect the actual repository and identify the current AI chat screen, message model, provider integration, Markdown handling, document/OCR source model, copy/PDF/details actions and theme. Do not assume file paths or invent APIs; adapt the plan to the actual code.
>
> The goal is to replace plain, unformatted assistant answer bubbles with a reusable native rich response system. Build a versioned structured response contract and a safe native renderer for headings, paragraphs, rich spans, lists, quotes, callouts, tables, information cards, metric cards, charts, workflows, timelines, images, citations and action groups.
>
> Use strict typed models, schema validation, URL/action allowlists, response-size limits and safe fallbacks. The model must return structured data, never executable UI code, HTML, JavaScript, CSS or arbitrary Compose. Unknown blocks must degrade to readable text.
>
> Update the AI instructions so the assistant selects the most useful presentation for each answer instead of forcing every answer into every component. Use tables for structured comparisons, charts only for valid numerical data, workflows for processes, and images only when real authorized images are available. Never fabricate Jamabandi values, photographs, source references, confidence scores or legal conclusions. Ground record facts in the actual uploaded/fetched source and show page/field provenance whenever available. Mark missing or uncertain OCR fields honestly.
>
> Preserve the current soft-blue Jamabandi design, existing chat composer, chat history, provider selector, attachment picker, copy, PDF, details, timestamps, shortcuts and the exact bottom navigation: Home, Smart Fetch, Web Portal, Settings. Do not add a fifth bottom tab or redesign unrelated screens.
>
> Ensure Hindi, English and Hinglish rendering, Devanagari font fallback, accessibility, dynamic font scaling, responsive tables, image zoom, chart descriptions and safe streaming. Old saved chat messages must continue to render.
>
> Implement in small, testable phases. Add unit tests for parsing, validation and fallbacks; UI tests for every block type; regression tests for existing chat functions; and PDF export tests. Run the repository's actual lint, tests, production build and Android Gradle build. Fix all errors and rerun the failed checks. Do not claim completion unless the commands and CI workflow actually pass.
>
> At completion, provide a delivery report listing actual modified/created files, implemented block types, tests executed and their exact results, Android build result, remaining limitations and any items that require external credentials or backend support. Do not claim a feature is live if it is only a UI placeholder.

---

# 14. Final product rule

The goal is not to make every AI answer colorful or enormous. The goal is to make every answer **easy to understand**.

A short question should receive a short, polished answer. A complex land-record question should receive a structured explanation with tables, visual summaries, evidence and clear next steps. The app should choose the right format automatically while keeping every factual claim grounded and verifiable.
