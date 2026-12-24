# Jamabandi AI — Multimodal Creative Studio & Persistent AI Character
## Google AI Studio Master Implementation Specification (Extension to Rich Response Renderer)

**Repository:** `Shubham312600/Jamabandi-`  
**Platform:** Existing Android application  
**Purpose:** Extend the Jamabandi AI assistant beyond text chat into a multimodal companion that can generate and edit images, generate videos where supported by the connected model provider, understand uploaded visual content, and maintain a consistent expressive AI character.

> This document extends `Jamabandi_AI_Rich_Response_Renderer_Implementation_Plan.md`. Implement both plans as one coherent system. Do not build a disconnected demo screen or pretend that unavailable generation APIs are working.

---

# 1. Product vision

Evolve Jamabandi AI into a capable multimodal assistant with three connected capabilities:

1. **Knowledge assistant:** Answers questions, reads uploaded Jamabandi documents, explains records, and presents rich responses using the Rich Response Renderer.
2. **Creative assistant:** Generates images and videos from prompts, edits user-provided images, creates variations, and manages creative projects.
3. **Persistent AI character:** A recognizable assistant persona with consistent appearance, voice, conversational style, expressions and animation.

The AI should feel natural and expressive while remaining honest about its capabilities and the origin of generated content.

## Important meaning of “unrestricted”

Do not implement a bypass mode that disables safety, privacy, legal, security or provider restrictions. Instead, implement **broad creative freedom**:
- Avoid unnecessary refusals for ordinary harmless creative requests.
- Allow a wide range of legitimate artistic styles, subjects and storytelling.
- Do not impose arbitrary restrictions on harmless fictional content.
- Explain limitations briefly and offer a safe alternative when a request cannot be fulfilled.
- Respect the connected model provider's terms, applicable law, consent, privacy and content safeguards.
- Never claim that the system is unlimited or can generate content that the connected provider does not support.

No fake “unrestricted mode” toggle. The product should be powerful, transparent and reliable.

---

# 2. Main features

## 2.1 Text-to-image generation

Users can enter a natural-language prompt and generate images.

Features:
- Prompt input with optional prompt enhancement.
- Aspect ratios: square, portrait, landscape and supported custom presets.
- Quality/resolution options exposed only when the provider supports them.
- Style presets such as photorealistic, illustration, anime-inspired, watercolor, 3D render, cinematic, poster, product mockup and infographic.
- Multiple variations when supported by the provider and account limits.
- Regenerate, create variation, upscale or edit when those operations are supported.
- Save to device, save to project, share and attach to chat.
- Show generation status, provider, model and relevant limitations.
- Preserve the original prompt and generation metadata for project history.

Do not hardcode model capabilities. Read the configured provider's supported options and expose only those options.

## 2.2 Image editing and image-to-image

Allow a user to upload or select an image and describe the intended edit.

Examples:
- Change background.
- Adjust lighting or colors.
- Remove or replace an object where supported.
- Restyle an image.
- Extend the canvas where supported.
- Create variations.
- Improve clarity or resolution where supported.
- Annotate or explain an image.
- Create a new image based on a reference image while respecting consent and rights.

Requirements:
- Keep the original image unchanged.
- Show before/after comparison.
- Provide undo by retaining prior versions.
- Clearly indicate when an edit is AI-generated.
- Respect restrictions on non-consensual intimate imagery, deceptive impersonation, privacy invasion and other disallowed edits.
- Never imply that an edited document, official seal, signature or government record is authentic.

## 2.3 Text-to-video generation

Allow users to describe a scene and generate a short video if the connected provider supports it.

User controls, only where supported:
- Prompt.
- Duration.
- Aspect ratio.
- Visual style.
- Camera/motion direction.
- Reference image.
- Audio generation or sound options.
- Number of variations.
- Resolution/quality.

Show actual provider limits and estimated job state. Do not promise a duration, quality or frame rate that the provider cannot produce.

## 2.4 Image-to-video generation

Allow a user to provide an image and describe how it should move.

Examples:
- Animate a landscape with moving clouds.
- Add gentle camera movement.
- Animate a fictional character.
- Create a cinematic reveal from a poster or illustration.
- Animate a user-owned product image for a presentation.

Requirements:
- Preserve the reference subject as far as the provider permits.
- Explain that generated motion may alter details.
- Show the original reference image beside the generated result.
- Keep source and generated assets linked in the project.
- Require appropriate rights/consent for images depicting identifiable people.

## 2.5 Video understanding and editing assistance

If supported by the model/provider:
- Accept user-uploaded videos.
- Summarize scenes.
- Answer questions about visible content.
- Extract a storyboard or scene outline.
- Suggest cuts, titles, captions and transitions.
- Generate a new clip from a user prompt or reference frame.
- Provide a timestamped explanation when the provider returns timestamp data.

Do not claim to have inspected frames or audio that were not actually provided to the model.

## 2.6 Creative project workspace

Create a dedicated **Create** workspace reachable from the AI assistant and the app's existing navigation structure. Do not add an unapproved fifth bottom-navigation tab. Keep the existing bottom navigation: Home, Smart Fetch, Web Portal, Settings.

Workspace sections:
- Create Image.
- Create Video.
- Edit Image.
- Animate Image.
- My Creations.
- Draft Projects.
- Recent Generations.

Each project stores:
- Project ID and owner ID.
- Prompt and optional negative prompt, if provider supports it.
- Provider and model identifier.
- Generation settings.
- Input/reference asset IDs.
- Output asset IDs.
- Creation time and job status.
- Error details safe for display.
- User edits and version history.
- Consent/provenance metadata where applicable.

---

# 3. Persistent AI character system

## 3.1 Character identity

Create one default Jamabandi AI character with a stable visual identity and a configurable persona. The character should remain recognizable across screens and conversations.

Define:
- Character name and short introduction.
- Stable appearance description and approved reference asset.
- Voice selection where voice is supported.
- Personality traits.
- Speaking style and preferred language behavior.
- Animation states.
- Expression mapping.
- Persona modes.

Do not change the character's face, outfit, proportions or art style randomly between responses. If alternate outfits or appearances are offered, treat them as explicit user-selected variants and preserve the selected variant.

## 3.2 Personality and behavior

Default persona:
- Friendly, intelligent, patient and respectful.
- Clear and direct when explaining records or official processes.
- Warm and expressive in ordinary conversation.
- Curious and creative during image/video creation.
- Able to use light humor when appropriate.
- Does not pretend to be human or claim feelings, memories or experiences it does not have.
- Does not fabricate official information, sources or capabilities.

Persona modes:
- **Professional:** formal and concise for land/revenue topics.
- **Friendly:** natural everyday conversation.
- **Tutor:** explains concepts step by step.
- **Creative:** helps brainstorm stories, images and videos.
- **Concise:** short direct answers.

Modes change tone and presentation, not safety rules or factual standards.

## 3.3 Character expressions and animation

Create a finite set of expressive states:
- Idle.
- Listening.
- Thinking.
- Speaking.
- Happy.
- Curious.
- Explaining.
- Concerned.
- Creative/generating.
- Success.
- Error or retry.

Map actual assistant state to the animation state:
- User recording/input → listening.
- Request processing → thinking.
- Text/audio response → speaking.
- Image/video job queued or running → creative/generating.
- Job complete → success.
- Job failed → error/retry.

Use lightweight, battery-conscious animations. Pause or reduce animation when the app is backgrounded or the user enables reduced motion. Do not animate continuously just for decoration.

## 3.4 Voice and speech

If a supported speech provider is configured:
- Text-to-speech for assistant answers.
- Speech-to-text for user input.
- Optional voice selection.
- Playback controls and interruption.
- Highlight the current sentence during speech when feasible.
- Hindi and English pronunciation support where available.

Voice must be opt-in and clearly show microphone/recording state. Do not record in the background without a clear user action and permission.

---

# 4. Chat and creative studio integration

The existing chat should remain the central conversational interface.

Add a compact creation action near the composer:
- Attach.
- Create Image.
- Create Video.
- Animate Image.
- Voice input, if already supported.

When a user asks “Create an image of…”, the assistant can:
1. Identify the request as image generation.
2. Clarify only essential missing details.
3. Submit a generation job to the configured image provider.
4. Show a real progress state.
5. Display the returned image in the chat using the rich response image block.
6. Provide edit, variation, save and share actions.

For video:
1. Identify text-to-video or image-to-video intent.
2. Collect only required settings.
3. Submit the job.
4. Display queued/running/completed/failed status.
5. Show a playable preview when a real video asset is returned.
6. Offer save, share, create variation and add to project actions where supported.

If generation is unavailable due to missing credentials, unsupported provider, quota or network failure, explain the actual reason. Never show a fake generated image/video or simulated success.

---

# 5. Provider abstraction and backend architecture

## 5.1 Provider-independent interfaces

Create provider interfaces rather than hard-coding a single model into the UI.

Suggested interfaces (adapt to existing repository conventions):

```ts
type GenerationJobStatus =
  | "queued"
  | "running"
  | "succeeded"
  | "failed"
  | "cancelled";

interface ImageGenerationProvider {
  getCapabilities(): Promise<ImageCapabilities>;
  generateImage(input: ImageGenerationInput): Promise<GenerationJob>;
  editImage(input: ImageEditInput): Promise<GenerationJob>;
  getJob(jobId: string): Promise<GenerationJob>;
  cancelJob?(jobId: string): Promise<void>;
}

interface VideoGenerationProvider {
  getCapabilities(): Promise<VideoCapabilities>;
  generateVideo(input: VideoGenerationInput): Promise<GenerationJob>;
  animateImage(input: ImageToVideoInput): Promise<GenerationJob>;
  getJob(jobId: string): Promise<GenerationJob>;
  cancelJob?(jobId: string): Promise<void>;
}
```

These are architectural examples, not existing repository APIs. Implement concrete adapters only for providers whose current official API and account access have been verified.

## 5.2 Capability discovery

The app must query the configured provider for:
- Available generation models.
- Image/video generation support.
- Editing and image-to-video support.
- Supported aspect ratios.
- Supported durations/resolutions.
- Maximum prompt/input size.
- Reference image requirements.
- Current quota/usage information if available.

Show only capabilities that are actually supported. Do not infer support from a model name.

## 5.3 Backend job lifecycle

Video and some image generation jobs may take time. Use asynchronous backend jobs:

```text
Android app
   |
   v
Authenticated backend API
   |
   v
Generation job service
   |
   +---- Provider adapter ----> Image/video model provider
   |
   +---- Job database
   |
   +---- Private asset storage
   |
   v
Job status API / polling or push
   |
   v
Android progress and result UI
```

Required job lifecycle:
- Validate authenticated user and request.
- Validate input and provider capabilities.
- Create job with owner ID.
- Queue/submit provider request.
- Store provider job reference securely.
- Poll provider or receive webhook if supported.
- Update status and safe progress metadata.
- Retrieve generated output.
- Store output in private user-scoped storage.
- Return an authorized asset reference.
- Expire temporary provider assets according to provider terms and product retention policy.

Do not keep long-running generation tasks tied to an Android activity. Jobs must survive navigation and app restarts.

## 5.4 API design

Adapt routes to the current Express backend and existing authentication conventions. Suggested endpoints:

- `GET /api/ai/capabilities`
- `POST /api/ai/images/generations`
- `POST /api/ai/images/edits`
- `POST /api/ai/videos/generations`
- `POST /api/ai/videos/animate`
- `GET /api/ai/generations/:jobId`
- `POST /api/ai/generations/:jobId/cancel`
- `GET /api/ai/creations`
- `GET /api/ai/creations/:creationId`
- `DELETE /api/ai/creations/:creationId`

Every endpoint must enforce authentication, ownership, input validation, rate limits and safe error handling. Never trust a client-supplied owner ID.

## 5.5 Credentials and provider setup

- Keep provider API keys on the backend, never inside the Android APK or frontend bundle.
- Use environment secrets or a managed secret store.
- Do not commit keys to Git.
- Document exact environment variables and setup steps.
- Do not invent credentials or claim a provider is connected before a real authenticated test succeeds.
- If no provider is configured, show a clear “Generation provider not configured” state.
- Do not route private user images to a provider without the required disclosure and user action.

---

# 6. AI character asset pipeline

The character's visual assets should be created and versioned deliberately.

Required assets:
- Main avatar.
- Idle animation.
- Listening animation.
- Thinking animation.
- Speaking animation.
- Happy/success expression.
- Curious/explaining expression.
- Creative/generating animation.
- Error/retry expression.

Implementation options:
- Lightweight Lottie/Rive animations or an equivalent existing animation system.
- Static image fallback for low-memory devices.
- Optional lip-sync only when voice timing/viseme data is available.
- No requirement to generate a new avatar image for every answer.

Keep animation files optimized and cache them safely. Provide a setting to reduce motion or use a static avatar.

---

# 7. Rich Response Renderer integration

Extend the Rich Response Renderer with these block types:
- `generated_image`
- `generated_video`
- `generation_job`
- `before_after_image`
- `creative_prompt`
- `asset_gallery`
- `audio_player` if audio output is supported.

Each block must carry stable asset/job identifiers and safe metadata. The renderer should use app-owned components and never execute model-generated markup.

Generated media should display:
- “AI-generated” label.
- Model/provider attribution when appropriate.
- Prompt or short description.
- Job status while generating.
- Save/share/edit actions when available.
- Failure and retry state.
- Provenance for reference images.

Do not mix generated creative images with official Jamabandi source documents. Use distinct labels and visual treatments.

---

# 8. Storage, export and history

- Store media under the authenticated user's ownership.
- Keep original input and generated versions linked.
- Provide deletion and retention controls.
- Use signed, expiring URLs or authenticated asset endpoints.
- Do not expose public permanent links by default.
- Keep a local thumbnail cache with a clear eviction policy.
- Support saving to device through Android's supported file APIs.
- Support sharing through Android's standard share sheet.
- Allow a generated image/video to be attached to a chat.
- Keep chat history references stable if the user later deletes the media; show “Asset deleted” rather than a broken or misleading preview.

For large video assets:
- Stream or download progressively where supported.
- Avoid loading full-resolution video into memory.
- Show download progress and recoverable failure states.

---

# 9. Safety, privacy and transparency

Build safeguards into both the backend and provider integration:
- Enforce provider policies and applicable law.
- Block non-consensual intimate imagery and sexual exploitation.
- Block sexual content involving minors.
- Prevent deceptive impersonation, fraud, harassment and privacy invasion.
- Do not generate instructions or media that facilitate serious harm.
- Respect copyright, trademarks and user rights; do not claim the user owns third-party source material.
- Require consent/rights confirmation for realistic depictions of identifiable private people where appropriate.
- Label AI-generated media clearly.
- Do not remove or falsify provenance/watermarks where the provider applies them.
- Provide report and deletion controls.
- Keep prompts and uploaded media out of analytics logs.
- Use safe, minimal error messages; never expose provider secrets or stack traces.

The assistant should not reject harmless creative work merely because it is unusual, fictional, stylized or unconventional. When a request is disallowed, explain briefly and offer a nearby safe creative direction.

---

# 10. User experience and visual design

Preserve the Jamabandi soft-blue design system and existing app shell.

## Chat composer
- Keep the current text input and send button.
- Add a compact creation/attachment menu.
- Do not overcrowd the composer.
- Keep attachment and voice controls accessible.
- Use clear labels and tooltips.

## Creative studio
- Clean prompt editor.
- Image/video mode switch.
- Reference image picker.
- Provider-supported settings only.
- Generate button with clear cost/quota information when available.
- Progress panel.
- Result preview.
- Edit/variation/save/share controls.
- Recent creations gallery.

## Character
- Place the character avatar near assistant responses or in the designated assistant area.
- Keep it secondary to the actual answer.
- Do not let large animations reduce space for content.
- Support compact mode and reduced motion.
- Keep character appearance consistent across chat and creative studio.

---

# 11. Cost, quota and abuse prevention

Generation may have real provider costs. Implement:
- Per-user rate limits.
- Provider quota handling.
- Maximum concurrent jobs.
- Maximum upload size and accepted media types.
- Request timeouts and retry policy.
- Cancellation where provider supports it.
- Usage tracking by user and provider.
- Clear quota/error messages.
- Optional admin-configurable limits.

Do not silently charge, subscribe or purchase credits. If payment/credits are introduced later, require explicit user confirmation and clear pricing.

---

# 12. Testing plan

## Provider adapter tests
- Capability discovery.
- Successful image job.
- Successful video job.
- Provider timeout.
- Invalid credentials.
- Quota exceeded.
- Unsupported feature.
- Provider job cancellation.
- Missing or expired output URL.

## Backend security tests
- Unauthenticated requests rejected.
- User cannot read another user's job.
- User cannot delete another user's asset.
- Invalid MIME type and oversized upload rejected.
- Rate limits enforced.
- Secrets never appear in API responses or logs.
- Signed asset URLs expire as configured.

## Android UI tests
- Image generation form.
- Video generation form.
- Upload/reference image selection.
- Queued/running/succeeded/failed job states.
- App navigation during an active job.
- App restart while a job is running.
- Preview, save, share and delete.
- Character states and reduced-motion mode.
- Rich response media blocks.
- Existing chat, Smart Fetch, Web Portal and Settings regression tests.

## Acceptance checklist
- [ ] Text-to-image uses a real configured provider.
- [ ] Image editing uses a real configured provider.
- [ ] Text-to-video is available only if supported by the provider.
- [ ] Image-to-video is available only if supported by the provider.
- [ ] Job status is real, not simulated.
- [ ] Generated assets are private and user-scoped.
- [ ] Character identity remains consistent.
- [ ] Character expressions reflect actual assistant/job state.
- [ ] Voice controls require clear user action and permissions.
- [ ] Harmless creative prompts are not unnecessarily refused.
- [ ] Safety, privacy and provider restrictions remain enforced.
- [ ] Generated media is labelled as AI-generated.
- [ ] Rich Response Renderer displays generated media correctly.
- [ ] Existing Jamabandi workflows remain unaffected.
- [ ] Tests and Android build pass.

---

# 13. Phased implementation

## Phase 1 — Repository and provider audit
- Inspect current backend, Android app, authentication and AI provider integration.
- Verify official current provider APIs, supported models, regions, account access and pricing.
- Identify whether the current provider supports image generation, image editing, video generation and image-to-video.
- Document unsupported features honestly.
- Do not start by adding UI buttons for unavailable features.

## Phase 2 — Backend provider abstraction
- Add provider interfaces and capability discovery.
- Keep credentials server-side.
- Add authenticated generation job APIs.
- Add user ownership, rate limits and safe storage.
- Test real provider connectivity.

## Phase 3 — Image generation and editing
- Build text-to-image UI.
- Add image-to-image editing.
- Add variations and project history.
- Connect generated images to chat rich blocks.
- Verify actual image output.

## Phase 4 — Video generation
- Add text-to-video and image-to-video only where provider capabilities are confirmed.
- Add asynchronous job status.
- Add preview, save, share and project history.
- Verify real output and recovery from failures.

## Phase 5 — Persistent AI character
- Define the default character identity and persona.
- Create consistent avatar assets and animation states.
- Integrate expressions with actual app state.
- Add persona modes and optional voice.
- Add reduced-motion and static fallback.

## Phase 6 — Creative workspace
- Add My Creations and project management.
- Integrate with chat.
- Add media deletion and storage controls.
- Add usage/quota visibility.

## Phase 7 — Security, testing and release
- Run provider, backend, Android UI and regression tests.
- Verify private asset access and cross-user isolation.
- Test app restarts and background job handling.
- Run lint, backend tests, production build and Android Gradle build.
- Verify CI completion before reporting success.

---

# 14. Google AI Studio implementation prompt

Paste this prompt into Google AI Studio:

> Extend the existing Jamabandi Android application into a multimodal AI companion with image generation, image editing, video generation where the configured provider supports it, image-to-video where supported, and a persistent expressive AI character.
>
> First inspect the actual repository, backend, Android architecture, authentication, AI provider integration, media storage and existing Rich Response Renderer. Do not assume file paths, APIs, credentials, provider capabilities or that a generation service is already connected.
>
> Keep the current Jamabandi application shell and exact bottom navigation: Home, Smart Fetch, Web Portal, Settings. Do not add a fifth bottom tab. Integrate creation actions into the existing AI chat and add a dedicated Creative Studio reachable from the existing interface.
>
> Implement provider-independent image and video generation interfaces, capability discovery, authenticated asynchronous jobs, user-scoped private asset storage, status polling or supported push updates, rate limits, cancellation where supported, quota/error states and secure server-side credentials. Never put provider API keys in the Android APK or frontend bundle.
>
> Implement text-to-image and image editing first using a real provider API. Implement text-to-video and image-to-video only after verifying the provider's current official API, account access, region availability and supported capabilities. Do not simulate generation or display fake success. If no provider is configured, show a clear setup/availability message.
>
> Add a persistent Jamabandi AI character with a stable visual identity, consistent persona, optional voice and state-based animations: idle, listening, thinking, speaking, explaining, happy, generating, success and error. The character must remain recognizable. Use optimized animation assets, a static fallback and reduced-motion support. The character must not pretend to be human or claim feelings, memories or capabilities it does not have.
>
> Extend the existing Rich Response Renderer with generated-image, generated-video, generation-job, before/after image and asset-gallery blocks. Generated media must be labelled as AI-generated and have working preview, save, share, edit and delete actions where supported.
>
> Give users broad creative freedom for harmless requests and avoid unnecessary refusals, but do not implement a safety bypass or claim the assistant is literally unrestricted. Enforce provider policies, applicable law, consent, privacy, copyright and safeguards against serious harm, exploitation, non-consensual imagery and deceptive impersonation.
>
> Preserve all existing Jamabandi functionality, chat history, attachments, copy, PDF, source details, Smart Fetch, Web Portal and Settings. Never fabricate land-record information, official document images, government seals, citations or generation results.
>
> Implement in small phases with tests. Verify real provider calls and real returned media. Add tests for authentication, ownership isolation, rate limits, quotas, provider failures, job lifecycle, asset privacy, Android UI states, character animation states and existing feature regressions. Run the actual repository lint, backend tests, production build and Android Gradle build. Fix failures and rerun them.
>
> At completion, report exact files changed, real provider capabilities verified, features implemented versus unavailable, tests and build results, required environment secrets by name (never values), and remaining setup steps. Do not claim deployment or provider connection unless verified.

---

# 15. Final product principle

Jamabandi AI should combine:
- The clarity of a strong conversational assistant.
- The visual communication of a rich answer renderer.
- The creative ability of a multimodal image/video tool.
- The continuity of a recognizable AI character.
- The trustworthiness required for a land-record application.

**A capable AI companion—not a plain chatbot, not a fake demo, and not a system that claims to be unrestricted when it is not.**
