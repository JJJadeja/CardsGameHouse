import {Download, Smartphone, WifiOff, X} from 'lucide-react';
import {useState} from 'react';
import {useOnlineStatus, usePWAInstall} from '../hooks/usePWAInstall';

export function PWAInstallButton() {
  const {isInstallable, isInstalled, isIOS, install} = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  if (isInstalled) {
    return null;
  }

  const handleClick = async () => {
    if (isInstallable) {
      const ok = await install();
      if (ok) return;
    }
    setShowGuide(true);
  };

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-[#EED27E] text-[#1A1306] text-xs font-bold hover:brightness-105 transition cursor-pointer whitespace-nowrap shrink-0"
      >
        <Download className="w-3.5 h-3.5" />
        Install App
      </button>

      {showGuide && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4">
          <div className="w-full max-w-sm rounded-2xl bg-[#0D2B20] border border-[#C9A44C]/45 p-5 shadow-2xl space-y-4 text-left">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-2 text-[#F3D785]">
                <Smartphone className="w-5 h-5 shrink-0" />
                <h3 className="font-display text-base font-bold text-white">
                  {isIOS ? 'Install on iPhone / iPad' : 'Install on Your Phone'}
                </h3>
              </div>
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                aria-label="Close install guide"
                className="p-1 text-emerald-100/70 hover:text-white cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {isIOS ? (
              <ol className="space-y-2 text-xs text-emerald-100/85 list-decimal list-inside leading-relaxed">
                <li>
                  Open this page in <strong>Safari</strong>.
                </li>
                <li>
                  Tap the <strong>Share</strong> icon in the bottom toolbar.
                </li>
                <li>
                  Scroll down and tap <strong>Add to Home Screen</strong>.
                </li>
              </ol>
            ) : (
              <div className="space-y-3 text-xs text-emerald-100/85 leading-relaxed">
                <ol className="space-y-2 list-decimal list-inside">
                  <li>
                    Open this app URL directly in <strong>Chrome</strong> on your phone (outside any
                    preview frame).
                  </li>
                  <li>
                    Tap Chrome’s top-right <strong>⋮ menu</strong> and choose{' '}
                    <strong>Install app</strong> (or <strong>Add to Home screen</strong>).
                  </li>
                </ol>
                <div className="pt-2 border-t border-white/10 text-[11px] text-emerald-100/75">
                  Note: External APK tools like <strong className="text-[#EED27E]">pwabuilder.com</strong>{' '}
                  only work on a <strong>published public URL</strong> (not a private login-protected
                  preview link). Inside Chrome on your phone, tap{' '}
                  <strong>⋮ → Add to Home screen / Install app</strong> directly.
                </div>
              </div>
            )}

            <button
              type="button"
              onClick={() => setShowGuide(false)}
              className="w-full py-2.5 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold cursor-pointer hover:brightness-105"
            >
              Got It
            </button>
          </div>
        </div>
      )}
    </>
  );
}

export function OfflineIndicator() {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div className="fixed bottom-4 left-4 z-50 flex items-center gap-2 rounded-xl bg-[#1A1306] border border-[#EED27E]/60 px-3.5 py-2 text-xs font-semibold text-[#F3D785] shadow-lg">
      <WifiOff className="w-3.5 h-3.5 shrink-0" />
      <span>Offline Mode — Playing with cached table assets</span>
    </div>
  );
}
