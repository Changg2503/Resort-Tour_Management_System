import { useEffect, type ReactNode } from 'react';
import { Link, useLocation } from 'react-router-dom';
import PATH from '@/configs/path';
import type { LegalBlock, LegalDocument } from '@/types/legal.interface';

interface Props {
  doc: LegalDocument;
  slots?: Record<string, ReactNode>;
}

export default function LegalDocumentView({ doc, slots = {} }: Props) {
  const { hash } = useLocation();

  // React Router không tự cuộn tới #anchor khi điều hướng từ trang khác (vd link ở Footer)
  useEffect(() => {
    if (hash) document.getElementById(decodeURIComponent(hash.slice(1)))?.scrollIntoView();
  }, [hash]);

  return (
    <div className="bg-cream-50">
      <div className="container-page py-10 lg:py-14">
        <nav className="mb-6 text-sm text-ink-400">
          <Link to={PATH.HOME} className="hover:text-navy-900">
            Trang chủ
          </Link>
          <span className="mx-2">/</span>
          <span className="font-semibold text-navy-900">{doc.title}</span>
        </nav>

        <header className="max-w-5xl">
          <h1 className="font-serif text-4xl font-medium text-navy-900 sm:text-5xl">{doc.title}</h1>
          {/* <p className="mt-3 text-sm text-ink-400">Cập nhật lần cuối: {doc.updatedAt}</p> */}
        </header>

        <div className="mt-10 grid gap-10 lg:grid-cols-[260px_1fr]">
          <aside className="lg:sticky lg:top-24 lg:self-start">
            <p className="text-xs font-bold uppercase tracking-wider text-ink-400">Mục lục</p>
            <ol className="mt-3 space-y-2 border-l border-cream-300 text-sm">
              {doc.sections.map((s) => (
                <li key={s.id}>
                  <a href={`#${s.id}`} className="-ml-px block border-l border-transparent pl-4 text-ink-600 transition hover:border-gold-500 hover:text-navy-900">
                    {s.title}
                  </a>
                </li>
              ))}
            </ol>
          </aside>

          <article className="min-w-0 rounded-2xl bg-white p-6 shadow-card ring-1 ring-cream-200 sm:p-10">
            <div className="space-y-4 text-[15px] leading-relaxed text-ink-600">
              {doc.intro.map((p, i) => (
                <p key={i}>{p}</p>
              ))}
            </div>

            {doc.sections.map((s) => (
              <section key={s.id} id={s.id} className="mt-10 scroll-mt-24">
                <h2 className="font-serif text-2xl font-medium text-navy-900">{s.title}</h2>
                <div className="mt-4 space-y-4 text-[15px] leading-relaxed text-ink-600">
                  {s.blocks.map((b, i) => (
                    <Block key={i} block={b} slots={slots} />
                  ))}
                </div>
              </section>
            ))}
          </article>
        </div>
      </div>
    </div>
  );
}

function Block({ block, slots }: { block: LegalBlock; slots: Record<string, ReactNode> }) {
  switch (block.type) {
    case 'p':
      return <p>{block.text}</p>;
    case 'list': {
      const Tag = block.ordered ? 'ol' : 'ul';
      return (
        <Tag className={(block.ordered ? 'list-decimal' : 'list-disc') + ' space-y-2 pl-6 marker:text-gold-600'}>
          {block.items.map((item, i) => (
            <li key={i}>{item}</li>
          ))}
        </Tag>
      );
    }
    case 'table':
      return <LegalTable head={block.head} rows={block.rows} />;
    case 'slot':
      return <>{slots[block.name] ?? null}</>;
  }
}

export function LegalTable({ head, rows }: { head: string[]; rows: ReactNode[][] }) {
  return (
    <div className="overflow-x-auto rounded-xl ring-1 ring-cream-200">
      <table className="w-full min-w-120 text-left text-sm">
        <thead className="bg-cream-100 text-xs uppercase tracking-wider text-ink-600">
          <tr>
            {head.map((h) => (
              <th key={h} className="px-4 py-3 font-bold">
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-cream-200">
          {rows.map((row, i) => (
            <tr key={i}>
              {row.map((cell, j) => (
                <td key={j} className="px-4 py-3 align-top">
                  {cell}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
