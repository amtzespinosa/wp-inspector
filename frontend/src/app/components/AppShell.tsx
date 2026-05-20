"use client";

import Link from "next/link";
import { Plus } from "lucide-react";
import { motion } from "framer-motion";
import type { ReactNode } from "react";

type AppShellProps = {
  title: string;
  subtitle?: string;
  children: ReactNode;
  onNewScan?: () => void;
  hideHeading?: boolean;
};

export function AppShell({
  title,
  subtitle,
  children,
  onNewScan,
  hideHeading = false,
}: AppShellProps) {
  return (
    <div className="app-bg min-h-screen text-zinc-100">
      <header className="sticky top-0 z-20 border-b border-zinc-800/80 bg-zinc-950/80 backdrop-blur">
        <div className="mx-auto flex h-16 w-full max-w-[1900px] items-center gap-3 px-4 lg:px-8">
          <Link href="/" className="text-2xl font-bold tracking-tight text-zinc-100 no-underline">
            WPInspector
          </Link>
          <div className="ml-auto flex items-center gap-2">
            {onNewScan ? (
              <button
                type="button"
                onClick={onNewScan}
                className="inline-flex items-center gap-2 rounded-lg bg-indigo-500 px-3 py-2 text-sm font-medium text-white transition hover:bg-indigo-400"
              >
                <Plus className="h-4 w-4" />
                New Scan
              </button>
            ) : null}
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-[1900px] px-4 pb-8 pt-6 lg:px-8">
        {!hideHeading ? (
          <motion.div initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.22 }}>
            <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
            {subtitle ? <p className="mt-1 text-sm text-zinc-400">{subtitle}</p> : null}
          </motion.div>
        ) : null}
        <div className={hideHeading ? "" : "mt-6"}>{children}</div>
      </main>
    </div>
  );
}
