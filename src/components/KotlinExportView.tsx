import {
  ArrowLeft,
  Check,
  Copy,
  Download,
  ExternalLink,
  FolderArchive,
  GitBranch,
  Globe,
  Loader2,
  LogOut,
  RefreshCw,
  Rocket,
  Smartphone,
} from 'lucide-react';
import {useCallback, useEffect, useRef, useState} from 'react';
import {KOTLIN_SOURCE_FILES} from '../data/kotlinExport';
import {BackupExportModal} from './BackupExportModal';
import {PWAInstallButton} from './PWAInstallButton';

interface MobileSourceFile {
  path: string;
  content: string;
}

interface GitHubSession {
  login: string;
  avatarUrl: string;
}

interface OneTapResult {
  owner: string;
  repo: string;
  branch: string;
  deletedArtifacts: number;
  deletedRuns: number;
  filesPushed: number;
  filesUploaded?: number;
  filesUnchanged?: number;
  commitSha: string;
  commitUrl: string;
  actionsUrl: string;
  run: {
    id: number;
    html_url: string;
    status: string;
    conclusion: string | null;
  } | null;
}

interface BuildArtifact {
  id: number;
  name: string;
  size_in_bytes: number;
}

interface BuildStatusData {
  latestRun: {
    id: number;
    name: string;
    status: string;
    conclusion: string | null;
    html_url: string;
  } | null;
  artifacts: BuildArtifact[];
  failedStep?: string | null;
  errorLog?: string | null;
}

type ExportTarget = 'expo' | 'kotlin';

interface PreparedAuthUrl {
  configured: boolean;
  url?: string;
  callbackUrl: string;
  expectedOrigin?: string;
}

export function KotlinExportView({onBackToLobby}: {onBackToLobby?: () => void}) {
  const [target, setTarget] = useState<ExportTarget>('expo');
  const [expoFiles, setExpoFiles] = useState<MobileSourceFile[]>([]);
  const [androidFiles, setAndroidFiles] = useState<MobileSourceFile[]>([]);
  const [selectedPath, setSelectedPath] = useState('expo/app.json');
  const [copied, setCopied] = useState(false);
  const [copiedUrl, setCopiedUrl] = useState(false);
  const [backupOpen, setBackupOpen] = useState(false);

  // GitHub OAuth + One-Tap Build state (server-side HttpOnly cookie + in-memory Bearer fallback for cookie-blocked iframes)
  const [ghSession, setGhSession] = useState<GitHubSession | null>(null);
  const [repoOwner, setRepoOwner] = useState('JJJadeja');
  const [repoName, setRepoName] = useState('CardsGameHouse');
  const [includeEas, setIncludeEas] = useState(false);
  const [oauthNeedsSetup, setOauthNeedsSetup] = useState<{callbackUrl: string} | null>(null);
  const [serverCallbackUrl, setServerCallbackUrl] = useState<string | null>(null);
  const [expectedOrigin, setExpectedOrigin] = useState<string | null>(null);
  const [ghBusy, setGhBusy] = useState(false);
  const [ghConnecting, setGhConnecting] = useState(false);
  const [deviceStarting, setDeviceStarting] = useState(false);
  const [ghError, setGhError] = useState<string | null>(null);
  const [syncResult, setSyncResult] = useState<OneTapResult | null>(null);
  const [buildStatus, setBuildStatus] = useState<BuildStatusData | null>(null);
  const [statusLoading, setStatusLoading] = useState(false);
  const [downloadingArtifactId, setDownloadingArtifactId] = useState<number | null>(null);
  const [copiedCallback, setCopiedCallback] = useState(false);
  const [deviceCodeInfo, setDeviceCodeInfo] = useState<{
    pollId: string;
    userCode: string;
    verificationUri: string;
    interval: number;
  } | null>(null);
  const [devicePollStatus, setDevicePollStatus] = useState<string>('Waiting for authorization…');
  const [deviceChecking, setDeviceChecking] = useState(false);
  const [copiedDeviceCode, setCopiedDeviceCode] = useState(false);

  const popupRef = useRef<Window | null>(null);
  const popupPollTimerRef = useRef<number | null>(null);
  const popupHadErrorRef = useRef(false);
  const ghBearerTokenRef = useRef<string | null>(null);
  const preparedAuthRef = useRef<PreparedAuthUrl | null>(null);

  const ghAuthHeaders = useCallback(
    (extra?: Record<string, string>, overrideToken?: string | null): Record<string, string> => {
      const headers: Record<string, string> = {...(extra ?? {})};
      const token = overrideToken ?? ghBearerTokenRef.current;
      if (token) {
        headers['Authorization'] = `Bearer ${token}`;
      }
      return headers;
    },
    []
  );

  const stopPopupPolling = useCallback(() => {
    if (popupPollTimerRef.current !== null) {
      window.clearInterval(popupPollTimerRef.current);
      popupPollTimerRef.current = null;
    }
  }, []);

  const prefetchAuthUrl = useCallback(async (ownerHint: string): Promise<PreparedAuthUrl | null> => {
    try {
      const hint = ownerHint.trim() ? `?login=${encodeURIComponent(ownerHint.trim())}` : '';
      const res = await fetch(`/api/github/auth-url${hint}`, {credentials: 'include'});
      if (!res.ok) return null;
      const data = (await res.json()) as PreparedAuthUrl;
      preparedAuthRef.current = data;
      if (data.callbackUrl) setServerCallbackUrl(data.callbackUrl);
      if (data.expectedOrigin) setExpectedOrigin(data.expectedOrigin);
      return data;
    } catch {
      return null;
    }
  }, []);

  const refreshGitHubSession = useCallback(
    async (overrideToken?: string | null): Promise<boolean> => {
      try {
        const res = await fetch('/api/github/session', {
          credentials: 'include',
          headers: ghAuthHeaders(undefined, overrideToken),
        });
        if (!res.ok) return false;
        const data = (await res.json()) as {
          connected: boolean;
          login?: string;
          avatarUrl?: string;
        };
        if (data.connected) {
          setGhSession({
            login: String(data.login || 'github'),
            avatarUrl: String(data.avatarUrl || ''),
          });
          setOauthNeedsSetup(null);
          setGhError(null);
          return true;
        }
        return false;
      } catch {
        return false;
      }
    },
    [ghAuthHeaders]
  );

  const verifySessionOrWarn = useCallback(
    async (fallbackLogin?: string, fallbackAvatar?: string, overrideToken?: string | null) => {
      const hasSession = await refreshGitHubSession(overrideToken);
      if (!hasSession) {
        setGhSession(null);
        setGhError(
          `GitHub approved @${fallbackLogin || 'your account'}, but your browser blocked the session cookie inside this preview frame. Tap "Other Browser Code" below — it signs in without iframe cookies.`
        );
        return false;
      }
      if (fallbackLogin) {
        setGhSession((prev) =>
          prev ?? {
            login: fallbackLogin,
            avatarUrl: fallbackAvatar || '',
          }
        );
      }
      return true;
    },
    [refreshGitHubSession]
  );

  const shareUrl =
    typeof window !== 'undefined'
      ? window.location.origin
      : 'https://ais-pre-wd7ilymvhcckwl3ta5sakk-22342659024.asia-northeast1.run.app';

  const displayedCallbackUrl = serverCallbackUrl || `${shareUrl}/auth/github/callback`;
  const hasOriginMismatch =
    typeof window !== 'undefined' &&
    Boolean(expectedOrigin) &&
    window.location.origin !== expectedOrigin;

  const handleCopyShareUrl = async () => {
    try {
      await navigator.clipboard.writeText(shareUrl);
      setCopiedUrl(true);
      window.setTimeout(() => setCopiedUrl(false), 1800);
    } catch {
      // Ignore
    }
  };

  useEffect(() => {
    refreshGitHubSession();
    prefetchAuthUrl(repoOwner);

    const handleMessage = (event: MessageEvent) => {
      if (event.origin !== window.location.origin) return;
      if (!popupRef.current || event.source !== popupRef.current) return;

      if (event.data?.type === 'GITHUB_OAUTH_SUCCESS') {
        stopPopupPolling();
        popupRef.current = null;
        popupHadErrorRef.current = false;
        setGhConnecting(false);
        verifySessionOrWarn(
          String(event.data.login || 'github'),
          String(event.data.avatarUrl || '')
        );
      } else if (event.data?.type === 'GITHUB_OAUTH_ERROR') {
        stopPopupPolling();
        popupRef.current = null;
        popupHadErrorRef.current = true;
        setGhConnecting(false);
        setGhError(String(event.data.error || 'GitHub authorization was cancelled.'));
        prefetchAuthUrl(repoOwner);
      }
    };

    window.addEventListener('message', handleMessage);
    return () => {
      window.removeEventListener('message', handleMessage);
      stopPopupPolling();
    };
  }, [prefetchAuthUrl, refreshGitHubSession, repoOwner, stopPopupPolling, verifySessionOrWarn]);

  // Mobile tabs often sever window.opener or block window.close(); re-check session when returning focus to this tab
  useEffect(() => {
    if (!ghConnecting || ghSession) return;
    let active = true;

    const checkOnReturn = async () => {
      if (!active) return;
      const ok = await refreshGitHubSession();
      if (ok && active) {
        stopPopupPolling();
        popupRef.current = null;
        setGhConnecting(false);
      }
    };

    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        void checkOnReturn();
      }
    };

    window.addEventListener('focus', checkOnReturn);
    document.addEventListener('visibilitychange', onVisibility);
    const intervalId = window.setInterval(checkOnReturn, 1800);

    return () => {
      active = false;
      window.removeEventListener('focus', checkOnReturn);
      document.removeEventListener('visibilitychange', onVisibility);
      window.clearInterval(intervalId);
    };
  }, [ghConnecting, ghSession, refreshGitHubSession, stopPopupPolling]);

  useEffect(() => {
    fetch('/api/expo-files')
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (data?.files?.length) {
          setExpoFiles(data.files);
          setSelectedPath(data.files[0].path);
        }
      })
      .catch(() => {});

    fetch('/api/android-files')
      .then((r) => (r.ok ? r.json() : null))
      .then((data) => {
        if (data?.files?.length) {
          setAndroidFiles(data.files);
        }
      })
      .catch(() => {});
  }, []);

  const pollDeviceFlowOnce = useCallback(
    async (pollId: string, currentInterval: number) => {
      setDeviceChecking(true);
      try {
        const res = await fetch('/api/github/device/poll', {
          method: 'POST',
          credentials: 'include',
          headers: {'Content-Type': 'application/json'},
          body: JSON.stringify({pollId}),
        });
        const data = (await res.json()) as {
          status?: string;
          interval?: number;
          login?: string;
          avatarUrl?: string;
          sessionToken?: string;
          error?: string;
        };

        if (!res.ok && data.error) {
          setGhError(data.error);
          if (res.status === 400) setDeviceCodeInfo(null);
          return 'done' as const;
        }

        if (data.status === 'authorized') {
          if (data.sessionToken) {
            ghBearerTokenRef.current = data.sessionToken;
          }
          setDeviceCodeInfo(null);
          await verifySessionOrWarn(
            String(data.login || 'github'),
            String(data.avatarUrl || ''),
            data.sessionToken || null
          );
          return 'done' as const;
        }
        if (data.status === 'error') {
          setGhError(data.error || 'Device login failed or expired.');
          setDeviceCodeInfo(null);
          return 'done' as const;
        }
        if (data.status === 'slow_down') {
          const nextInterval = Math.max(currentInterval + 5, Number(data.interval) || 10);
          setDevicePollStatus(`GitHub requested slower polling (${nextInterval}s)…`);
          setDeviceCodeInfo((prev) => (prev ? {...prev, interval: nextInterval} : prev));
          return 'continue' as const;
        }
        setDevicePollStatus('Waiting for approval on github.com/login/device…');
        return 'continue' as const;
      } catch {
        setDevicePollStatus('Network hiccup; retrying…');
        return 'continue' as const;
      } finally {
        setDeviceChecking(false);
      }
    },
    [verifySessionOrWarn]
  );

  useEffect(() => {
    if (!deviceCodeInfo || ghSession) return;
    let cancelled = false;
    let timerId: number | null = null;
    const waitMs = Math.max(6000, (deviceCodeInfo.interval + 1) * 1000);

    const schedule = (delayMs: number) => {
      timerId = window.setTimeout(async () => {
        if (cancelled) return;
        const outcome = await pollDeviceFlowOnce(deviceCodeInfo.pollId, deviceCodeInfo.interval);
        if (!cancelled && outcome === 'continue') {
          schedule(waitMs);
        }
      }, delayMs);
    };

    schedule(waitMs);
    return () => {
      cancelled = true;
      if (timerId !== null) window.clearTimeout(timerId);
    };
  }, [deviceCodeInfo, ghSession, pollDeviceFlowOnce]);

  const attachPopupMonitor = (popup: Window) => {
    popupRef.current = popup;
    stopPopupPolling();
    popupPollTimerRef.current = window.setInterval(async () => {
      if (!popup.closed) return;
      stopPopupPolling();
      popupRef.current = null;
      setGhConnecting(false);
      const ok = await refreshGitHubSession();
      if (!ok && !popupHadErrorRef.current) {
        setGhError((prev) =>
          prev ||
          'GitHub sign-in window closed before completing. If your mobile browser blocks preview-frame cookies, tap "Other Browser Code" instead.'
        );
        void prefetchAuthUrl(repoOwner);
      }
    }, 500);
  };

  const handleConnectGitHub = async () => {
    setGhError(null);
    setDeviceCodeInfo(null);
    popupHadErrorRef.current = false;

    const cached = preparedAuthRef.current;
    if (cached && !cached.configured) {
      setOauthNeedsSetup({callbackUrl: cached.callbackUrl});
      return;
    }

    if (cached?.configured && cached.url) {
      preparedAuthRef.current = null;
      const popup = window.open(cached.url, 'github_oauth_popup', 'width=600,height=720');
      if (!popup) {
        // Restore cached URL or prepare a fresh one if popup was blocked
        void prefetchAuthUrl(repoOwner);
        setGhError(
          'Popup was blocked by your browser. Allow popups for this site or tap "Other Browser Code".'
        );
        return;
      }
      setGhConnecting(true);
      attachPopupMonitor(popup);
      return;
    }

    setGhConnecting(true);
    try {
      const data = await prefetchAuthUrl(repoOwner);
      if (!data) {
        setGhConnecting(false);
        setGhError('Unable to reach server for GitHub OAuth link.');
        return;
      }
      if (!data.configured || !data.url) {
        setGhConnecting(false);
        setOauthNeedsSetup({callbackUrl: data.callbackUrl});
        return;
      }

      const popup = window.open(data.url, 'github_oauth_popup', 'width=600,height=720');
      if (!popup) {
        setGhConnecting(false);
        setGhError(
          'GitHub login link is now ready — tap "Connect GitHub" once more to open it, or tap "Other Browser Code".'
        );
        return;
      }
      preparedAuthRef.current = null;
      attachPopupMonitor(popup);
    } catch {
      setGhConnecting(false);
      setGhError('Unable to start GitHub OAuth flow.');
    }
  };

  const handleStartDeviceFlow = async () => {
    setGhError(null);
    setGhConnecting(false);
    setDeviceStarting(true);
    setDevicePollStatus('Enter this code at github.com/login/device and approve…');
    try {
      const res = await fetch('/api/github/device/start', {
        method: 'POST',
        credentials: 'include',
      });
      const data = await res.json();
      if (data.configured === false) {
        setOauthNeedsSetup({callbackUrl: data.callbackUrl});
        return;
      }
      if (!res.ok) {
        setGhError(data.error || 'Could not generate cross-browser code.');
        return;
      }
      setOauthNeedsSetup(null);
      setDeviceCodeInfo({
        pollId: data.pollId,
        userCode: data.userCode,
        verificationUri: data.verificationUri,
        interval: Math.max(5, Number(data.interval) || 5),
      });
    } catch {
      setGhError('Unable to start cross-browser sign-in.');
    } finally {
      setDeviceStarting(false);
    }
  };

  const handleDisconnectGitHub = async () => {
    if (ghSession) {
      fetch('/api/github/logout', {
        method: 'POST',
        credentials: 'include',
        headers: ghAuthHeaders(),
      }).catch(() => {});
    }
    ghBearerTokenRef.current = null;
    setGhSession(null);
    setSyncResult(null);
    setBuildStatus(null);
    void prefetchAuthUrl(repoOwner);
  };

  const handleOneTapBuild = async () => {
    if (!ghSession) return;
    setGhBusy(true);
    setGhError(null);
    setSyncResult(null);
    setBuildStatus(null);
    try {
      const res = await fetch('/api/github/one-tap-build', {
        method: 'POST',
        credentials: 'include',
        headers: ghAuthHeaders({'Content-Type': 'application/json'}),
        body: JSON.stringify({
          owner: repoOwner.trim(),
          repo: repoName.trim(),
          includeEas,
        }),
      });
      const rawText = await res.text();
      let data: {error?: string; details?: string} & Partial<OneTapResult> = {};
      try {
        data = rawText ? (JSON.parse(rawText) as typeof data) : {};
      } catch {
        data = {};
      }
      if (!res.ok) {
        const fallback =
          res.status === 504
            ? 'The GitHub sync timed out while waiting on rate limits. Wait a moment and tap One-Tap Push again.'
            : `One-tap push failed (${res.status}).`;
        setGhError(data.error || fallback);
        if (res.status === 401) {
          ghBearerTokenRef.current = null;
          setGhSession(null);
        }
        return;
      }
      setSyncResult(data as OneTapResult);
    } catch {
      setGhError('Network error while pushing files to GitHub.');
    } finally {
      setGhBusy(false);
    }
  };

  const handleRefreshStatus = async () => {
    if (!ghSession) return;
    setStatusLoading(true);
    setGhError(null);
    try {
      const params = new URLSearchParams({
        owner: repoOwner.trim(),
        repo: repoName.trim(),
      });
      const res = await fetch(`/api/github/status?${params.toString()}`, {
        credentials: 'include',
        headers: ghAuthHeaders(),
      });
      const data = await res.json();
      if (!res.ok) {
        setGhError(data.error || 'Could not read build status.');
        if (res.status === 401) {
          ghBearerTokenRef.current = null;
          setGhSession(null);
        }
        return;
      }
      setBuildStatus(data);
    } catch {
      setGhError('Failed to check workflow status.');
    } finally {
      setStatusLoading(false);
    }
  };

  const handleDownloadArtifact = async (artifact: BuildArtifact) => {
    if (!ghSession) return;
    setDownloadingArtifactId(artifact.id);
    setGhError(null);
    try {
      const params = new URLSearchParams({
        owner: repoOwner.trim(),
        repo: repoName.trim(),
        artifactId: String(artifact.id),
      });
      const res = await fetch(`/api/github/artifact?${params.toString()}`, {
        credentials: 'include',
        headers: ghAuthHeaders(),
      });
      if (!res.ok) {
        setGhError('Failed downloading APK artifact.');
        if (res.status === 401) {
          ghBearerTokenRef.current = null;
          setGhSession(null);
        }
        return;
      }
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${artifact.name}.zip`;
      a.click();
      URL.revokeObjectURL(url);
    } catch {
      setGhError('Network error while downloading APK artifact.');
    } finally {
      setDownloadingArtifactId(null);
    }
  };

  const displayFiles: MobileSourceFile[] =
    target === 'expo'
      ? expoFiles
      : androidFiles.length > 0
        ? androidFiles
        : KOTLIN_SOURCE_FILES.map((f) => ({path: f.packagePath, content: f.code}));

  const activeFile = displayFiles.find((f) => f.path === selectedPath) ?? displayFiles[0];

  const handleSwitchTarget = (next: ExportTarget) => {
    setTarget(next);
    const list =
      next === 'expo'
        ? expoFiles
        : androidFiles.length > 0
          ? androidFiles
          : KOTLIN_SOURCE_FILES.map((f) => ({path: f.packagePath, content: f.code}));
    if (list.length > 0) {
      setSelectedPath(list[0].path);
    }
  };

  const handleCopy = async () => {
    if (!activeFile) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // Ignore
    }
  };

  const handleDownloadSingle = () => {
    if (!activeFile) return;
    const blob = new Blob([activeFile.content], {type: 'text/plain;charset=utf-8'});
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = activeFile.path.split('/').pop() || 'Source.tsx';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-6 sm:py-8 space-y-6">
      {onBackToLobby && (
        <div className="flex items-center justify-between gap-3">
          <button
            type="button"
            onClick={onBackToLobby}
            aria-label="Back to Lobby"
            className="px-3.5 py-2 rounded-xl bg-white/10 hover:bg-white/20 border border-white/15 text-white text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            Back to Lobby
          </button>
          <span className="text-xs text-emerald-100/70">Mobile APK &amp; Expo Build Center</span>
        </div>
      )}
      {/* One-Tap GitHub OAuth Sync & Cloud APK Builder */}
      <div className="bg-[#0D2B20] border border-[#EED27E]/50 rounded-2xl p-5 space-y-4">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="flex items-center gap-2 text-xs font-semibold text-[#EED27E]">
              <GitBranch className="w-4 h-4" />
              <span>GitHub OAuth · One-Tap Clean, Push & Build APK</span>
            </div>
            <h2 className="font-display text-lg sm:text-xl font-bold text-white">
              One-Tap Push to {repoOwner}/{repoName} & Build APK
            </h2>
            <p className="text-xs text-emerald-100/80 max-w-2xl leading-relaxed">
              Deletes old workflow runs and artifacts, pushes all project files in one commit, starts{' '}
              <strong className="text-white">Build Android APK</strong>, and lets you download the built{' '}
              <code className="font-mono text-[#EED27E]">.apk</code> zip right here.
            </p>
          </div>

          {!ghSession ? (
            <div className="flex flex-wrap items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={handleConnectGitHub}
                disabled={ghConnecting || deviceStarting}
                className="px-4 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-2 shrink-0 whitespace-nowrap shadow-lg hover:brightness-105 cursor-pointer disabled:opacity-60"
              >
                {ghConnecting ? (
                  <Loader2 className="w-4 h-4 animate-spin" />
                ) : (
                  <GitBranch className="w-4 h-4" />
                )}
                {ghConnecting ? 'Connecting…' : 'Connect GitHub (Switch Account)'}
              </button>
              <button
                type="button"
                onClick={handleStartDeviceFlow}
                disabled={deviceStarting}
                className="px-3.5 py-2.5 rounded-xl bg-white/10 hover:bg-white/15 text-white text-xs font-semibold inline-flex items-center gap-2 shrink-0 whitespace-nowrap cursor-pointer disabled:opacity-60"
              >
                {deviceStarting && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                {deviceStarting ? 'Getting Code…' : 'Other Browser Code'}
              </button>
              <a
                href="/api/project-bundle"
                download="club-regale-full-backup.zip"
                className="px-3.5 py-2.5 rounded-xl bg-white/10 hover:bg-white/15 text-[#EED27E] text-xs font-semibold inline-flex items-center gap-1.5 shrink-0 whitespace-nowrap"
              >
                <FolderArchive className="w-3.5 h-3.5" />
                Full Backup (.zip)
              </a>
              <button
                type="button"
                onClick={() => setBackupOpen(true)}
                className="px-3.5 py-2.5 rounded-xl bg-white/10 hover:bg-white/15 border border-[#EED27E]/40 text-white text-xs font-semibold inline-flex items-center gap-1.5 shrink-0 whitespace-nowrap cursor-pointer"
              >
                <Download className="w-3.5 h-3.5 text-[#EED27E]" />
                Backup Packs
              </button>
            </div>
          ) : (
            <div className="flex items-center gap-3 shrink-0">
              <div className="text-xs text-emerald-100/85">
                Signed in as <strong className="text-white">@{ghSession.login}</strong>
              </div>
              <button
                type="button"
                onClick={handleDisconnectGitHub}
                className="px-3 py-2 rounded-lg bg-white/10 hover:bg-white/15 text-xs font-semibold text-white inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0"
              >
                <LogOut className="w-3.5 h-3.5" />
                Disconnect
              </button>
            </div>
          )}
        </div>

        {!ghSession && (
          <div className="rounded-xl bg-[#071B14]/80 border border-white/10 px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 text-[11px] text-emerald-100/80">
            <div className="min-w-0 flex-1">
              <span className="text-[#EED27E] font-semibold">GitHub OAuth Callback URL: </span>
              <code className="font-mono text-white break-all">{displayedCallbackUrl}</code>
            </div>
            <button
              type="button"
              onClick={async () => {
                try {
                  await navigator.clipboard.writeText(displayedCallbackUrl);
                  setCopiedCallback(true);
                  window.setTimeout(() => setCopiedCallback(false), 1800);
                } catch {
                  // Ignore
                }
              }}
              className="px-2.5 py-1 rounded-lg bg-white/10 hover:bg-white/15 text-[#EED27E] font-semibold inline-flex items-center gap-1 cursor-pointer whitespace-nowrap shrink-0"
            >
              {copiedCallback ? <Check className="w-3 h-3" /> : <Copy className="w-3 h-3" />}
              {copiedCallback ? 'Copied' : 'Copy Callback URL'}
            </button>
          </div>
        )}

        {hasOriginMismatch && !ghSession && expectedOrigin && (
          <div className="rounded-xl bg-amber-950/60 border border-amber-400/40 px-4 py-2.5 text-xs text-amber-100">
            GitHub sign-in must be opened from the app runtime origin{' '}
            <code className="font-mono text-white break-all">{expectedOrigin}</code> (current:{' '}
            <code className="font-mono text-amber-200 break-all">{shareUrl}</code>).
          </div>
        )}

        {deviceCodeInfo && !ghSession && (
          <div className="rounded-xl bg-[#071B14] border border-[#EED27E]/45 p-4 space-y-2.5 text-xs text-emerald-100/85">
            <div className="font-semibold text-[#EED27E]">
              Authorize from Your Other Browser (Where @{repoOwner} Is Logged In)
            </div>
            <div className="flex flex-wrap items-center gap-3">
              <span className="font-mono text-lg font-bold tracking-widest text-white bg-black/40 px-3 py-1.5 rounded-lg border border-white/15">
                {deviceCodeInfo.userCode}
              </span>
              <button
                type="button"
                onClick={async () => {
                  try {
                    await navigator.clipboard.writeText(deviceCodeInfo.userCode);
                    setCopiedDeviceCode(true);
                    window.setTimeout(() => setCopiedDeviceCode(false), 1800);
                  } catch {
                    // Ignore
                  }
                }}
                className="px-3 py-2 rounded-lg bg-white/10 hover:bg-white/15 text-xs font-semibold text-white cursor-pointer whitespace-nowrap"
              >
                {copiedDeviceCode ? 'Copied Code' : 'Copy Code'}
              </button>
              <a
                href={deviceCodeInfo.verificationUri}
                target="_blank"
                rel="noreferrer"
                className="px-3.5 py-2 rounded-lg bg-[#EED27E] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 whitespace-nowrap"
              >
                <ExternalLink className="w-3.5 h-3.5" />
                Open github.com/login/device
              </a>
              <button
                type="button"
                disabled={deviceChecking}
                onClick={() => pollDeviceFlowOnce(deviceCodeInfo.pollId, deviceCodeInfo.interval)}
                className="px-3 py-2 rounded-lg bg-emerald-400/20 hover:bg-emerald-400/30 border border-emerald-400/40 text-xs font-semibold text-emerald-100 inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap disabled:opacity-60"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${deviceChecking ? 'animate-spin' : ''}`} />
                {deviceChecking ? 'Checking…' : 'I Approved — Check Now'}
              </button>
            </div>
            <p className="text-[11px] text-emerald-100/75">
              {devicePollStatus}
            </p>
          </div>
        )}

        {oauthNeedsSetup && (
          <div className="rounded-xl bg-[#071B14] border border-[#EED27E]/40 p-4 space-y-2.5 text-xs text-emerald-100/85">
            <div className="font-semibold text-[#EED27E]">
              One-Time GitHub OAuth Setup Required in AI Studio Secrets
            </div>
            <ol className="space-y-1.5 list-decimal list-inside leading-relaxed">
              <li>
                Open <strong>github.com/settings/developers</strong> (on either GitHub account) →{' '}
                <strong>OAuth Apps</strong> → <strong>New OAuth App</strong>.
              </li>
              <li>
                Paste this Authorization Callback URL:{' '}
                <code className="font-mono text-white break-all">{oauthNeedsSetup.callbackUrl}</code>{' '}
                <button
                  type="button"
                  onClick={async () => {
                    try {
                      await navigator.clipboard.writeText(oauthNeedsSetup.callbackUrl);
                      setCopiedCallback(true);
                      window.setTimeout(() => setCopiedCallback(false), 1800);
                    } catch {
                      // Ignore
                    }
                  }}
                  className="ml-1 inline-flex items-center gap-1 px-2 py-0.5 rounded bg-white/10 text-[#EED27E] font-semibold cursor-pointer"
                >
                  {copiedCallback ? 'Copied' : 'Copy URL'}
                </button>
              </li>
              <li>
                Check <strong>Enable Device Flow</strong> on that OAuth App page if you want to
                authorize from your other browser.
              </li>
              <li>
                Add <strong>GITHUB_CLIENT_ID</strong> and <strong>GITHUB_CLIENT_SECRET</strong> in AI
                Studio’s <strong>Settings → Secrets</strong>, then tap <strong>Connect GitHub</strong>.
              </li>
            </ol>
          </div>
        )}

        {ghError && (
          <div className="rounded-xl bg-red-950/60 border border-red-400/40 px-4 py-2.5 text-xs text-red-100 flex flex-wrap items-center justify-between gap-2">
            <span className="flex-1 min-w-[200px]">{ghError}</span>
            {!ghSession && !deviceCodeInfo && (
              <button
                type="button"
                onClick={handleStartDeviceFlow}
                disabled={deviceStarting}
                className="px-3 py-1.5 rounded-lg bg-[#EED27E] text-[#1A1306] font-bold inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0"
              >
                {deviceStarting ? 'Getting Code…' : 'Use Other Browser Code'}
              </button>
            )}
          </div>
        )}

        {ghSession && (
          <div className="pt-2 border-t border-white/10 space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-12 gap-3 items-end">
              <div className="sm:col-span-4">
                <label className="block text-[11px] font-semibold text-emerald-100/75 mb-1">
                  GitHub Owner
                </label>
                <input
                  type="text"
                  value={repoOwner}
                  onChange={(e) => setRepoOwner(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg bg-[#071812] border border-white/15 text-xs font-mono text-white focus:outline-none focus:border-[#EED27E]"
                />
              </div>
              <div className="sm:col-span-4">
                <label className="block text-[11px] font-semibold text-emerald-100/75 mb-1">
                  Repository Name
                </label>
                <input
                  type="text"
                  value={repoName}
                  onChange={(e) => setRepoName(e.target.value)}
                  className="w-full px-3 py-2 rounded-lg bg-[#071812] border border-white/15 text-xs font-mono text-white focus:outline-none focus:border-[#EED27E]"
                />
              </div>
              <div className="sm:col-span-4">
                <button
                  type="button"
                  disabled={ghBusy}
                  onClick={handleOneTapBuild}
                  className="w-full px-4 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center justify-center gap-2 shadow-lg hover:brightness-105 cursor-pointer whitespace-nowrap disabled:opacity-60"
                >
                  {ghBusy ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      Syncing Changed Files & Starting…
                    </>
                  ) : (
                    <>
                      <Rocket className="w-4 h-4" />
                      One-Tap Push & Run APK Build
                    </>
                  )}
                </button>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3">
              <label className="inline-flex items-center gap-2 text-xs text-emerald-100/80 cursor-pointer">
                <input
                  type="checkbox"
                  checked={includeEas}
                  onChange={(e) => setIncludeEas(e.target.checked)}
                  className="rounded border-white/30 bg-[#071812]"
                />
                <span>Also trigger Expo.dev EAS workflow (requires EXPO_TOKEN secret in GitHub)</span>
              </label>

              <button
                type="button"
                disabled={statusLoading}
                onClick={handleRefreshStatus}
                className="px-3 py-1.5 rounded-lg bg-white/10 hover:bg-white/15 text-xs font-semibold text-white inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${statusLoading ? 'animate-spin' : ''}`} />
                {statusLoading ? 'Checking…' : 'Check Build Status'}
              </button>
            </div>

            {(syncResult || buildStatus?.latestRun) && (
              <div className="rounded-xl bg-[#071B14] border border-emerald-400/35 p-4 space-y-3">
                {syncResult && (
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div className="text-xs text-emerald-100 space-y-0.5">
                      <div className="font-semibold text-white">
                        Sync Complete · Workflow Triggered
                      </div>
                      <div className="text-emerald-100/75 tabular-nums">
                        Deleted {syncResult.deletedArtifacts} old artifacts · {syncResult.deletedRuns} old runs ·{' '}
                        {typeof syncResult.filesUploaded === 'number' &&
                        typeof syncResult.filesUnchanged === 'number'
                          ? `Synced ${syncResult.filesPushed} files (${syncResult.filesUploaded} updated, ${syncResult.filesUnchanged} unchanged)`
                          : `Pushed ${syncResult.filesPushed} files`}{' '}
                        to {syncResult.owner}/{syncResult.repo} ({syncResult.branch})
                      </div>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <a
                        href={syncResult.run?.html_url || syncResult.actionsUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="px-3 py-1.5 rounded-lg bg-[#EED27E] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 whitespace-nowrap shrink-0"
                      >
                        <ExternalLink className="w-3.5 h-3.5" />
                        Open Workflow Run
                      </a>
                    </div>
                  </div>
                )}

                {buildStatus?.latestRun && (
                  <div className={`${syncResult ? 'pt-2.5 border-t border-white/10' : ''} space-y-2.5 text-xs`}>
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="text-emerald-100/85">
                        Latest Run: <strong className="text-white">{buildStatus.latestRun.name}</strong> · Status:{' '}
                        <strong className="text-[#EED27E]">
                          {buildStatus.latestRun.conclusion || buildStatus.latestRun.status}
                        </strong>
                        {buildStatus.failedStep ? (
                          <span className="text-red-300"> · Failed step: {buildStatus.failedStep}</span>
                        ) : null}
                      </div>

                      {buildStatus.artifacts.length > 0 && (
                        <div className="flex flex-wrap items-center gap-2">
                          {buildStatus.artifacts.map((art) => (
                            <button
                              key={art.id}
                              type="button"
                              disabled={downloadingArtifactId === art.id}
                              onClick={() => handleDownloadArtifact(art)}
                              className="px-3.5 py-1.5 rounded-lg bg-emerald-400 text-[#061812] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0"
                            >
                              <Download className="w-3.5 h-3.5" />
                              {downloadingArtifactId === art.id
                                ? 'Downloading…'
                                : `Download ${art.name}.zip (${(art.size_in_bytes / (1024 * 1024)).toFixed(1)} MB)`}
                            </button>
                          ))}
                        </div>
                      )}
                    </div>

                    {buildStatus.errorLog && (
                      <pre className="p-3 rounded-lg bg-black/50 border border-red-400/35 text-[11px] font-mono text-red-100 overflow-x-auto max-h-56 whitespace-pre-wrap">
                        {buildStatus.errorLog}
                      </pre>
                    )}
                  </div>
                )}
              </div>
            )}
          </div>
        )}
      </div>

      {/* Zero-PC Phone Browser Install & APK Generator */}
      <div className="bg-[#0D2B20] border border-[#EED27E]/35 rounded-2xl p-5 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="space-y-1">
          <div className="flex items-center gap-2 text-xs font-semibold text-[#EED27E]">
            <Globe className="w-4 h-4" />
            <span>No PC or Coding Needed · Phone Browser Only</span>
          </div>
          <h2 className="font-display text-lg font-bold text-white">
            Install Directly on Your Phone or Generate an APK in Chrome
          </h2>
          <p className="text-xs text-emerald-100/80 max-w-2xl leading-relaxed">
            Open the app directly in <strong className="text-white">Chrome / Safari</strong> on your
            phone and tap <strong className="text-white">Install App</strong> (or Chrome’s{' '}
            <strong>⋮ → Add to Home screen</strong>). Note: External tools like{' '}
            <strong className="text-[#EED27E]">pwabuilder.com</strong> cannot scan private preview
            links that require Google login—first publish/deploy to a public URL, then paste that
            public URL into PWABuilder.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 shrink-0">
          <PWAInstallButton />
          <button
            type="button"
            onClick={handleCopyShareUrl}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-white/10 hover:bg-white/15 text-white text-xs font-semibold cursor-pointer whitespace-nowrap shrink-0"
          >
            {copiedUrl ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
            {copiedUrl ? 'Copied App URL' : 'Copy App URL for PWABuilder'}
          </button>
        </div>
      </div>

      <div className="flex flex-col lg:flex-row lg:items-end justify-between gap-4">
        <div className="space-y-3">
          <div className="inline-flex items-center gap-1 p-1 bg-[#082018] border border-[#C9A44C]/30 rounded-xl">
            <button
              type="button"
              onClick={() => handleSwitchTarget('expo')}
              className={`px-3.5 py-1.5 text-xs font-semibold rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                target === 'expo'
                  ? 'bg-[#EED27E] text-[#1A1306]'
                  : 'text-emerald-100/75 hover:text-white'
              }`}
            >
              Expo.dev & Physical Phone
            </button>
            <button
              type="button"
              onClick={() => handleSwitchTarget('kotlin')}
              className={`px-3.5 py-1.5 text-xs font-semibold rounded-lg transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                target === 'kotlin'
                  ? 'bg-[#EED27E] text-[#1A1306]'
                  : 'text-emerald-100/75 hover:text-white'
              }`}
            >
              Native Kotlin & Compose
            </button>
          </div>

          <div>
            <h1 className="font-display text-2xl sm:text-3xl font-bold text-white">
              {target === 'expo'
                ? 'Expo.dev Build Setup & Physical Phone Launcher'
                : 'Native Android APK & Kotlin Compose Project'}
            </h1>
            <p className="text-sm text-emerald-100/75 mt-1 max-w-2xl">
              {target === 'expo' ? (
                <>
                  Ready-to-run Expo SDK 52 mobile wrapper inside{' '}
                  <code className="font-mono text-[#EED27E]">expo/</code> configured for instant{' '}
                  <strong className="text-white">Expo Go</strong> phone testing and{' '}
                  <strong className="text-white">expo.dev EAS Build</strong> downloadable Android APKs.
                </>
              ) : (
                <>
                  Complete pure Kotlin + Jetpack Compose project inside{' '}
                  <code className="font-mono text-[#EED27E]">android/</code> with a GitHub Actions
                  workflow to compile a downloadable <code className="font-mono text-[#EED27E]">.apk</code> in the cloud.
                </>
              )}
            </p>
          </div>
        </div>

        {target === 'expo' ? (
          <a
            href="/api/expo-bundle"
            download="club-regale-expo-eas.zip"
            className="px-5 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-2 shrink-0 whitespace-nowrap shadow-lg hover:brightness-105"
          >
            <Smartphone className="w-4 h-4" />
            Download Expo.dev Project (.zip)
          </a>
        ) : (
          <a
            href="/api/android-bundle"
            download="club-regale-android-kotlin.zip"
            className="px-5 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-2 shrink-0 whitespace-nowrap shadow-lg hover:brightness-105"
          >
            <FolderArchive className="w-4 h-4" />
            Download Android Project (.zip)
          </a>
        )}
      </div>

      {target === 'expo' ? (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl p-5 space-y-1.5">
            <div className="text-xs text-[#EED27E] font-semibold">01. Instant Phone Test</div>
            <div className="font-semibold text-white">Scan QR with Expo Go</div>
            <p className="text-xs text-emerald-100/75 leading-relaxed">
              Run <code className="font-mono text-white">cd expo && npm install && npx expo start --tunnel</code> and
              scan the QR code in Expo Go on Android or iPhone.
            </p>
          </div>
          <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl p-5 space-y-1.5">
            <div className="text-xs text-[#EED27E] font-semibold">02. Cloud APK on expo.dev</div>
            <div className="font-semibold text-white">EAS Preview APK Profile</div>
            <p className="text-xs text-emerald-100/75 leading-relaxed">
              Run <code className="font-mono text-white">npm i -g eas-cli && eas login</code> then{' '}
              <code className="font-mono text-white">eas build -p android --profile preview</code> to download an
              installable <code className="font-mono">.apk</code> link straight to your phone.
            </p>
          </div>
          <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl p-5 space-y-1.5">
            <div className="text-xs text-[#EED27E] font-semibold">03. Live URL & Rotation</div>
            <div className="font-semibold text-white">In-App Device Drawer</div>
            <p className="text-xs text-emerald-100/75 leading-relaxed">
              Tap <strong className="text-white">Device</strong> in the phone shell to toggle Auto / Portrait /
              Landscape orientation or switch between Hosted and local Wi-Fi URLs.
            </p>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl p-5 space-y-1.5">
            <div className="text-xs text-[#EED27E] font-semibold">01. GitHub Actions APK</div>
            <div className="font-semibold text-white">Zero Local Setup</div>
            <p className="text-xs text-emerald-100/75 leading-relaxed">
              Push this repository to GitHub (or upload the downloaded ZIP). GitHub Actions runs{' '}
              <code className="font-mono">gradle assembleDebug</code> and outputs{' '}
              <code className="font-mono">app-debug.apk</code> under Actions Artifacts.
            </p>
          </div>
          <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl p-5 space-y-1.5">
            <div className="text-xs text-[#EED27E] font-semibold">02. Android Studio</div>
            <div className="font-semibold text-white">Open android/ Folder</div>
            <p className="text-xs text-emerald-100/75 leading-relaxed">
              Open the <code className="font-mono">android/</code> folder directly in Android Studio
              Ladybug+ with JDK 17 to run on an emulator, physical device, or build a signed Release APK.
            </p>
          </div>
          <div className="bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl p-5 space-y-1.5">
            <div className="text-xs text-[#EED27E] font-semibold">03. Pure Native Stack</div>
            <div className="font-semibold text-white">Kotlin + Jetpack Compose</div>
            <p className="text-xs text-emerald-100/75 leading-relaxed">
              Built with Jetpack Compose, Material 3 WindowSizeClass, NsdManager Wi-Fi Host/Join,
              DataStore persistence, and WorkManager turn notifications.
            </p>
          </div>
        </div>
      )}

      {/* Live Disk File Browser */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-4 bg-[#0D2B20] border border-[#C9A44C]/35 rounded-2xl divide-y divide-white/5 overflow-hidden max-h-[560px] overflow-y-auto">
          {displayFiles.length === 0 ? (
            <div className="p-5 text-xs text-emerald-100/60">Loading project files…</div>
          ) : (
            displayFiles.map((file) => {
              const active = activeFile?.path === file.path;
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`w-full text-left px-4 py-3 transition-colors cursor-pointer ${
                    active ? 'bg-[#134232]' : 'hover:bg-white/5'
                  }`}
                >
                  <div className="font-mono text-xs font-semibold text-[#EED27E] truncate">
                    {file.path.split('/').pop()}
                  </div>
                  <div className="font-mono text-[11px] text-emerald-100/60 truncate mt-0.5">
                    {file.path}
                  </div>
                </button>
              );
            })
          )}
        </div>

        <div className="lg:col-span-8 bg-[#071610] text-slate-100 rounded-2xl border border-[#C9A44C]/35 overflow-hidden">
          <div className="px-5 py-3.5 border-b border-white/10 flex flex-wrap items-center justify-between gap-3">
            <span className="font-mono text-xs text-emerald-100/80 truncate">
              {activeFile?.path ?? 'Select a file'}
            </span>
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={handleCopy}
                disabled={!activeFile}
                className="px-3 py-1.5 text-xs font-medium bg-white/10 hover:bg-white/15 text-white rounded-lg inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0 disabled:opacity-40"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
              <button
                type="button"
                onClick={handleDownloadSingle}
                disabled={!activeFile}
                className="px-3 py-1.5 text-xs font-semibold bg-[#EED27E] text-[#1A1306] rounded-lg inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0 disabled:opacity-40"
              >
                <Download className="w-3.5 h-3.5" />
                Save File
              </button>
            </div>
          </div>

          <pre className="p-5 overflow-x-auto text-xs font-mono leading-relaxed text-slate-200 max-h-[520px]">
            <code>{activeFile?.content ?? ''}</code>
          </pre>
        </div>
      </div>
      <BackupExportModal isOpen={backupOpen} onClose={() => setBackupOpen(false)} />
    </div>
  );
}
