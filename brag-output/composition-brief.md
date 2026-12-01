# Hyperframes Composition Brief: XCan

## Objective
Create a short, punchy, high-performance launch video for XCan vehicle telemetry and diagnostics.

## Output
- Composition directory: `brag-output/composition/`
- Rendered video: `brag-output/brag.mp4`
- Format: landscape — 1920x1080
- Duration: 19 seconds

## Source Material
- Project root: `/mnt/nvme-drive/lab/carSync`
- Primary files read: `README.md`, `DESIGN.md`, `brag-inputs/*.jpg`
- Product name: XCan
- Tagline / strongest claim: "Real-time SAE J1979 OBD-II telemetry with sub-millisecond priority scheduling and zero-cloud dependency."
- Key UI or visual moments to recreate / display:
  - Phone mockup running the live circular gauges dashboard (`brag-inputs/Screenshot_2026-09-15-16-06-47-06_25b065d89fc63dcc79b4748f92127b83.jpg`)
  - Session timeseries analytics with Vico charts (`brag-inputs/Screenshot_2026-09-15-16-07-03-82_25b065d89fc63dcc79b4748f92127b83.jpg`)
  - DTC Diagnostic Fault scanner (`brag-inputs/Screenshot_2026-09-15-16-07-10-73_25b065d89fc63dcc79b4748f92127b83.jpg`)
- Copy that must appear verbatim:
  - "YOUR CAR. DECODED."
  - "Sub-millisecond SAE J1979 PID scheduling"
  - "No fault codes detected. Your vehicle is healthy!"
  - "Zero Cloud. Zero Latency. Pure CAN Telemetry."

## Creative Direction
- Tone preset: `polished`
- Creative direction: "High-performance automotive cockpit telemetry reveal"
- Interpretation: Crisp, technical, confident. High-contrast dark backgrounds, glowing electric cyan accents, precise spring animations, zero cheesy SaaS fluff.
- Angle: Turn your phone into a precision OBD-II telemetry rig.
- Hook: Glowing neon HUD boot-up sequence asking "What is your car actually doing right now?"
- Outro / punchline: "Zero Cloud. Zero Latency. Pure CAN Telemetry."
- Avoid:
  - Generic SaaS language ("streamline your workflow", "all-in-one solution")
  - Abstract 3D shapes or unrelated stock visuals
  - Illegible typography or rushing past key metrics

## Visual Identity
- Background: `#121212`
- Surface: `#1E1E1E`
- Surface Container: `#1A1D24`
- Primary Accent: `#00E5FF` (Electric Cyan)
- Secondary Accent: `#00FF88` (Neon Green)
- Text Primary: `#FFFFFF`
- Text Secondary: `#B0B0B0`
- Display font: Monospace / Inter
- Body font: Sans-serif (Inter)
- Visual references from the project: Glowing circular dial progress arcs, glassmorphic floating pills, dark carbon/titanium cockpit feel.

## Storyboard
Scene summary:
1. The Ignition (0.0s - 3.5s) — Neon HUD boot-up, title "YOUR CAR. DECODED.", phone mockup slides in with live telemetry dashboard.
2. Real-Time Telemetry (3.5s - 8.5s) — Feature callout "Sub-millisecond SAE J1979 PID scheduling", metric highlight badges pop sequentially (RPM, Coolant, Load).
3. Session Analytics (8.5s - 13.5s) — Phone displays interactive Vico session chart logging, feature pill "100% Offline & Encrypted (SQLCipher)".
4. Instant Diagnostics & Outro (13.5s - 19.0s) — DTC scanner scan interaction, "No fault codes detected", final brand card with technical stack badges.

## Audio
- Audio role: Driving technical electronic beat with crisp UI accents
- Audio arc: Fast intro build → steady groove during feature walkthrough → punchy outro resolve
- Music: `happy-beats-business-moves-vol-12-by-ende-dot-app.mp3`
- Music treatment: Full track loop from 0.0s to 18.0s, gentle fade-out across final 1.0s.
- Music cue guidance: Strong beat at 8.74s, 13.11s, 17.47s.
- Audio-reactive treatment: Subtle neon glow pulsation around phone bezel and metric pills synced to beat.
- Audio-coupled moments:
  - 0.5s: Ignition tone
  - 4.39s, 6.00s, 7.09s: Metric badge pop clicks
  - 8.74s: Chart transition whoosh
  - 14.2s: Diagnostic button click & success tone
- SFX files: Use crisp tactile UI sounds from `/home/pablo/.gemini/config/skills/brag/assets/sfx/`.
- Audio files: Copied into `brag-output/composition/assets/`

## Hyperframes Instructions
Load and follow Hyperframes conventions:
- Use standard HTML/CSS + GSAP / Web Animations for clean, deterministic rendering.
- Keep all text readable with high contrast against the dark background.
- Copy screenshot assets into `brag-output/composition/assets/images/`.
- Copy audio into `brag-output/composition/assets/music/` and `assets/sfx/`.
- Pass `hyperframes check` with zero errors.
