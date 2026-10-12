/* ==========================================================================
 * Văn bản pháp lý tĩnh (Điều khoản sử dụng, Chính sách bảo mật)
 * ========================================================================== */

export type LegalBlock =
  | { type: 'p'; text: string }
  | { type: 'list'; items: string[]; ordered?: boolean }
  | { type: 'table'; head: string[]; rows: string[][] }
  /** Chỗ chèn nội dung động (vd bảng hạng phòng lấy từ DB) — page truyền vào qua `slots` */
  | { type: 'slot'; name: string };

export interface LegalSection {
  id: string;
  title: string;
  blocks: LegalBlock[];
}

export interface LegalDocument {
  title: string;
  updatedAt: string;
  intro: string[];
  sections: LegalSection[];
}
