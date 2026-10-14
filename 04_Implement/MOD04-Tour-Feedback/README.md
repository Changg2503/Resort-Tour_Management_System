# MODULE 4 — TOUR BOOKING & FEEDBACK
# Index tài liệu Implementation

| Document | ID | Mô tả |
|----------|----|-------|
| [MOD04-IMP-001_TDS.md](./MOD04-IMP-001_TDS.md) | `ISP392-MOD04-IMP-001` | Technical Design Specification — Đặc tả kỹ thuật đầy đủ |
| [MOD04-IMP-002_TDD.md](./MOD04-IMP-002_TDD.md) | `ISP392-MOD04-IMP-002` | Test Driven Development — 23 test cases |

---

## Phạm vi Module 4

**Use Cases:** UC15, UC16, UC17, UC18, UC19  
**Business Rules:** BR-BIZ-31 đến BR-BIZ-38 / BR-LEGAL-16 đến BR-LEGAL-19  
**Screen Flow:** Tour Page → Tour Detail → Booking Tour Form → Payment → Tour Bookings → Manifest → Review

---

## Checklist triển khai (theo ADR-001 CP-09)

- [ ] Entity: `Tour`, `DatTour`, `DanhGia`
- [ ] Repository: `TourRepository`, `DatTourRepository`, `DanhGiaRepository`
- [ ] DTO Request: `DatTourCreateRequest`, `DanhGiaCreateRequest`
- [ ] DTO Response: `TourResponse`, `DatTourResponse`, `ManifestResponse`, `DanhGiaResponse`
- [ ] Service Interface: `AdminTourService`, `DatTourService`, `DanhGiaService`
- [ ] ServiceImpl: `DatTourServiceImpl` (BR-BIZ-31 atomic update), `DanhGiaServiceImpl` (BR-BIZ-35,36,38)
- [ ] Controller: `AdminTourController`, `DanhGiaController`
- [ ] Tests: 23 test cases trong `MOD04-IMP-002_TDD.md`
