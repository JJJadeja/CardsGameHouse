import {
  CheckCircle2,
  Code2,
  Download,
  FolderArchive,
  GitBranch,
  Globe,
  Image as ImageIcon,
  Loader2,
  RefreshCw,
  ShieldCheck,
  Smartphone,
  X,
} from 'lucide-react';
import {useCallback, useEffect, useState} from 'react';

interface BackupPackInfo {
  id: 'full' | 'code' | 'android' | 'web' | 'assets';
  title: string;
  subtitle: string;
  filename: string;
  fileCount: number;
  totalBytes: number;
  downloadUrl: string;
}

interface BackupSummaryResponse {
  generatedAt: string;
  excludedNote: string;
  packs: BackupPackInfo[];
}

interface BackupExportModalProps {
  isOpen: boolean;
  onClose: () => void;
  onOpenGitHubExport?: () => void;
}

function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 KB';
  if (bytes < 1024 * 1024) {
    return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  }
  const mb = bytes / (1024 * 1024);
  return `${mb >= 100 ? Math.round(mb) : mb.toFixed(1)} MB`;
}

function PackIcon({id}: {id: BackupPackInfo['id']}) {
  switch (id) {
    case 'full':
      return <FolderArchive className="w-5 h-5" />;
    case 'code':
      return <Code2 className="w-5 h-5" />;
    case 'android':
      return <Smartphone className="w-5 h-5" />;
    case 'web':
      return <Globe className="w-5 h-5" />;
    case 'assets':
      return <ImageIcon className="w-5 h-5" />;
  }
}

export function BackupExportModal({isOpen, onClose, onOpenGitHubExport}: BackupExportModalProps) {
  const [summary, setSummary] = useState<BackupSummaryResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [startedPack, setStartedPack] = useState<string | null>(null);

  const loadSummary = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/backup-summary', {cache: 'no-store'});
      if (!res.ok) {
        throw new Error(`HTTP ${res.status}`);
      }
      const data = (await res.json()) as BackupSummaryResponse;
      setSummary(data);
    } catch {
      setError('Could not load backup sizes right now. Tap Retry to try again.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!isOpen) {
      setStartedPack(null);
      return;
    }
    void loadSummary();
  }, [isOpen, loadSummary]);

  if (!isOpen) return null;

  return (
    <div
      className="fixed inset-0 z-50 bg-black/78 backdrop-blur-[3px] flex items-center justify-center p-3 sm:p-5"
      role="dialog"
      aria-modal="true"
      aria-label="Download raw material backups"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="bg-[#0B281E] border border-[#EED27E]/65 text-white rounded-2xl p-4 sm:p-6 max-w-lg w-full shadow-2xl max-h-[90vh] overflow-y-auto space-y-4">
        <div className="flex items-start justify-between gap-3 border-b border-white/10 pb-3">
          <div className="flex items-start gap-3 min-w-0">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] flex items-center justify-center shrink-0 shadow">
              <FolderArchive className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <h2 className="font-display text-lg font-bold leading-tight text-[#F6DC8D]">
                Raw Material Backup
              </h2>
              <p className="text-xs text-emerald-100/80 mt-0.5">
                Save clean .zip copies of your source code and original artwork straight to your device.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close backup window"
            className="p-1.5 text-emerald-100/70 hover:text-white cursor-pointer shrink-0"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {startedPack && (
          <div className="rounded-xl bg-emerald-500/15 border border-emerald-400/45 px-3.5 py-2.5 flex items-start gap-2.5 text-xs text-emerald-100">
            <CheckCircle2 className="w-4 h-4 text-emerald-300 shrink-0 mt-0.5" />
            <span>
              Download started for <strong className="text-white">{startedPack}</strong>. Check your browser&apos;s{' '}
              <strong className="text-white">Downloads</strong> folder (images are stored uncompressed and intact).
            </span>
          </div>
        )}

        {loading && !summary && (
          <div className="py-10 flex flex-col items-center justify-center gap-2 text-xs text-emerald-100/80">
            <Loader2 className="w-5 h-5 animate-spin text-[#EED27E]" />
            Calculating pack sizes...
          </div>
        )}

        {error && !summary && (
          <div className="rounded-xl bg-red-500/15 border border-red-400/40 p-4 text-xs text-red-100 space-y-3">
            <p>{error}</p>
            <button
              type="button"
              onClick={() => void loadSummary()}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white/10 hover:bg-white/15 font-semibold cursor-pointer"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              Retry
            </button>
          </div>
        )}

        {summary && (
          <div className="space-y-2.5">
            {summary.packs.map((pack) => {
              const isPrimary = pack.id === 'full';
              return (
                <div
                  key={pack.id}
                  className={`rounded-xl border p-3.5 flex items-center justify-between gap-3 transition-colors ${
                    isPrimary
                      ? 'bg-[#123D2D] border-[#EED27E]/75'
                      : 'bg-black/25 border-[#C9A44C]/35 hover:border-[#EED27E]/65'
                  }`}
                >
                  <div className="flex items-start gap-3 min-w-0">
                    <div
                      className={`w-9 h-9 rounded-lg flex items-center justify-center shrink-0 ${
                        isPrimary
                          ? 'bg-[#EED27E]/20 text-[#F6DC8D] border border-[#EED27E]/45'
                          : 'bg-white/10 text-emerald-100'
                      }`}
                    >
                      <PackIcon id={pack.id} />
                    </div>
                    <div className="min-w-0">
                      <div className="font-display font-bold text-sm text-white leading-snug">
                        {pack.title}
                      </div>
                      <p className="text-[11px] text-emerald-100/75 leading-snug mt-0.5">
                        {pack.subtitle}
                      </p>
                      <div className="text-[11px] font-semibold text-[#EED27E] tabular-nums mt-1">
                        {pack.fileCount.toLocaleString()} files · {formatBytes(pack.totalBytes)}
                      </div>
                    </div>
                  </div>

                  <a
                    href={pack.downloadUrl}
                    download={pack.filename}
                    onClick={() => setStartedPack(pack.title)}
                    className={`px-3 py-2 rounded-xl text-xs font-bold inline-flex items-center gap-1.5 shrink-0 whitespace-nowrap transition-all ${
                      isPrimary
                        ? 'bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] shadow hover:brightness-105'
                        : 'bg-white/10 hover:bg-white/15 border border-[#C9A44C]/40 text-[#F6DC8D]'
                    }`}
                  >
                    <Download className="w-3.5 h-3.5" />
                    .ZIP
                  </a>
                </div>
              );
            })}
          </div>
        )}

        <div className="rounded-xl bg-black/30 border border-white/10 p-3 flex items-start gap-2.5 text-[11px] text-emerald-100/80 leading-relaxed">
          <ShieldCheck className="w-4 h-4 text-[#EED27E] shrink-0 mt-0.5" />
          <span>
            {summary?.excludedNote ??
              'Test screen recordings, build caches, node_modules, and .env secrets are automatically skipped.'}{' '}
            Each zip includes a <code className="font-mono text-[#F6DC8D]">BACKUP_README.txt</code> guide.
          </span>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
          {onOpenGitHubExport ? (
            <button
              type="button"
              onClick={() => {
                onClose();
                onOpenGitHubExport();
              }}
              className="px-3.5 py-2 rounded-xl bg-white/10 hover:bg-white/15 text-xs font-semibold text-emerald-100 inline-flex items-center gap-1.5 cursor-pointer"
            >
              <GitBranch className="w-3.5 h-3.5 text-[#EED27E]" />
              Open GitHub / APK Sync
            </button>
          ) : (
            <span />
          )}

          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl bg-white/10 hover:bg-white/15 text-xs font-semibold text-white cursor-pointer"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
}
