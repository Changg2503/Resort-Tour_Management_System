export const SEPAY_CONFIG = {
  pollIntervalMs: Number(import.meta.env.VITE_POLL_INTERVAL_MS || 3000), // 3s
  sepayPullEveryNPolls: Number(
    import.meta.env.VITE_SEPAY_PULL_EVERY_N_POLLS || 5,
  ), // 5 lần
  /** SePay API có giới hạn tần suất — khóa nút vài giây sau mỗi lần bấm. */
  checkCountDownMs: Number(import.meta.env.VITE_CHECK_COOLDOWN_MS || 5000), //5s
} as const;

/**
 * Cứ mỗi N lần poll thì nhờ backend tự hỏi SePay API thay vì chỉ đọc DB. Nhờ vậy vẫn tự phát hiện tiền về
 * khi webhook không tới được backend (chạy localhost không có ngrok). Backend cache kết quả SePay 5s nên không vượt giới hạn.
 */
