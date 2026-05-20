"use client";

import Link from "next/link";
import { FormEvent, useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { motion } from "framer-motion";
import { Activity, AlertTriangle, Database, PlayCircle, Search, Shield, Timer } from "lucide-react";
import { AppShell } from "./AppShell";
import { ConfirmDialog } from "./ConfirmDialog";

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080";

type ScanListItem = {
  scanId: number;
  status: string;
  url: string;
  createdAt: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  securityScore: number | null;
  wpVersion: string | null;
  vulnerabilitiesCount: number;
  durationSeconds: number | null;
};

function formatDate(value: string | null) {
  if (!value) return "Pending";
  return new Intl.DateTimeFormat("en-GB", { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

function statusTone(status: string) {
  const s = status.toUpperCase();
  if (s === "RUNNING") return "bg-sky-500/15 text-sky-300 border-sky-500/30";
  if (s === "FINISHED") return "bg-emerald-500/15 text-emerald-300 border-emerald-500/30";
  if (s === "FAILED") return "bg-rose-500/15 text-rose-300 border-rose-500/30";
  return "bg-zinc-700/30 text-zinc-300 border-zinc-600";
}

export function ScannerDashboard() {
  const router = useRouter();
  const [url, setUrl] = useState("");
  const [scans, setScans] = useState<ScanListItem[]>([]);
  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [pendingDeleteId, setPendingDeleteId] = useState<number | null>(null);
  const [errorMessage, setErrorMessage] = useState("");

  async function loadScans() {
    try {
      const response = await fetch(`${API_BASE_URL}/api/scans?limit=50`, { cache: "no-store" });
      if (!response.ok) throw new Error("Unable to load scans.");
      const data = (await response.json()) as ScanListItem[];
      setScans(data);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Unable to load scans.");
    }
  }

  useEffect(() => {
    void loadScans();
    const intervalId = window.setInterval(() => {
      void loadScans();
    }, 5000);
    return () => window.clearInterval(intervalId);
  }, []);

  const filteredScans = useMemo(() => {
    return scans.filter((scan) => {
      const matchesQuery = query
        ? scan.url.toLowerCase().includes(query.toLowerCase()) || String(scan.scanId).includes(query)
        : true;
      const matchesStatus = statusFilter === "ALL" ? true : scan.status.toUpperCase() === statusFilter;
      return matchesQuery && matchesStatus;
    });
  }, [scans, query, statusFilter]);

  const kpis = useMemo(() => {
    const total = scans.length;
    const running = scans.filter((s) => s.status.toUpperCase() === "RUNNING").length;
    const vulns = scans.reduce((acc, s) => acc + (s.vulnerabilitiesCount ?? 0), 0);
    const avgScore =
      scans.filter((s) => s.securityScore != null).reduce((acc, s) => acc + (s.securityScore ?? 0), 0) /
      Math.max(1, scans.filter((s) => s.securityScore != null).length);
    return { total, running, vulns, avgScore: Number.isFinite(avgScore) ? Math.round(avgScore) : 0 };
  }, [scans]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!url.trim()) {
      setErrorMessage("Enter a URL before starting the scan.");
      return;
    }
    setIsSubmitting(true);
    setErrorMessage("");
    try {
      const response = await fetch(`${API_BASE_URL}/api/scans`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url }),
      });
      if (!response.ok) throw new Error((await response.text()) || "Unable to start the scan.");
      const data = (await response.json()) as { scanId: number };
      setUrl("");
      void loadScans();
      router.push(`/scans/${data.scanId}`);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Unable to start the scan.");
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleDeleteScan(scanId: number) {
    setDeletingId(scanId);
    try {
      const response = await fetch(`${API_BASE_URL}/api/scans/${scanId}`, { method: "DELETE" });
      if (!response.ok) throw new Error("Unable to delete the scan.");
      setScans((current) => current.filter((scan) => scan.scanId !== scanId));
      setPendingDeleteId(null);
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Unable to delete the scan.");
    } finally {
      setDeletingId(null);
    }
  }

  return (
    <AppShell
      title="WPInspector"
      subtitle="WordPress Security Analysis Platform"
      onNewScan={() => document.getElementById("new-scan-form")?.scrollIntoView({ behavior: "smooth" })}
      hideHeading
    >
      <section id="new-scan-form" className="card-panel mb-5">
        <form onSubmit={handleSubmit} className="flex flex-col gap-3 lg:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-zinc-500" />
            <input
              className="h-11 w-full rounded-lg border border-zinc-800 bg-zinc-900 pl-9 pr-3 text-sm text-zinc-100 outline-none ring-indigo-500/40 transition focus:ring-2"
              placeholder="https://example.com"
              value={url}
              onChange={(event) => setUrl(event.target.value)}
            />
          </div>
          <button
            type="submit"
            disabled={isSubmitting}
            className="inline-flex h-11 items-center justify-center gap-2 rounded-lg bg-indigo-500 px-4 text-sm font-medium text-white transition hover:bg-indigo-400 disabled:opacity-60"
          >
            <PlayCircle className="h-4 w-4" />
            {isSubmitting ? "Starting..." : "Run Scan"}
          </button>
        </form>
        {errorMessage ? <p className="mt-3 text-sm text-rose-300">{errorMessage}</p> : null}
      </section>

      <section className="mb-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <KpiCard icon={Database} label="Total scans" value={kpis.total} />
        <KpiCard icon={Activity} label="Running scans" value={kpis.running} />
        <KpiCard icon={AlertTriangle} label="Vulnerabilities found" value={kpis.vulns} />
        <KpiCard icon={Shield} label="Average security score" value={`${kpis.avgScore}/100`} />
      </section>

      <section className="card-panel mb-4">
        <div className="flex flex-wrap items-center gap-2">
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search by domain or scan id"
            className="h-10 min-w-[220px] flex-1 rounded-lg border border-zinc-800 bg-zinc-900 px-3 text-sm text-zinc-100 outline-none focus:ring-2 focus:ring-indigo-500/40"
          />
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="h-10 rounded-lg border border-zinc-800 bg-zinc-900 px-3 text-sm text-zinc-100"
          >
            <option value="ALL">All status</option>
            <option value="RUNNING">Running</option>
            <option value="FINISHED">Finished</option>
            <option value="FAILED">Failed</option>
          </select>
        </div>
      </section>

      <section className="card-panel overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full min-w-[980px] text-left text-sm">
            <thead className="border-b border-zinc-800 text-xs uppercase tracking-[0.08em] text-zinc-500">
              <tr>
                <th className="px-3 py-3">URL</th>
                <th className="px-3 py-3">Status</th>
                <th className="px-3 py-3">Score</th>
                <th className="px-3 py-3">WordPress</th>
                <th className="px-3 py-3">Vulnerabilities</th>
                <th className="px-3 py-3">Date</th>
                <th className="px-3 py-3">Duration</th>
                <th className="px-3 py-3">Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredScans.map((scan, index) => (
                <motion.tr
                  key={scan.scanId}
                  initial={{ opacity: 0, y: 4 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ delay: index * 0.015, duration: 0.15 }}
                  className="cursor-pointer border-b border-zinc-900/90 hover:bg-zinc-900/40"
                  onClick={() => router.push(`/scans/${scan.scanId}`)}
                >
                  <td className="px-3 py-3 font-medium text-zinc-100">
                    <Link href={`/scans/${scan.scanId}`} className="truncate text-indigo-300 hover:text-indigo-200">
                      {scan.url}
                    </Link>
                  </td>
                  <td className="px-3 py-3">
                    <span className={`rounded-md border px-2 py-1 text-xs font-medium ${statusTone(scan.status)}`}>
                      {scan.status}
                    </span>
                  </td>
                  <td className="px-3 py-3 text-zinc-300">{scan.securityScore == null ? "—" : `${scan.securityScore}/100`}</td>
                  <td className="px-3 py-3 text-zinc-300">{scan.wpVersion ?? "—"}</td>
                  <td className="px-3 py-3 text-zinc-300">{scan.vulnerabilitiesCount}</td>
                  <td className="px-3 py-3 text-zinc-400">{formatDate(scan.createdAt)}</td>
                  <td className="px-3 py-3 text-zinc-400">{scan.durationSeconds == null ? "—" : `${scan.durationSeconds}s`}</td>
                  <td className="px-3 py-3">
                    <div className="flex items-center gap-2">
                      <button
                        className="rounded-md border border-zinc-700 px-2 py-1 text-xs text-zinc-200 hover:bg-zinc-800"
                        onClick={(event) => {
                          event.stopPropagation();
                          setUrl(scan.url);
                        }}
                      >
                        Re-scan
                      </button>
                      <button
                        onClick={(event) => {
                          event.stopPropagation();
                          setPendingDeleteId(scan.scanId);
                        }}
                        disabled={deletingId === scan.scanId}
                        className="rounded-md border border-rose-500/40 px-2 py-1 text-xs text-rose-300 hover:bg-rose-500/10 disabled:opacity-50"
                      >
                        {deletingId === scan.scanId ? "Deleting..." : "Delete"}
                      </button>
                    </div>
                  </td>
                </motion.tr>
              ))}
            </tbody>
          </table>
          {filteredScans.length === 0 ? <p className="p-5 text-sm text-zinc-400">No scans found for current filters.</p> : null}
        </div>
      </section>

      <ConfirmDialog
        open={pendingDeleteId != null}
        title={`Delete scan #${pendingDeleteId ?? ""}?`}
        description="This action cannot be undone."
        confirmLabel="Delete scan"
        loading={deletingId != null}
        onCancel={() => {
          if (deletingId == null) setPendingDeleteId(null);
        }}
        onConfirm={() => {
          if (pendingDeleteId != null) void handleDeleteScan(pendingDeleteId);
        }}
      />
    </AppShell>
  );
}

function KpiCard({
  icon: Icon,
  label,
  value,
}: {
  icon: React.ComponentType<{ className?: string }>;
  label: string;
  value: string | number;
}) {
  return (
    <div className="card-panel">
      <div className="mb-3 flex h-9 w-9 items-center justify-center rounded-lg border border-zinc-800 bg-zinc-900">
        <Icon className="h-4 w-4 text-zinc-300" />
      </div>
      <p className="text-xl font-semibold tracking-tight text-white">{value}</p>
      <p className="mt-1 text-xs uppercase tracking-[0.08em] text-zinc-500">{label}</p>
      <div className="mt-4 flex items-center gap-2 text-xs text-zinc-500">
        <Timer className="h-3.5 w-3.5" />
        <span>Live updates</span>
      </div>
    </div>
  );
}
