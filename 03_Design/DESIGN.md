# FRONT-END DESIGN SPECIFICATION — PhucNguyen Resort & Tour Hub

> **Design specification and UI engineering guidelines for AI agents and developers** when implementing new screens or modifying existing interfaces.
> All metrics, color tokens, and layout patterns below are extracted directly from the existing production codebase in `frontend/src` (originating from Figma design: `join-truce-32939589.figma.site`).
> When generating or refactoring UI components, **strictly follow the tokens and patterns defined in this document**. Do not invent new color values, custom font families, arbitrary border radii, or unapproved spacing increments.

---

## 0. Mandatory Rules for AI (Read First)

1. **Tech Stack**: **React 19 + TypeScript + Vite + Tailwind CSS v4** (design tokens are defined via `@theme` in `src/index.css`; there is **NO** `tailwind.config.js`).
2. **Routing**: `react-router-dom` v7. Route paths MUST be imported from `src/configs/path.ts` (`PATH.*`). Never hard-code route string literals.
3. **Toast Notifications**: `import { toast } from 'sonner'` → Use `toast.success(...)` / `toast.error(getErrorMessage(err))`.
4. **API Communication**: API requests must strictly pass through `src/services/*Service.ts` (leveraging `http.ts` + `unwrap()`). Never call `axios` directly inside page or layout components.
5. **Class Merging**: Use `classNames(...)` from `src/lib/format.ts` for dynamic class names.
6. **Component Reuse**: Reuse existing UI building blocks from `src/components/ui/` whenever possible: `Button`, `Badge`, `Input/Select/Textarea/Label`, `Modal`, `Pagination`, `Loading/EmptyState/Spinner`, `SectionHeading`, `RoomCard`.
7. **No Forbidden Libraries**: Do NOT use `antd` (deprecated and removed). Do NOT use inline CSS styles (`style={{ ... }}`). Do NOT use arbitrary Tailwind colors outside the approved palette in section 1.1.
8. **Localization & Formatting**:
   - All user-facing UI copy must be in **Vietnamese**.
   - Currency formatting: `formatVnd(amount)` → e.g., `"2.800.000 ₫"`.
   - Date/time formatting: `formatDate(date)` / `formatDateTime(date)` (`vi-VN` locale).
9. **Typography**: Single font family: **Inter** (weights 300–900), loaded via Google Fonts in `index.html`.

---

## 1. Design Tokens

### 1.1 Brand Color Palette (Declared in `@theme` of `index.css`)

| Palette Group | Tailwind Token | HEX | Role & Usage |
|---|---|---|---|
| **Navy** | `navy-950` | `#07111D` | Footer, modal overlay backdrop (`/60`), hero background gradients |
| | `navy-900` | `#0D1B2A` | **Primary text color**, dark section backgrounds, admin sidebar, `dark` variant buttons |
| | `navy-800` | `#14263A` | Hover state for `navy-900` |
| | `navy-700` | `#1C3349` | Deep accent / fallback |
| **Ink** | `ink-900` | `#1A1A2E` | Card background in dark sections (e.g., Dining) |
| | `ink-800` | `#2C2C4A` | Secondary dark surface fallback |
| | `ink-600` | `#4A4A6A` | Bold secondary text, form field labels, inactive navigation links |
| | `ink-400` | `#6B6B8A` | **Muted text / descriptions**, table header titles, input placeholders (`/70`) |
| **Gold** | `gold-700` | `#8D7226` | Price labels on light backgrounds, active text links, interactive text hovers |
| | `gold-600` | `#A8892F` | Subtitle text, logo tagline, `.eyebrow` class |
| | `gold-500` | `#C9A84C` | **Primary brand accent**: primary buttons, active menu indicator, focus rings, rating stars |
| | `gold-400` | `#D9BC68` | Hover state for primary buttons, gold text displayed on dark surfaces |
| | `gold-300` | `#E6D19A` | Subtle gold accent / border fallback |
| **Cream** | `cream-50` | `#FAF7F2` | **Page background (body)**, header background, modal footer background |
| | `cream-100` | `#F5F2EC` | Alternating section backgrounds, admin content background, table thead, amenity chips |
| | `cream-200` | `#F0EBE2` | Card ring border, row dividers, subtle separator lines |
| | `cream-300` | `#E2DBCD` | Form input borders, secondary button borders, testimonial card rings |

**Semantic Status Colors** (Use default Tailwind utility classes, strictly limited to these palettes):
- Success: `emerald` (e.g., `emerald-500`, `emerald-700`)
- Error / Destructive: `red` (e.g., `red-500`, `red-600`, `red-700`)
- Warning: `amber` (e.g., `amber-500`, `amber-700`)
- Info: `sky` (e.g., `sky-500`, `sky-700`)
- Pure neutral: `white`

### 1.2 Color Balance Rule (60 – 30 – 10)

| Proportion | Palette | Target Applications |
|---|---|---|
| **~60%** | Cream (`cream-50/100`) + `white` | Page base, card bodies, form panels |
| **~30%** | Navy (`navy-900/950`) + Ink | Body typography, dark sections (Dining, CTA, Footer, subpage banners), admin sidebar |
| **~10%** | Gold (`gold-500/600/700`) | Primary CTA buttons, pricing highlights, eyebrows, active navigation pills, focus rings |

- **Public page rhythm**: Alternate section backgrounds consistently: **Light (`cream-50`) → `cream-100` → `navy-900` → Light (`cream-50`) → `cream-100` → `navy-900`** (see Section 4.1).
- **CTA restraint**: Each screen should have at most **one prominent Gold (primary) button**; secondary actions must use `outline`, `dark`, or `ghost`.

### 1.3 Standard Opacities

| Use Case | Tailwind Utility / Value |
|---|---|
| Secondary text on dark backgrounds | `text-cream-200/70` (description), `/60` (footer text), `/50` (copyright), `/45` (subtext) |
| Hero subtitle on dark image | `text-cream-200/85` |
| Hero background image overlay | `from-navy-950/70 via-navy-950/45 to-navy-950/85` (top → middle → bottom) |
| Tour card image gradient overlay | `from-navy-950/85 via-navy-950/10 to-transparent` (bottom to top) |
| AuthShell background gradient | `bg-gradient-to-br from-navy-950/85 to-navy-900/60` |
| Modal backdrop overlay | `bg-navy-950/60 backdrop-blur-sm` |
| Mobile sidebar overlay | `bg-navy-950/50` |
| Scrolled header background | `bg-cream-50/95 backdrop-blur-md` |
| Subpage banner background image | `opacity-25` over `navy-900` background |
| Badge background tint | `bg-{color}-500/12` (or `/15`) with `ring-{color}-500/25` (or `/30`) |
| Form input focus glow | `ring-4 ring-gold-500/15` |
| White borders on dark surfaces | `border-white/10` (divider), `/15` (button), `/30`–`/40` (prominent outline button) |
| Disabled interactive state | `disabled:opacity-55` |

---

### 1.4 Typography

Font family: **Inter**. Type scale (Tailwind CSS v4, `1rem = 16px`):

| Tailwind Class | Pixel Equivalent | Line Height | Usage Scope |
|---|---|---|---|
| `text-[10px]` | 10px | — | Sidebar logo subtitle |
| `text-[11px]` | 11px | — | Badges, image tags, filter field uppercase labels, table `thead` |
| `text-xs` | 12px | 16px | Eyebrows, input helper hints, standard form labels, `sm` buttons |
| `text-sm` | 14px | 20px | **Default UI body text**, navbar items, inputs, table cells, `md` buttons |
| `text-base` | 16px | 24px | Section intro text, `lg` buttons, card titles in admin panels |
| `text-lg` | 18px | 28px | Card titles, modal headers, tour card pricing |
| `text-xl` | 20px | 28px | RoomCard pricing figure |
| `text-2xl` | 24px | 32px | **Admin page main H1** |
| `text-3xl` | 30px | 36px | Public section H2 (mobile), Auth H1, admin StatCard metric, room detail price |
| `text-4xl` | 36px | 40px | Public section H2 (tablet ≥640px), Hero H1 (mobile) |
| `text-[2.75rem]`| 44px | — | Public section H2 (desktop ≥1024px) |
| `text-5xl` | 48px | 1 | Hero H1 (tablet ≥640px), Subpage banner H1 |
| `text-7xl` | 72px | 1 (`leading-[1.08]`) | Hero H1 (desktop ≥1024px) |

**Responsive Heading Scaling**:
- **Public Hero H1**: `text-4xl sm:text-5xl lg:text-7xl` (36px → 48px → 72px).
- **Public Section H2**: `text-3xl sm:text-4xl lg:text-[2.75rem]` (30px → 36px → 44px).
- **Admin Page H1**: Always fixed at `text-2xl` (24px).

**Font Weights**:
- `font-black` (900): H1, H2, hero metrics, **prices**, logo lettermark "P", image tags.
- `font-extrabold` (800): Card headings, modal titles, panel titles, brand name text.
- `font-bold` (700): Buttons, badges, form field labels, eyebrows, table thead.
- `font-semibold` (600): Navigation links, amenity chips, SearchBar inputs, numeric table data.
- `font-normal` (400): Standard descriptive body paragraphs.

**Letter Spacing (Tracking)**:
- `tracking-[0.45em]`: Hero decorative tagline (`✦ LUXURY · HOSPITALITY · EXPERIENCE ✦`)
- `tracking-[0.35em]`: AuthShell decorative tagline
- `tracking-[0.28em]`: CTA section eyebrow
- `tracking-[0.25em]`: **Standard eyebrow token** (`.eyebrow`, `SectionHeading`)
- `tracking-[0.2em]`: Footer column headers
- `tracking-[0.18em]`: Filter field labels / SearchBar uppercase labels
- `tracking-wider`: Standard form labels, thead headers, user role chips
- `tracking-wide`: Badges

Paragraph line height: `leading-relaxed` (1.625) for multi-line copy; `leading-tight` for compact title + subtitle stacks.

---

### 1.5 Spacing (Multiples of 4px)

| Token | Pixels | Target Usage |
|---|---|---|
| `gap-1` / `gap-1.5` | 4px / 6px | Badge clusters, pagination buttons, table action icon groups |
| `gap-2` / `gap-3` | 8px / 12px | Icon + label combinations, amenity chips, modal footer button groups |
| `gap-4` | 16px | Form input grids, header flex alignments, admin StatCard grids |
| `gap-5` | 20px | Features / Dining service card grids |
| `gap-6` | 24px | **Standard card grids** (rooms, tours, reviews), admin 2-column layouts |
| `gap-8` | 32px | Desktop header navigation menu items |
| `gap-10` | 40px | Detail page split columns (media ↔ booking card), footer column grid |
| `space-y-6` | 24px | Admin CRUD list vertical stacking |
| `space-y-8` | 32px | Admin Dashboard vertical stacking |

**Standard Vertical Rhythm for Public Sections**:
`eyebrow` → **`mt-3` (12px)** → `h2` → **`mt-4` (16px)** → `paragraph` → **`mt-12` (48px)** → `content grid` → **`mt-10` (40px)** → `"View All" Button`.

**Hero Vertical Rhythm**:
`tagline` → **`mt-6` (24px)** → `h1` → **`mt-6` (24px)** → `description` → **`mt-9` (36px)** → `CTA Button Group` → **`mt-16` (64px)** → `Scroll Down Indicator`.

---

### 1.6 Border Radius

| Class | Value | Target Usage |
|---|---|---|
| `rounded-md` | 6px | Small amenity chips, dish metadata tags |
| `rounded-lg` | 8px | Image corner tags, pagination buttons, table row action buttons, icon buttons |
| `rounded-xl` | 12px | **Buttons, form inputs, select dropdowns, textareas**, gallery thumbnails, sidebar navigation links |
| `rounded-2xl` | 16px | **Cards, panels, filter bars, modals, data tables, EmptyState containers** |
| `rounded-full` | 9999px | Avatars, circular lettermark logo, badges, status indicators, spinners |

**Nesting Hierarchy Rule**:
Outer container `rounded-2xl` (16px) → Interactive elements inside `rounded-xl` (12px) → Nested tags / chips `rounded-lg` / `rounded-md` (8px / 6px). Base design token: `--radius: 0.75rem` (12px).

---

### 1.7 Shadows & Border Rings

| Token | CSS Definition | Usage |
|---|---|---|
| `shadow-soft` | `0 2px 10px -3px rgb(13 27 42 / 0.12)` | Admin cards, filter bars, data table wrappers, scrolled header, primary button |
| `shadow-card` | `0 10px 30px -12px rgb(13 27 42 / 0.18)` | Public cards (rooms, tours), SearchBar bar, sticky booking card, detail hero image |
| `shadow-xl` | Tailwind default | Hover state for interactive public cards |
| `shadow-2xl` | Tailwind default | Modal popup dialogs |

**Card Border Convention**:
Never use thick standard borders for cards. Always use **1px rings**:
- Light surfaces: `ring-1 ring-cream-200` (hover transitions to `ring-gold-400`).
- Dark surfaces: `ring-1 ring-white/5` (hover transitions to `ring-gold-500/40`).

---

## 2. Layout & Grid Architecture

### 2.1 Breakpoints

| Prefix | Min Width | Key Layout Shifts |
|---|---|---|
| (default) | 0px | 1 column, mobile drawer navigation |
| `sm` | 640px | 2-column card grids, padding 24px (`px-6`) |
| `md` | 768px | Desktop nav visible, 2-column footer |
| `lg` | 1024px | 3-column card grids, fixed 256px admin sidebar, 2-column detail layouts, padding 32px (`px-8`) |
| `xl` | 1280px | 4-column admin StatCards, 2-column admin panels, 6-column filter toolbars |

### 2.2 Container Utility

```css
.container-page {
  @apply mx-auto w-full max-w-7xl px-4 sm:px-6 lg:px-8;
}
```
- Maximum width: **1280px** (`max-w-7xl`).
- Horizontal padding: **16px (`px-4`) → 24px (`sm:px-6`) → 32px (`lg:px-8`)**.
- Centered content width limits:
  - Section heading: `max-w-2xl` (672px)
  - Hero H1: `max-w-4xl` (896px)
  - Hero description: `max-w-2xl` (672px)
  - CTA / Subpage banner description: `max-w-xl` (576px)
  - Auth form container: `max-w-md` (448px)

### 2.3 Grid Column Proportions

| View / Screen | Tailwind Class | Ratio | Percentage Approx. |
|---|---|---|---|
| Room Detail (media + content : booking card) | `lg:grid-cols-[1.5fr_1fr]` | **3 : 2** | 60% / 40% |
| User Profile (info summary : edit form) | `lg:grid-cols-[1fr_1.4fr]` | **5 : 7** | ~42% / 58% |
| Admin Account (search list : form editor) | `lg:grid-cols-[1fr_1.3fr]` | **10 : 13** | ~43% / 57% |
| Homepage SearchBar | `lg:grid-cols-[1fr_1fr_1fr_auto]` | 3 equal inputs + auto button | — |
| Media / Image upload sub-form | `sm:grid-cols-[2fr_1fr_auto]` | 2 : 1 + submit button | — |
| Auth Screen (visual brand panel : form) | `lg:grid-cols-2` | **1 : 1** | 50% / 50% (visual panel hidden `< lg`) |
| Room & Tour public grids | `sm:grid-cols-2 lg:grid-cols-3` | 1 → 2 → 3 columns | — |
| Testimonials grid | `md:grid-cols-3` | 1 → 3 columns | — |
| Features grid | `sm:grid-cols-2` | 1 → 2 columns | — |
| Admin StatCards | `sm:grid-cols-2 xl:grid-cols-4` | 1 → 2 → 4 columns | — |
| Admin Panels | `xl:grid-cols-2` | 1 : 1 split | — |
| Admin Filter Bar | `md:grid-cols-3 xl:grid-cols-6`| 1 → 3 → 6 columns | — |

**Core Principle**: Primary content column is always significantly wider (`1.3fr`–`1.5fr`). The summary / action card is narrower (`1fr`) and must remain sticky on desktop: `lg:sticky lg:top-24 lg:self-start`.

### 2.4 Aspect Ratios

- **RoomCard / TourCard images**: `aspect-[4/3]` (4 : 3 ratio).
- **Room detail primary hero image**: `aspect-16/10` (16 : 10 ratio).
- **Gallery thumbnail image**: `h-20 w-28` (112×80px = 7 : 5 ratio).
- **Public Hero section**: `min-h-[86vh]` (86% of viewport height).
- **Error screens (403 / 404)**: `min-h-[60vh]`.
- All media elements: `object-cover w-full h-full`.
- Interactive card images must have hover zoom effect: `transition duration-500 group-hover:scale-105`.

### 2.5 Fixed Dimensional Constants

- Public Header / Admin Header height: `h-16` = **64px** (`sticky top-0 z-40`; admin header `z-20`).
- Admin Sidebar width: `w-64` = **256px** (background `navy-900`; slide-out on mobile via `-translate-x-full`).
- Circular Brand Logo: `h-10 w-10` (40px); sidebar header logo: `h-9 w-9` (36px).
- User Avatar: `h-9 w-9` (36px).
- Spinner size: `h-5 w-5` (standard default), `h-7 w-7` (full-page loading), `h-4 w-4` (inside buttons).
- Pagination button minimum width: `min-w-9` (36px).
- Admin Data Table container: `min-w-4xl` (896px) + `overflow-x-auto scroll-thin`.
- SearchBar overlap on hero: `-mt-16` (negative top margin pulls it up **64px** over the hero), `relative z-10`.
- Sticky side cards: `lg:top-24` (96px = 64px header + 32px breathing room).

### 2.6 Z-Index Hierarchy

- `z-10`: Overlapping hero SearchBar.
- `z-20`: Admin top bar header.
- `z-30`: Mobile navigation backdrop overlay.
- `z-40`: Public sticky header / Admin desktop sidebar & mobile drawer.
- `z-50`: Modal dialog backdrops and popups.

---

## 3. Standard Component Specifications

### 3.1 Button — `components/ui/Button.tsx`

**Base classes**:
```tsx
inline-flex items-center justify-center gap-2 rounded-xl font-bold transition-all duration-200 disabled:opacity-55 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500
```

| Variant | Tailwind Classes | Usage Scenario |
|---|---|---|
| `primary` (default) | `bg-gold-500 text-navy-900 hover:bg-gold-400 shadow-soft` | Primary CTA (Book Now, Save, Add New) |
| `dark` | `bg-navy-900 text-white hover:bg-navy-800` | Filter submit, Header "Book Now", high-emphasis secondary action |
| `outline` | `border-2 border-navy-900/20 text-navy-900 hover:border-gold-500 hover:text-gold-700 bg-white/70` | Cancel, Log in, secondary non-destructive actions |
| `ghost` | `text-navy-900 hover:bg-navy-900/5` | Low-emphasis tertiary actions, table auxiliary tools |
| `danger` | `bg-red-600 text-white hover:bg-red-700` | Permanent deletion (only inside confirmation modals) |

| Size | Padding | Font Size | Approximate Height |
|---|---|---|---|
| `sm` | `px-3 py-1.5` | 12px (`text-xs`) | ~30px |
| `md` | `px-5 py-2.5` | 14px (`text-sm`) | ~40px |
| `lg` | `px-7 py-3.5` | 16px (`text-base`) | ~52px |

- **Hero & CTA prominent Link buttons**: `rounded-xl px-8 py-3.5 text-sm font-bold`.
- **Table inline action buttons**: `rounded-lg border border-cream-300 px-2.5 py-1.5 text-xs font-bold text-ink-600 hover:border-gold-400 hover:text-navy-900` (delete action: `border-red-200 text-red-600 hover:bg-red-50`).

---

### 3.2 Input / Select / Textarea — `components/ui/Field.tsx`

**Base Input Styles**:
```tsx
w-full rounded-xl border border-cream-300 bg-white px-4 py-2.5 text-sm text-navy-900
placeholder:text-ink-400/70 transition focus:border-gold-500 focus:outline-none
focus:ring-4 focus:ring-gold-500/15 disabled:bg-cream-100 disabled:text-ink-400
```
- Height: ~42px (matches `md` button height).
- With leading icon: Icon is positioned `absolute left-3.5`, input gets `pl-10`.
- Error state: `border-red-400 focus:border-red-500 focus:ring-red-500/15` + helper text `mt-1.5 text-xs font-medium text-red-600`.
- Form label: `mb-1.5 block text-xs font-bold uppercase tracking-wider text-ink-600` (required asterisk `*` in `text-red-500`).
- Filter bar / SearchBar label: `mb-1.5 block text-[11px] font-bold uppercase tracking-[0.18em] text-ink-400`.
- Textarea: Add `min-h-24 resize-y`.

---

### 3.3 Badge — `components/ui/Badge.tsx`

**Base classes**:
```tsx
inline-flex items-center rounded-full px-2.5 py-1 text-[11px] font-bold uppercase tracking-wide ring-1 ring-inset
```

| Tone | Tailwind Utility Classes | Semantic Meaning |
|---|---|---|
| `gold` | `bg-gold-500/15 text-gold-700 ring-gold-500/30` | Identification code, featured item, inspected status |
| `green`| `bg-emerald-500/12 text-emerald-700 ring-emerald-500/25` | Available, cleaned, active, successful |
| `red` | `bg-red-500/12 text-red-700 ring-red-500/25` | Broken, out of service, error, critical |
| `amber`| `bg-amber-500/15 text-amber-700 ring-amber-500/30` | Dirty, pending approval, maintenance needed |
| `slate`| `bg-ink-400/12 text-ink-600 ring-ink-400/25` | Inactive, draft, unspecified |
| `blue` | `bg-sky-500/12 text-sky-700 ring-sky-500/25` | Occupied, informational status |

- New status enums must be mapped via `{ [KEY]: { text: string, tone: BadgeTone } }` mirroring `OCCUPANCY_LABEL`.
- **Image Corner Tags** (Distinct from badges): `rounded-lg px-2.5 py-1 text-[11px] font-black uppercase` — Gold variant: `bg-gold-500 text-navy-900`; Dark variant: `bg-navy-900/85 text-gold-400 backdrop-blur-sm`; positioned via `absolute left-3 top-3` or `right-3 top-3`.

---

### 3.4 Cards

**Public Card (RoomCard / TourCard)**:
```tsx
<article className="group flex flex-col overflow-hidden rounded-2xl bg-white shadow-card ring-1 ring-cream-200 transition-all duration-300 hover:-translate-y-1 hover:shadow-xl">
  {/* Media container */}
  <div className="relative aspect-[4/3] overflow-hidden bg-cream-200">
    <img className="h-full w-full object-cover transition duration-500 group-hover:scale-105" ... />
  </div>
  {/* Content body */}
  <div className="flex flex-1 flex-col gap-3 p-5">
    {/* title, specs, amenities */}
  </div>
  {/* Card footer */}
  <div className="mt-auto flex items-end justify-between gap-3 border-t border-cream-200 pt-4">
    <div>
      <span className="text-xl font-black text-gold-700">{formatVnd(price)}</span>
      <span className="text-xs text-ink-400">/đêm</span>
    </div>
    <Button size="sm">Xem phòng</Button>
  </div>
</article>
```
- Hover interaction: Lifts up by **4px** (`-translate-y-1`), image scales to **105%**.

**Feature Info Card**:
```tsx
rounded-2xl bg-white p-6 shadow-soft ring-1 ring-cream-200 transition hover:ring-gold-400
```
- Icon: `text-3xl` → `mt-4` Title: `text-base font-extrabold` → `mt-2` Description: `text-sm leading-relaxed text-ink-400`.

**Dark Section Card (Dining)**:
```tsx
rounded-2xl bg-ink-900 p-6 ring-1 ring-white/5 hover:ring-gold-500/40
```

**Admin StatCard**:
```tsx
rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200
```
(Warning variant: `ring-amber-200`; Alert variant: `ring-red-200`)
- Label: `text-xs font-bold uppercase tracking-wider text-ink-400` with icon `text-xl`
- Metric: `mt-3 text-3xl font-black text-navy-900`
- Hint: `mt-1 text-xs text-ink-400`

**Admin Panel**:
```tsx
rounded-2xl bg-white p-5 shadow-soft ring-1 ring-cream-200
```
- Header: Title `text-base font-extrabold`, right link `text-xs font-bold text-gold-700 hover:underline` ("Xem tất cả →").
- Item list: `divide-y divide-cream-200`, each row `py-3`.

**Card Padding Rules**:
- `p-5` (20px): Information-dense cards, admin panels, data-rich cards.
- `p-6` (24px): Spacious feature cards, dark-mode cards, room detail booking card.

---

### 3.5 Modal Dialog — `components/ui/Modal.tsx`

- Backdrop overlay: `fixed inset-0 z-50 flex items-start justify-center overflow-y-auto bg-navy-950/60 p-4 backdrop-blur-sm sm:p-8`
- Dialog container: `animate-fade-up my-auto w-full rounded-2xl bg-white shadow-2xl`
- Max width sizes:
  - `sm` = `max-w-md` (448px, delete confirmations)
  - `md` = `max-w-2xl` (672px, standard forms)
  - `lg` = `max-w-4xl` (896px, media galleries / table lookups)
- Header: `border-b border-cream-200 px-6 py-4`; title `text-lg font-extrabold`; subtitle `mt-0.5 text-sm text-ink-400`
- Body: `px-6 py-5`
- Footer: `flex justify-end gap-3 border-t border-cream-200 bg-cream-50 px-6 py-4 rounded-b-2xl`
  - Button sequence: **[Cancel (variant="outline")] [Action (variant="primary" | "danger")]**
- Accessibility & UX: Closes on `Escape` key press; locks `document.body` scroll while mounted.

---

### 3.6 Admin Data Table

```tsx
{/* Outer wrapper */}
<div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
  <div className="scroll-thin overflow-x-auto">
    <table className="w-full min-w-4xl text-left text-sm">
      <thead className="bg-cream-100 text-[11px] uppercase tracking-wider text-ink-400">
        <tr>
          <th className="px-4 py-3 font-bold">Cột 1</th>
          ...
          <th className="px-4 py-3 text-right font-bold">Thao tác</th>
        </tr>
      </thead>
      <tbody className="divide-y divide-cream-200">
        {rows.map(row => (
          <tr key={row.id} className="transition hover:bg-cream-50">
            <td className="px-4 py-3 font-black text-navy-900">
              {row.title}
              <div className="text-xs font-normal text-ink-400 truncate">{row.subtitle}</div>
            </td>
            <td className="px-4 py-3 whitespace-nowrap text-xs text-ink-400">{formatDate(row.date)}</td>
            <td className="px-4 py-3 text-right">
              <div className="flex justify-end gap-1.5">
                {/* Table action buttons */}
              </div>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  </div>
  <div className="border-t border-cream-200 px-4 py-3">
    <Pagination ... />
  </div>
</div>
```

---

### 3.7 Pagination Component

- `page` index is **0-based** (matches backend API convention). Display maximum **5 visible page numbers**.
- Page buttons: `min-w-9 rounded-lg border px-3 py-1.5 text-sm font-semibold`.
  - Active: `border-gold-500 bg-gold-500 text-navy-900`.
  - Inactive: `border-cream-300 bg-white text-ink-600 hover:border-gold-400`.
- Summary label on the left: `"Hiển thị a–b trên n bản ghi"`.
- Standard `PAGE_SIZE`: Public room/tour grid = **9** (3×3), Admin table = **10**, Homepage preview = **3**.

---

### 3.8 Feedback States

- **Loading**:
  `flex flex-col items-center justify-center gap-3 py-16 text-ink-400` with spinner `h-7 w-7 border-2 border-gold-500 border-t-transparent animate-spin rounded-full`.
- **EmptyState**:
  `rounded-2xl border border-dashed border-cream-300 bg-cream-50 py-16 text-center`, emoji icon `text-4xl` (e.g., 🏝️ or 📋), title `text-base font-bold text-navy-900`, description `mx-auto mt-1 max-w-sm text-sm text-ink-400`.
- **Conditional Render Sequence**:
  ```tsx
  {loading ? (
    <Loading />
  ) : rows.length === 0 ? (
    <EmptyState title="Không tìm thấy bản ghi nào" description="Thử thay đổi bộ lọc hoặc thêm mới dữ liệu." />
  ) : (
    <TableContent rows={rows} />
  )}
  ```

---

### 3.9 SectionHeading — `components/home/SectionHeading.tsx`

```tsx
<div className="mx-auto max-w-2xl text-center">
  <p className="eyebrow">{eyebrowText}</p>
  <h2 className="mt-3 text-3xl font-black sm:text-4xl lg:text-[2.75rem] text-navy-900">
    {/* Dark background alternate: text-white */}
    {headingText}
  </h2>
  <p className="mt-4 text-base leading-relaxed text-ink-400">
    {/* Dark background alternate: text-cream-200/70 */}
    {descriptionText}
  </p>
</div>
```
- Section titles must be in **Title Case** (e.g., "Phòng & Villa Nghỉ Dưỡng"). Eyebrow text is authored in normal case and automatically uppercased via CSS `.eyebrow`.

---

### 3.10 Brand Logo

- Circular lettermark: `h-10 w-10 rounded-full` containing letter "P" with `text-lg font-black`.
  - On light surfaces: `bg-navy-900 text-gold-500 ring-2 ring-gold-500/40`.
  - On dark surfaces: `bg-gold-500 text-navy-900`.
- Text beside logo: Brand name `"PhucNguyen"` in `text-base font-extrabold text-navy-900`, subtitle `"Resort & Tour Hub"` in `text-[11px] font-semibold tracking-wide text-gold-600`.
- Always import brand name from `RESORT_NAME` in `constants/system.constant.ts`.

---

## 4. Page Layout Templates

### 4.1 Public Layout — `PublicLayout` (`Header` sticky + `<main className="flex-1">` + `Footer`)

#### Homepage Section Order, Background Cadence & Spacing:

| Sequence | Section | Background Token | Vertical Padding | Grid Layout |
|---|---|---|---|---|
| 1 | **Hero** | Image + Navy gradient | `min-h-[86vh]`, inner `py-24` | Centered text + CTA group |
| 2 | **SearchBar** | White card overlay (`-mt-16`) | `p-5 sm:p-6` | `[1fr_1fr_1fr_auto]` |
| 3 | **Stats** | `cream-50` | `py-16` (64px) | `grid-cols-2 lg:grid-cols-4` |
| 4 | **Rooms** | `cream-50` | `py-20` (80px) | `sm:grid-cols-2 lg:grid-cols-3` |
| 5 | **Tours** | `cream-100` | `py-20` | `sm:grid-cols-2 lg:grid-cols-3` |
| 6 | **Dining** | `navy-900` | `py-20` | Dishes `md:grid-cols-2` + Services `sm:grid-cols-3` |
| 7 | **Features** | `cream-50` | `py-20` | `sm:grid-cols-2` |
| 8 | **Testimonials** | `cream-100` | `py-20` | `md:grid-cols-3` |
| 9 | **CTA Banner** | `navy-900` | `py-20` | Centered copy + dual CTA |
| 10 | **Footer** | `navy-950` | Main `py-14` + Copyright `py-5`| `md:grid-cols-2 lg:grid-cols-4` |

- Standard section vertical padding: **80px** (`py-20`). Secondary utility sections (e.g., Stats): **64px** (`py-16`).
- Section anchors for navigation: `#search`, `#rooms`, `#tours`, `#dining`, `#about`.

#### Public Subpages (e.g., `/rooms`, `/tours`):
1. **Hero Banner**: `relative isolate overflow-hidden bg-navy-900 py-20` + background image `absolute inset-0 -z-10 object-cover opacity-25`. Centered content: `.eyebrow` → `h1 mt-3 text-4xl sm:text-5xl font-black text-white` → `p mx-auto mt-4 max-w-xl text-cream-200/70`.
2. **Page Content**: `container-page py-12` → Filter Bar (`mb-8 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 flex flex-wrap items-end gap-3`) → Card Grid → Pagination.

#### Detail Pages (e.g., `/rooms/:id`, `/tours/:id`):
`container-page py-10` → Breadcrumb `mb-6 text-sm text-ink-400` (separator `/` with `mx-2`, active leaf `font-semibold text-navy-900`) → Split grid `gap-10 lg:grid-cols-[1.5fr_1fr]`:
- **Left Column (Primary Content)**:
  - Hero image: `aspect-16/10 rounded-2xl shadow-card`.
  - Thumbnail gallery: `mt-3 flex gap-3` (active thumbnail: `ring-2 ring-gold-500`).
  - H1 title: `mt-8 text-3xl sm:text-4xl font-black text-navy-900`.
  - Badge row: `mt-3 flex gap-2`.
  - Description: `mt-6 text-base leading-relaxed text-ink-600`.
  - Amenities / itinerary section: `mt-8`.
- **Right Column (Sticky Booking Card)**:
  - `aside className="lg:sticky lg:top-24 lg:self-start"`
  - Card container: `rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200`.
  - Price header: "Giá từ" label + price `text-3xl font-black text-gold-700`.
  - Specification list: `dl mt-6 space-y-3 border-t border-cream-200 pt-5` (`flex justify-between`, dt in `text-ink-400`, dd in `font-semibold text-navy-900`).
  - Action button: `Button size="lg" className="w-full mt-6"`.
  - Guarantee note: `mt-3 text-center text-xs text-ink-400`.

#### Authentication Pages (`/login`, `/register`):
Use `AuthShell` (Header and Footer are omitted):
- Grid: `grid min-h-screen lg:grid-cols-2`.
- Left panel (Brand visual): Full height hero image + gradient overlay, `p-12 flex flex-col justify-between` (logo top, slogan bottom). Hidden on `< lg`.
- Right panel (Form): `bg-cream-50 px-4 py-12 sm:px-8 flex items-center justify-center`. Form wrapper `max-w-md w-full`: H1 `text-3xl font-black text-navy-900` → Subtitle `mt-2 text-sm text-ink-400` → Form `mt-8 space-y-4` → Footer switch link `mt-8 text-center text-sm`.

---

### 4.2 Admin Layout — `AdminLayout`

```
┌───────────────────────────┬─────────────────────────────────────────────────────────┐
│ Sidebar (256px, navy-900) │ Header (64px, white, border-b border-cream-300)         │
│                           ├─────────────────────────────────────────────────────────┤
│                           │ Main content area:                                      │
│                           │ p-4 sm:p-6 lg:p-8, background cream-100                 │
└───────────────────────────┴─────────────────────────────────────────────────────────┘
```
- Navigation item: `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-semibold`.
  - Active: `bg-gold-500 text-navy-900`.
  - Inactive: `text-cream-200/70 hover:bg-white/5 hover:text-white`.
  - Icons: Emoji glyphs or SVG icons.
- Sidebar structure: Brand logo `h-16 px-5` → Nav links `mt-4 space-y-1 px-3` → Bottom section `absolute bottom-0 border-t border-white/10 p-4 w-full` with link `"← Về trang khách"`.
- Top header right: Current user name `text-sm font-bold` + role badge `text-[11px] uppercase tracking-wider text-gold-600` → Avatar → Logout button (`border-cream-300 hover:border-red-300 hover:text-red-600`).
- Adding navigation routes: Register in `MENU` array (`{ to, label, icon, adminOnly? }`), define path in `src/configs/path.ts`, and bind route in `App.tsx`.

#### Standard Admin CRUD List Page Scaffold:
Every new administrative list view must strictly adhere to this layout:

```tsx
import { useState } from 'react';
import { Button } from '@/components/ui/Button';
import { Loading } from '@/components/ui/Loading';
import { EmptyState } from '@/components/ui/EmptyState';
import { Pagination } from '@/components/ui/Pagination';
import { useAuth } from '@/hooks/useAuth';
import { formatNumber } from '@/lib/format';

export default function ResourceListPage() {
  const { hasRole } = useAuth();
  const canEdit = hasRole('MANAGER', 'ADMIN');
  const [loading, setLoading] = useState(false);
  const [rows, setRows] = useState([]);
  const [total, setTotal] = useState(0);

  return (
    <div className="space-y-6">
      {/* 1. Page Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-black text-navy-900">Quản lý [Tên tài nguyên]</h1>
          <p className="mt-1 text-sm text-ink-400">
            Mô tả quản lý tài nguyên · {formatNumber(total)} bản ghi
          </p>
        </div>
        {canEdit && (
          <Button variant="primary" onClick={() => handleOpenCreateModal()}>
            + Thêm mới
          </Button>
        )}
      </div>

      {/* 2. Filter Bar */}
      <form
        onSubmit={handleFilterSubmit}
        className="grid gap-3 rounded-2xl bg-white p-4 shadow-soft ring-1 ring-cream-200 md:grid-cols-3 xl:grid-cols-6"
      >
        {/* Filter fields with labels in text-[11px] uppercase tracking-[0.18em] */}
        <div className="flex items-end">
          <Button type="submit" variant="dark" className="w-full">
            Lọc
          </Button>
        </div>
      </form>

      {/* 3. Table / Data Render */}
      {loading ? (
        <Loading />
      ) : rows.length === 0 ? (
        <EmptyState title="Không có dữ liệu" description="Chưa có bản ghi nào được tìm thấy." />
      ) : (
        <div className="overflow-hidden rounded-2xl bg-white shadow-soft ring-1 ring-cream-200">
          {/* Data table as specified in Section 3.6 */}
        </div>
      )}

      {/* 4. Modals (Create/Update Form Modal, Delete Confirmation Modal) */}
    </div>
  );
}
```

- Role-based authorization: `const { hasRole } = useAuth(); const canEdit = hasRole('MANAGER', 'ADMIN');` — Conditionally hide create, edit, and delete controls when permissions are insufficient.

#### Admin Dashboard:
Vertical rhythm `space-y-8` → Welcome H1 `text-2xl font-black` → StatCard grid `sm:grid-cols-2 xl:grid-cols-4 gap-4` → Panel grid `xl:grid-cols-2 gap-6`.

---

## 5. Motion, Transitions & Interactions

| Interaction Type | Standard Class / Configuration |
|---|---|
| Default hover transitions | `transition` / `transition-all duration-200` (buttons) / `duration-300` (cards, header) |
| Interactive card hover | `-translate-y-1` (4px lift) + `shadow-xl` |
| Image hover scale | `duration-500 group-hover:scale-105` (5% subtle zoom) |
| Modal & drawer mount animation | `.animate-fade-up` = `fadeUp 0.5s ease-out` (opacity `0 → 1`, translateY `12px → 0`) |
| Scrolled header transition | Upon scrolling > 8px, add `border-b border-cream-200 bg-cream-50/95 backdrop-blur-md shadow-soft` |
| Scroll indicator bounce | `animate-bounce` |
| Loading indicator spin | `animate-spin` |
| Viewport scroll behavior | Smooth scrolling via `html { scroll-behavior: smooth }` |
| Accessible keyboard focus | Buttons: `focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500`; Inputs: `focus:ring-4 focus:ring-gold-500/15` |
| Toast notification setup | `sonner` Toaster: `position="top-right"`, `duration={1300}`, `richColors` |

---

## 6. Content, Tone & Copywriting Rules

1. **Button Text**: Use concise, action-oriented verbs:
   - Positive / Creation: `"Đặt phòng"`, `"Lọc"`, `"Lưu"`, `"+ Thêm phòng"`, `"Xem tất cả →"`
   - Cancellation / Reversal: `"Hủy"`, `"Xoá"`
2. **Loading Copy**: `"Đang tải…"` (use single typographical ellipsis character `…` instead of three dots `...`).
3. **Currency Display**: Always format through `formatVnd(n)` → `"2.800.000 ₫"`. Auxiliary units such as `"/đêm"` or `"/người"` must be sized with `text-xs text-ink-400`.
4. **Large Number Display**: Always format through `formatNumber(n)` → `"5.000"`.
5. **Iconography**:
   - Decorative emojis are allowed for admin menus, feature bullet icons, and meta tags (e.g., 👥 ⏱ ⭐ 🔍).
   - Functional / technical UI icons must use inline SVG with `strokeWidth={2}` or `lucide-react`.
6. **Decorative Taglines**: Follow the bracketed luxury convention: `✦ LUXURY · HOSPITALITY · EXPERIENCE ✦`.

---

## 7. Directory & Feature Architecture

When implementing a new feature or domain module, place files according to this structure:

```
frontend/src/
├── configs/
│   └── path.ts                             # Add route constants (PATH.*)
├── constants/
│   └── <moduleName>.constant.ts            # Options, status mappings, label dictionaries
├── types/
│   ├── <module-name>.interface.ts          # Module interfaces & types
│   └── index.ts                            # Re-export module types
├── services/
│   ├── <moduleName>Service.ts              # API methods using http.ts + unwrap()
│   └── index.ts                            # Re-export service methods
├── validations/
│   └── <moduleName>Validation.ts           # Zod schema validation rules
├── components/
│   └── <moduleName>/                       # Reusable sub-components for the module
└── page/
    ├── <PageName>.tsx                      # Public facing screens
    └── admin/
        ├── <AdminPageName>.tsx             # Admin list / dashboard screens
        └── components/
            └── <Resource>FormModal.tsx     # Form & action dialogs for admin
```

**Naming Conventions**:
- React components: `PascalCase.tsx`.
- Entities and models: Standard unaccented Vietnamese matching the backend database schema (e.g., `HangPhong`, `DatPhong`, `Phong`, `DichVu`).

---

## 8. Pre-Flight Verification Checklist (For AI & Devs)

Before marking any UI task as completed, verify all points:

- [ ] **Palette Compliance**: Only approved colors (`navy`, `ink`, `gold`, `cream`, and status `emerald`/`red`/`amber`/`sky`) are used. No standard arbitrary Tailwind blues, greens, or purples.
- [ ] **Component Radii & Borders**: Cards are `rounded-2xl` with `ring-1 ring-cream-200` and `shadow-soft` or `shadow-card`. Form inputs and buttons are `rounded-xl`.
- [ ] **Public Layout Standard**: Public sections use `py-20`, content is bound within `.container-page`, and section headers use `SectionHeading`.
- [ ] **Card Grid Standards**: Public card grids use `gap-6 sm:grid-cols-2 lg:grid-cols-3`; card media has `aspect-[4/3]`.
- [ ] **Detail Page Structure**: Detail views follow the 2-column `[1.5fr_1fr]` split grid; right booking summary column is sticky at `top-24`.
- [ ] **Admin Scaffold Standard**: Admin pages follow the Section 4.2 blueprint (`space-y-6` → title header → filter bar → table → pagination).
- [ ] **Tri-State Rendering**: All data views handle **Loading (`<Loading />`)**, **Empty (`<EmptyState />`)**, and **Success (Content)** states cleanly. API errors trigger `toast.error(getErrorMessage(err))`.
- [ ] **Responsive Integrity**: Verified layout integrity across mobile (375px), tablet (768px), desktop (1024px), and wide desktop (1280px). No unexpected horizontal scrollbars (tables must be wrapped in `overflow-x-auto`).
- [ ] **Formatting & Localization**: All user-facing text is in Vietnamese. Currency uses `formatVnd()`, dates use `formatDate()` / `formatDateTime()`.
