"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useEffectEvent, useMemo, useState } from "react";
import { motion } from "framer-motion";
import { ChevronLeft, TerminalSquare } from "lucide-react";
import { AppShell } from "./AppShell";

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080";

type ScanDetailResponse = {
  summary: ScanSummary;
  logs: ScanLogEntry[];
  headers: ScanHeader[];
  users: ScanUser[];
  plugins: ScanPlugin[];
  themes: ScanTheme[];
  vulnerabilities: ScanVulnerability[];
  references: ScanVulnerabilityReference[];
  exposedEnvFindings: ExposedEnvFinding[];
  exposedLogFindings: ExposedLogFinding[];
  databaseDumpFindings: DatabaseDumpFinding[];
  fpdFindings: FpdFinding[];
  robotsFindings: RobotsFinding[];
};

type ScanSummary = {
  id: number;
  url: string;
  status: string;
  wpVersion: string | null;
  wpVersionStatus: string | null;
  phpVersion: string | null;
  server: string | null;
  ipAddress: string | null;
  wafDetected: string | null;
  totalRequests: number | null;
  requestsPerSecond: number | null;
  durationSeconds: number | null;
  startedAt: string | null;
  finishedAt: string | null;
  pluginsCount: number;
  themesCount: number;
  securityScore: number | null;
};

type ScanLogEntry = { id: number; level: string; message: string; createdAt: string | null };
type ScanHeader = { id: number; headerName: string; headerValue: string | null };
type ScanUser = { id: number; username: string; displayName: string | null };
type ScanPlugin = { id: number; name: string; slug: string | null; version: string | null };
type ScanTheme = { id: number; name: string; slug: string | null; version: string | null };
type ScanVulnerability = {
  id: number;
  title: string;
  cveId: string | null;
  rating: string | null;
  score: number | null;
  publishedAt: string | null;
  core: boolean | null;
  pluginId: number | null;
  themeId: number | null;
};
type ScanVulnerabilityReference = { id: number; url: string; vulnerabilityId: number | null };
type ExposedEnvFinding = { id: number };
type ExposedLogFinding = { id: number };
type DatabaseDumpFinding = { id: number };
type FpdFinding = { id: number };
type RobotsFinding = { id: number };

type Props = { scanId: string };

const tone = (status: string) =>
  status === "RUNNING"
    ? "bg-sky-500/15 text-sky-300 border-sky-500/30"
    : status === "FINISHED"
      ? "bg-emerald-500/15 text-emerald-300 border-emerald-500/30"
      : "bg-rose-500/15 text-rose-300 border-rose-500/30";

const severityTone = (rating?: string | null) => {
  const r = (rating ?? "").toLowerCase();
  if (r === "critical") return "bg-red-500/20 text-red-300 border-red-500/30";
  if (r === "high") return "bg-orange-500/20 text-orange-300 border-orange-500/30";
  if (r === "medium") return "bg-amber-500/20 text-amber-300 border-amber-500/30";
  if (r === "low") return "bg-slate-500/20 text-slate-300 border-slate-500/30";
  return "bg-zinc-700/40 text-zinc-300 border-zinc-600";
};

function formatDate(value: string | null) {
  if (!value) return "Pending";
  return new Intl.DateTimeFormat("en-GB", { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

export function ScanResultView({ scanId }: Props) {
  const router = useRouter();
  const [data, setData] = useState<ScanDetailResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState("");
  const [severityFilter, setSeverityFilter] = useState<string[]>(["critical", "high", "medium", "low"]);

  const loadDetail = useEffectEvent(async () => {
    try {
      const response = await fetch(`${API_BASE_URL}/api/scans/${scanId}`, { cache: "no-store" });
      if (!response.ok) throw new Error("Unable to load scan details.");
      const payload = (await response.json()) as ScanDetailResponse;
      setData(payload);
      setErrorMessage("");
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : "Unable to load scan details.");
    } finally {
      setIsLoading(false);
    }
  });

  useEffect(() => {
    setIsLoading(true);
    void loadDetail();
  }, [scanId]);

  useEffect(() => {
    if (!data || data.summary.status?.toUpperCase() !== "RUNNING") return;
    const intervalId = window.setInterval(() => void loadDetail(), 2500);
    return () => window.clearInterval(intervalId);
  }, [data, scanId]);

  const refMap = useMemo(
    () =>
      data?.references.reduce<Record<number, string[]>>((acc, r) => {
        if (r.vulnerabilityId == null) return acc;
        acc[r.vulnerabilityId] = acc[r.vulnerabilityId] ? [...acc[r.vulnerabilityId], r.url] : [r.url];
        return acc;
      }, {}) ?? {},
    [data],
  );

  const coreVulns = useMemo(() => data?.vulnerabilities.filter((v) => v.core) ?? [], [data]);
  const pluginVulnsByPlugin = useMemo(() => {
    const map = new Map<number, ScanVulnerability[]>();
    for (const vuln of data?.vulnerabilities ?? []) {
      if (vuln.pluginId == null) continue;
      map.set(vuln.pluginId, [...(map.get(vuln.pluginId) ?? []), vuln]);
    }
    return map;
  }, [data]);
  const themeVulnsByTheme = useMemo(() => {
    const map = new Map<number, ScanVulnerability[]>();
    for (const vuln of data?.vulnerabilities ?? []) {
      if (vuln.themeId == null) continue;
      map.set(vuln.themeId, [...(map.get(vuln.themeId) ?? []), vuln]);
    }
    return map;
  }, [data]);

  const filteredCoreVulns = useMemo(
    () => coreVulns.filter((v) => matchesSeverityFilter(v.rating, severityFilter)),
    [coreVulns, severityFilter],
  );

  if (isLoading && !data) return <AppShell title={`Scan #${scanId}`} subtitle="Loading..."><div className="card-panel">Loading...</div></AppShell>;
  if (!data) return <AppShell title={`Scan #${scanId}`} subtitle="Unavailable"><div className="card-panel text-rose-300">{errorMessage}</div></AppShell>;

  const s = data.summary;
  return (
    <AppShell title="" subtitle="" onNewScan={() => router.push("/")} hideHeading>
      <section className="mb-4 flex flex-wrap items-start gap-4">
        <div>
          <div className="inline-flex items-center gap-1">
            <Link href="/" className="inline-flex items-center text-zinc-300 hover:text-white">
              <ChevronLeft className="h-6 w-6" />
            </Link>
            <h1 className="text-2xl font-semibold tracking-tight text-zinc-100">Scan #{s.id}</h1>
          </div>
          <p className="mt-2 text-sm text-zinc-400">{s.url}</p>
          <p className="mt-1 text-xs text-zinc-500">{formatDate(s.startedAt)}</p>
        </div>
      </section>

      <section className="mb-4 grid gap-4 xl:grid-cols-7">
        <Metric label="Status" value={s.status} toneClass={tone(s.status)} />
        <Metric label="Duration" value={s.durationSeconds == null ? "—" : `${s.durationSeconds}s`} />
        <Metric label="Score" value={s.securityScore == null ? "—" : `${s.securityScore}/100`} />
        <Metric label="Requests" value={s.totalRequests} />
        <Metric label="Req/s" value={s.requestsPerSecond} />
        <Metric label="Plugins" value={s.pluginsCount} />
        <Metric label="Themes" value={s.themesCount} />
      </section>

      <section className="mb-4 grid gap-4 xl:grid-cols-4">
        <Panel title="General" emptyText="No general data">
          <Dl items={[
            ["IP Address", s.ipAddress],
            ["Server", s.server],
            ["WAF", s.wafDetected],
            ["WordPress", s.wpVersion],
            ["WP Status", s.wpVersionStatus],
            ["PHP", s.phpVersion],
            ["Started", formatDate(s.startedAt)],
            ["Finished", formatDate(s.finishedAt)],
          ]} />
        </Panel>
        <Panel title="Headers" emptyText="No headers captured" fixedHeightClass="h-[360px]">
          {data.headers.map((h) => <Row key={h.id} title={h.headerName} subtitle={h.headerValue ?? "—"} />)}
        </Panel>
        <Panel title="Users" emptyText="No users found" fixedHeightClass="h-[360px]">
          {data.users.map((u) => <Row key={u.id} title={u.username} subtitle={u.displayName ?? "—"} />)}
        </Panel>
        <Panel title="Technical findings" emptyText="No technical findings">
          <Dl items={[
            ["Exposed env", String(data.exposedEnvFindings.length)],
            ["Exposed logs", String(data.exposedLogFindings.length)],
            ["DB dumps", String(data.databaseDumpFindings.length)],
            ["FPD findings", String(data.fpdFindings.length)],
            ["Robots findings", String(data.robotsFindings.length)],
          ]} />
        </Panel>
      </section>

      <section className="mb-4 card-panel">
        <h2 className="mb-3 text-sm font-semibold text-zinc-200">Vulnerability Filter</h2>
        <div className="flex flex-wrap gap-2">
          {["critical", "high", "medium", "low"].map((level) => {
            const active = severityFilter.includes(level);
            return (
              <button
                key={level}
                type="button"
                onClick={() => setSeverityFilter((current) => (
                  current.includes(level) ? current.filter((v) => v !== level) : [...current, level]
                ))}
                className={`rounded-md border px-2 py-1 text-xs font-medium transition ${
                  active ? severityTone(level) : "border-zinc-700 bg-zinc-900 text-zinc-400"
                }`}
              >
                {level}
              </button>
            );
          })}
        </div>
      </section>

      <section className="mb-4 card-panel h-[420px]">
        <h2 className="mb-3 text-sm font-semibold text-zinc-200">Core vulnerabilities</h2>
        <div className="h-[calc(100%-32px)] overflow-y-auto pr-1">
          {filteredCoreVulns.length === 0 ? <Empty text="No known core vulnerabilities" /> : filteredCoreVulns.map((v) => <VulnCard key={v.id} vuln={v} refs={refMap[v.id] ?? []} />)}
        </div>
      </section>

      <section className="mb-4 card-panel h-[420px]">
        <h2 className="mb-3 text-sm font-semibold text-zinc-200">Plugins</h2>
        <div className="h-[calc(100%-32px)] overflow-y-auto pr-1">
          {data.plugins.length === 0 ? <Empty text="No plugins detected" /> : (
            <div className="space-y-3">
              {data.plugins.map((p) => {
                const vulns = (pluginVulnsByPlugin.get(p.id) ?? []).filter((v) => matchesSeverityFilter(v.rating, severityFilter));
                return (
                  <div key={p.id} className="rounded-lg border border-zinc-800 bg-zinc-900/70 p-3">
                    <p className="text-sm font-medium text-zinc-100">{p.name}</p>
                    <p className="mt-1 text-xs text-zinc-400">{p.slug ?? "No slug"} {p.version ? `• ${p.version}` : ""}</p>
                    <div className="mt-2 space-y-2">
                      {vulns.length === 0 ? <p className="text-xs text-zinc-500">No known vulnerabilities for this plugin</p> : vulns.map((v) => <VulnInline key={v.id} vuln={v} refs={refMap[v.id] ?? []} />)}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </section>

      <section className="mb-4 card-panel h-[420px]">
        <h2 className="mb-3 text-sm font-semibold text-zinc-200">Themes</h2>
        <div className="h-[calc(100%-32px)] overflow-y-auto pr-1">
          {data.themes.length === 0 ? <Empty text="No themes detected" /> : (
            <div className="space-y-3">
              {data.themes.map((t) => {
                const vulns = (themeVulnsByTheme.get(t.id) ?? []).filter((v) => matchesSeverityFilter(v.rating, severityFilter));
                return (
                  <div key={t.id} className="rounded-lg border border-zinc-800 bg-zinc-900/70 p-3">
                    <p className="text-sm font-medium text-zinc-100">{t.name}</p>
                    <p className="mt-1 text-xs text-zinc-400">{t.slug ?? "No slug"} {t.version ? `• ${t.version}` : ""}</p>
                    <div className="mt-2 space-y-2">
                      {vulns.length === 0 ? <p className="text-xs text-zinc-500">No known vulnerabilities for this theme</p> : vulns.map((v) => <VulnInline key={v.id} vuln={v} refs={refMap[v.id] ?? []} />)}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </section>

      <section className="card-panel">
        <div className="mb-3 flex items-center gap-2">
          <TerminalSquare className="h-4 w-4 text-zinc-400" />
          <h2 className="text-sm font-semibold text-zinc-200">Execution Logs</h2>
        </div>
        <div className="max-h-80 overflow-y-auto rounded-xl border border-zinc-800 bg-black p-3 font-mono text-xs">
          {data.logs.length === 0 ? <p className="text-zinc-500">No scan logs recorded yet.</p> : data.logs.map((l) => (
            <p key={l.id} className="mb-1 text-zinc-300">
              <span className={l.level === "ERROR" ? "text-rose-300" : l.level === "WARN" ? "text-amber-300" : "text-emerald-300"}>[{l.level}]</span>{" "}
              <span className="text-zinc-500">{formatDate(l.createdAt)}</span> {l.message}
            </p>
          ))}
        </div>
      </section>

      {errorMessage ? <p className="mt-4 text-sm text-rose-300">{errorMessage}</p> : null}
    </AppShell>
  );
}

function Metric({
  label,
  value,
  toneClass,
}: {
  label: string;
  value: string | number | null | undefined;
  toneClass?: string;
}) {
  return (
    <div className="card-panel">
      <p className="text-xs uppercase tracking-[0.08em] text-zinc-500">{label}</p>
      {toneClass ? (
        <span className={`mt-2 inline-flex rounded-md border px-2 py-1 text-xs font-medium ${toneClass}`}>
          {value == null ? "—" : String(value)}
        </span>
      ) : (
        <p className="mt-2 text-2xl font-semibold">{value == null ? "—" : String(value)}</p>
      )}
    </div>
  );
}

function Panel({
  title,
  children,
  emptyText,
  fixedHeightClass,
}: {
  title: string;
  children: React.ReactNode;
  emptyText: string;
  fixedHeightClass?: string;
}) {
  const hasChildren = Array.isArray(children) ? children.length > 0 : Boolean(children);
  return (
    <section className={`card-panel ${fixedHeightClass ?? ""}`}>
      <h2 className="mb-3 text-sm font-semibold text-zinc-200">{title}</h2>
      <div className={`${fixedHeightClass ? "h-[calc(100%-32px)] overflow-y-auto pr-1" : ""} space-y-2`}>
        {hasChildren ? children : <Empty text={emptyText} />}
      </div>
    </section>
  );
}

function Dl({ items }: { items: [string, string | number | null | undefined][] }) {
  return (
    <div className="space-y-2">
      {items.map(([k, v]) => (
        <div className="flex items-center justify-between gap-3 border-b border-zinc-800/80 pb-2 last:border-0 last:pb-0" key={k}>
          <span className="text-sm text-zinc-500">{k}</span>
          <span className="max-w-[55%] truncate text-right text-sm text-zinc-200">{v == null || v === "" ? "—" : String(v)}</span>
        </div>
      ))}
    </div>
  );
}

function Row({ title, subtitle }: { title: string; subtitle: string }) {
  return (
    <div className="rounded-lg border border-zinc-800 bg-zinc-900/70 p-2.5">
      <p className="text-sm text-zinc-100">{title}</p>
      <p className="mt-1 text-xs text-zinc-400">{subtitle}</p>
    </div>
  );
}

function Empty({ text }: { text: string }) {
  return <p className="text-sm text-zinc-500">{text}</p>;
}

function VulnCard({ vuln, refs }: { vuln: ScanVulnerability; refs: string[] }) {
  return (
    <motion.div initial={{ opacity: 0, y: 3 }} animate={{ opacity: 1, y: 0 }} className="mb-2 rounded-xl border border-zinc-800 bg-zinc-900/70 p-3">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="font-medium text-zinc-100">{vuln.title}</p>
          <p className="mt-1 text-xs text-zinc-400">{vuln.cveId ?? "No CVE"} • {vuln.publishedAt ? formatDate(vuln.publishedAt) : "No publish date"}</p>
        </div>
        <div className="flex items-center gap-2">
          <span className={`rounded-md border px-2 py-1 text-xs ${severityTone(vuln.rating)}`}>{vuln.rating?.toLowerCase() ?? "unknown"}</span>
          <span className="rounded-md border border-zinc-700 px-2 py-1 text-xs text-zinc-300">CVSS {vuln.score ?? "—"}</span>
        </div>
      </div>
      {refs.length > 0 ? <div className="mt-2 flex flex-wrap gap-2">{refs.map((ref) => <a className="rounded-md border border-zinc-700 px-2 py-1 text-xs text-indigo-300" href={ref} key={ref} target="_blank" rel="noreferrer">{ref}</a>)}</div> : null}
    </motion.div>
  );
}

function VulnInline({ vuln, refs }: { vuln: ScanVulnerability; refs: string[] }) {
  return (
    <div className="rounded-md border border-zinc-800 bg-zinc-950/70 p-2">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <p className="text-xs text-zinc-200">{vuln.title}</p>
        <span className={`rounded-md border px-2 py-0.5 text-[11px] ${severityTone(vuln.rating)}`}>{vuln.rating?.toLowerCase() ?? "unknown"}</span>
      </div>
      <p className="mt-1 text-[11px] text-zinc-500">{vuln.cveId ?? "No CVE"} • CVSS {vuln.score ?? "—"}</p>
      {refs.length > 0 ? <div className="mt-1 flex flex-wrap gap-1">{refs.map((r) => <a key={r} href={r} target="_blank" rel="noreferrer" className="text-[11px] text-indigo-300">{r}</a>)}</div> : null}
    </div>
  );
}

function matchesSeverityFilter(rating: string | null, selected: string[]) {
  if (selected.length === 0) return false;
  const normalized = (rating ?? "unknown").toLowerCase();
  return selected.includes(normalized);
}
