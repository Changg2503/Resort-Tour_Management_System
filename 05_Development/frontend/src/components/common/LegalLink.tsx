import { Link } from "react-router-dom";

/** Mở tab mới để khách đọc điều khoản mà không mất dữ liệu đang nhập trong form */
export default function LegalLink({ to, children }: { to: string; children: React.ReactNode }) {
    return (
        <Link
            to={to}
            target="_blank"
            rel="noopener noreferrer"
            className="font-bold text-gold-700 underline decoration-gold-500/60 underline-offset-2 hover:text-gold-800 hover:decoration-gold-700"
        >
            {children}
        </Link>
    );
}