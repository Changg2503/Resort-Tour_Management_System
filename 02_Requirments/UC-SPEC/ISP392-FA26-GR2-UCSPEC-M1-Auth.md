# UC-SPEC-M1: Module 1 — Auth, Profiles & Master Data
**Document Code:** ISP392-FA26-GR2-UCSPEC-M1  
**Project:** PhucNguyen Resort & Tour Hub (SWP391-HOS-02)  
**Module Owner:** Student 1  
**Last Updated:** 2026-09-16  
**Status:** Baseline v1.0

---

## UC01 — Register, Email Verification & Login

| Field | Value |
|-------|-------|
| **Use Case ID** | UC01 |
| **Use Case Name** | Register, Email Verification & Login |
| **Module** | Module 1: Auth, Profiles & Master Data |
| **Actor(s)** | Guest (Primary), Email/SMS Service API (Secondary) |
| **Priority** | 🔴 Critical |
| **Trigger** | Guest navigates to `/register` or `/login` |
| **Pre-condition** | Guest has a valid email address; System is online |
| **Post-condition (Success)** | Guest receives a JWT session token; authenticated session begins |
| **Post-condition (Failure)** | Error message displayed; no session created |
| **Business Rules** | PDPA Decree 356/2025 Art.6 — Explicit consent checkbox required at registration |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Navigates to `/register`, fills in `email`, `password`, `full_name`, `phone` |
| 2 | System | Validates format (email regex, password ≥ 8 chars, strength check) |
| 3 | System | Displays PDPA consent checkbox — Guest must tick to proceed |
| 4 | Guest | Checks consent checkbox, clicks **Register** |
| 5 | System | Creates `USER` record (`email_verified = false`, `consent_given = true`) |
| 6 | System | Calls `SendGrid API` → sends verification email with 6-digit OTP / magic link |
| 7 | Guest | Opens email, clicks verification link or enters OTP |
| 8 | System | Sets `email_verified = true`; redirects to `/login` |
| 9 | Guest | Enters `email` + `password`, clicks **Login** |
| 10 | System | Validates credentials (bcrypt compare) |
| 11 | System | Issues JWT token (24h expiry); sets HttpOnly cookie |
| 12 | System | Redirects Guest to `/dashboard` |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Email already registered | Step 2: System shows "Email already exists" → redirect to `/login` |
| A2 | OTP expired (>15 min) | Step 7: System shows "OTP expired" → offer Resend |
| A3 | Wrong password (≤5 attempts) | Step 10: Show error counter; lock after 5 attempts (30 min) |
| A4 | Social Login (future) | OAuth2 flow (Google) — skip steps 1–8 |

### Exception Flows

| ID | Condition | System Response |
|----|-----------|----------------|
| E1 | SendGrid API unavailable | Log error; show "Verification email delayed, try again in 5 min" |
| E2 | DB connection failure | 503 Service Unavailable |

### `include` / `extend` Relationships
- `<<include>>` → **UC-SYS-AUTH**: Authenticate session (used by all protected UCs)
- `<<extend>>` ← **UC05**: Request Data Deletion (extends from authenticated profile)

---

## UC02 — Manage Guest Profile & Upload ID/Passport

| Field | Value |
|-------|-------|
| **Use Case ID** | UC02 |
| **Use Case Name** | Manage Profile & Upload ID/Passport |
| **Module** | Module 1 |
| **Actor(s)** | Guest (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | Authenticated Guest navigates to `/profile` |
| **Pre-condition** | UC01 completed; Guest is logged in |
| **Post-condition (Success)** | Profile saved; ID/Passport stored encrypted in DB |
| **Business Rules** | Decree 356/2025 Art.4 — Passport data classified as **Sensitive Personal Data**, must be AES-256 encrypted at rest. Art.6 — Explicit consent required before upload. |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Navigates to `/profile/edit` |
| 2 | Guest | Updates `full_name`, `phone`, `date_of_birth`, `nationality` |
| 3 | Guest | Clicks **Upload ID/Passport** |
| 4 | System | Displays consent confirmation dialog (PDPA Art.4 notice) |
| 5 | Guest | Confirms consent |
| 6 | Guest | Uploads image file (JPG/PNG, max 5MB) |
| 7 | System | Validates file type and size |
| 8 | System | Extracts text via OCR (optional) OR stores raw encrypted blob |
| 9 | System | Encrypts data with AES-256; saves `id_passport_encrypted` to DB |
| 10 | System | Logs consent event to `AUDIT_LOG` table |
| 11 | System | Shows success message "Profile updated securely" |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | File > 5MB | Step 7: Reject with "File too large. Max 5MB." |
| A2 | Invalid file type | Step 7: Reject with "Only JPG/PNG allowed" |
| A3 | Guest skips ID upload | Steps 3–10 skipped; profile saved without ID |

### Exception Flows

| ID | Condition | System Response |
|----|-----------|----------------|
| E1 | Encryption service failure | Rollback; do not store plaintext; show error |

### `include` / `extend` Relationships
- `<<include>>` → **UC-SYS-AUTH** (must be logged in)
- `<<extend>>` ← **UC09**: Check-In requires ID data collected here

---

## UC03 — Manage Staff Accounts & Roles

| Field | Value |
|-------|-------|
| **Use Case ID** | UC03 |
| **Use Case Name** | Manage Staff Accounts & Assign Roles |
| **Module** | Module 1 |
| **Actor(s)** | Admin/Manager (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | Admin navigates to `/admin/staff` |
| **Pre-condition** | Actor has `role = Admin`; logged in |
| **Post-condition (Success)** | Staff account created/updated with correct role |
| **Business Rules** | Role-Based Access Control (RBAC): each role has distinct permission set |

### Main Success Scenario — Create Staff

| Step | Actor | Action |
|------|-------|--------|
| 1 | Admin | Navigates to `/admin/staff/create` |
| 2 | Admin | Fills `full_name`, `email`, `role` (Receptionist / F&B Staff / Tour Guide / Manager) |
| 3 | System | Validates email uniqueness |
| 4 | System | Creates `USER` record with temporary password |
| 5 | System | Sends onboarding email (via SendGrid) with login credentials |
| 6 | System | Logs action to `AUDIT_LOG` |
| 7 | Admin | Returns to staff list; sees new staff entry |

### Sub-flows (CRUD)

| Sub-flow | Description |
|----------|-------------|
| **View** | List all staff with role filter, search by name/email |
| **Edit** | Change role, reset password, deactivate account |
| **Deactivate** | Soft-delete — set `is_active = false`; preserve history |
| **Audit Log** | All changes logged with `admin_id`, `timestamp`, `action` |

### `include` / `extend` Relationships
- `<<include>>` → **UC-SYS-RBAC**: Verify actor is Admin role
- `<<extend>>` ← **UC09**: Receptionist accounts required for Check-In

---

## UC04 — Manage Master Data (Room Categories, Menus, Tour Catalogs)

| Field | Value |
|-------|-------|
| **Use Case ID** | UC04 |
| **Use Case Name** | Manage Room Categories, Restaurant Menus & Tour Catalogs |
| **Module** | Module 1 |
| **Actor(s)** | Admin/Manager (Primary) |
| **Priority** | 🔴 Critical (system unusable without master data) |
| **Trigger** | Admin navigates to `/admin/master-data` |
| **Pre-condition** | Actor is Admin; system initialized |
| **Post-condition (Success)** | Master data updated; reflected immediately in Guest-facing portal |
| **Business Rules** | TCVN 4391:2015 — Master data must reflect 4–5 star standards. Tour data must include safety warnings (Law on Tourism 2017). |

### Main Success Scenario — Room Category CRUD

| Step | Actor | Action |
|------|-------|--------|
| 1 | Admin | Navigates to `/admin/rooms/categories` |
| 2 | Admin | Clicks **Add Category** |
| 3 | Admin | Fills: `name`, `description`, `price_per_night`, `capacity`, `amenities`, uploads `image` |
| 4 | System | Validates required fields; uploads image to file storage |
| 5 | System | Creates `ROOM_CATEGORY` record |
| 6 | Admin | Navigates to `/admin/rooms` → creates individual `ROOM` records linked to category |

### Sub-flows

| Sub-flow | Entity | Key Fields |
|----------|--------|-----------|
| **Menu Item CRUD** | `MENU_ITEM` | `name`, `category`, `price`, `image_url`, `is_available` |
| **Tour Catalog CRUD** | `TOUR` | `name`, `itinerary`, `price_per_person`, `max_participants`, `safety_warnings`⚠, `insurance_included`, `refund_policy` |
| **Image Upload** | All | Max 5MB, JPG/PNG/WebP; CDN storage |

### `include` / `extend` Relationships
- `<<include>>` → **UC-SYS-RBAC**
- `<<extend>>` → **UC06** (rooms available for search after UC04)
- `<<extend>>` → **UC11** (menu items available after UC04)
- `<<extend>>` → **UC15** (tours available after UC04)

---

## UC05 — Request Right to Data Deletion (PDPA Art.5)

| Field | Value |
|-------|-------|
| **Use Case ID** | UC05 |
| **Use Case Name** | Execute Right to Data Deletion |
| **Module** | Module 1 |
| **Actor(s)** | Guest (Primary), Admin (approver) |
| **Priority** | 🔴 Critical (Legal Obligation — Decree 356/2025 Art.5) |
| **Trigger** | Authenticated Guest (after checkout) navigates to `/profile/privacy` and clicks **Request Data Deletion** |
| **Pre-condition** | Guest has no active/future bookings; all invoices paid |
| **Post-condition (Success)** | Guest's PII anonymized: `email → anon_{uuid}@deleted.local`, `full_name → ANONYMIZED`, `id_passport_encrypted → NULL`; `anonymized_at` timestamp set |
| **Business Rules** | Decree 356/2025 Art.5: Must be honored within 72 hours. Booking/transaction records must be RETAINED for financial audit (USALI compliance) — only PII is anonymized, not transaction history. |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Navigates to `/profile/privacy` |
| 2 | System | Checks: no active bookings, all invoices `status = Paid` |
| 3 | Guest | Reads data deletion notice; clicks **Request Deletion** |
| 4 | System | Creates deletion request ticket; notifies Admin via email |
| 5 | Admin | Reviews request in `/admin/deletion-requests` |
| 6 | Admin | Approves request |
| 7 | System | Anonymizes `USER` record fields |
| 8 | System | Retains `ROOM_BOOKING`, `FOOD_ORDER`, `CONSOLIDATED_INVOICE` records (financial audit) |
| 9 | System | Sends confirmation email to original address before anonymization |
| 10 | System | Sets `anonymized_at = NOW()` |

### Exception Flows

| ID | Condition | System Response |
|----|-----------|----------------|
| E1 | Active bookings exist | Block request; show "Cannot delete while bookings are active" |
| E2 | Unpaid invoices | Block request; show "Settle all invoices first" |

### `include` / `extend` Relationships
- `<<extend>>` ← **UC01** (only post-registration guests can request)
- `<<include>>` → **UC-SYS-AUDIT**: Log all deletion events with timestamp
