# OneTrip Design

Visual direction for the UI. Figma is the source of truth for screens; this folder holds the agreed style and reference mockups.

## Palette: Fresh sage and lake

| Token | Hex | Used for |
|---|---|---|
| Background | `#F6F5EE` | Page background |
| Ink | `#151915` | **All text** (headings, body, buttons) |
| Ink secondary | `#4F544C` | Supporting text, breadcrumbs |
| Sage (earth) | `#A9CB8E` | Primary bubble cards |
| Lake (water) | `#8FBAD6` | Secondary bubble cards, avatar |
| Mid lake | `#BFD7E5` | Third / lower-emphasis cards (e.g. trips still planning) |
| Highlight | `#D4E6C4` | Marker highlight behind a headline word |
| Button | `#7FAE6A` | Main call to action (black text) |

All text/background pairs pass WCAG AA (4.5:1 or higher).

## Type

- **Headings:** Montserrat ExtraBold (800), tight letter spacing
- **Body:** Inter Regular / SemiBold
- **Labels and breadcrumbs:** JetBrains Mono Medium, uppercase, small

## Shape

- Cards ("bubbles"): 28px corner radius, no borders or shadows
- Buttons and chips: fully rounded pills, at least 44px tall
- Frames: design at **390 × 844** (mobile first)

## Mockups

2× PNG exports at 390 × 844, ready to drop into Figma as reference frames.

| File | Screen | Story |
|---|---|---|
| `mockups/trip-list.png` | Trip list / dashboard: "Where to next?" | T-005 (US-003) |
| `mockups/trip-home.png` | Inside a trip: Budget, Calendar, Gallery + tab bar | US-003 |
| `mockups/today.png` | Today view during the trip: next up and later today | Future idea (US-015, Iteration 2) |
| `mockups/all-screens.png` | All three side by side | — |

Source: `mockups/screens.html` — open in a browser to inspect values. Add `#trip-list`, `#trip-home` or `#today` to the URL to view one screen at phone size.

## Low-fidelity prototypes

Grayscale prototypes for every user story in `DOCS/02_user_stories/user_stories_template.md` (US-001 to US-019), one page per story. Numbered markers on the screens match that story's acceptance criteria.

| File | Use |
|---|---|
| `low-fidelity-prototypes/low-fidelity-prototypes.pdf` | All 19 stories, one page each |
| `low-fidelity-prototypes/png/US-001.png` … `US-019.png` | One 2× image per story |
| `low-fidelity-prototypes/low-fidelity-prototypes.html` | Source; add `#us-001` (etc.) to the URL to view one story |
