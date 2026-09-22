import { Link } from 'react-router-dom';

export default function Forbidden() {
  return (
    <div className="container-page flex min-h-[60vh] flex-col items-center justify-center text-center">
      <p className="text-6xl font-black text-gold-500">403</p>
      <h1 className="mt-4 text-2xl font-extrabold text-navy-900">Ban khong co quyen truy cap</h1>
      <p className="mt-2 max-w-md text-sm text-ink-400">
        Khu vuc nay chi danh cho nhan vien (RECEPTIONIST / FNB_STAFF / MANAGER / ADMIN). Hay lien he quan tri
        vien neu ban can quyen truy cap.
      </p>
      <Link
        to="/"
        className="mt-8 rounded-xl bg-navy-900 px-7 py-3 text-sm font-bold text-white transition hover:bg-gold-500 hover:text-navy-900"
      >
        Ve trang chu
      </Link>
    </div>
  );
}
