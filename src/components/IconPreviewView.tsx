import {Check, Copy, ArrowRight} from 'lucide-react';
import {useEffect, useState} from 'react';
import royalShieldImg from '../assets/images/icon_royal_shield_crest_1798804789862.jpg';
import imperialMedallionImg from '../assets/images/icon_imperial_medallion_1798804788890.jpg';
import mahoganyVaultImg from '../assets/images/icon_mahogany_vault_1798804791079.jpg';
import noirEmeraldImg from '../assets/images/icon_noir_emerald_monogram_1798804791241.jpg';

type IconShape = 'squircle' | 'circle' | 'rounded' | 'square';
type PreviewBg = 'emerald' | 'wallpaper' | 'light';

interface IconOption {
  id: string;
  name: string;
  shortLabel: string;
  styleTag: string;
  palette: string;
  description: string;
  src: string;
  imgClassName?: string;
  isCurrent?: boolean;
}

const STORAGE_KEY = 'club_regale_selected_icon_id';

const ICON_OPTIONS: IconOption[] = [
  {
    id: 'royal-shield',
    name: 'Royal Shield Crest',
    shortLabel: 'Shield Crest',
    styleTag: 'Baroque Filigree',
    palette: 'Antique Gold · Emerald Velvet',
    description:
      'Sculpted heraldic shield with engraved laurel filigree framing three fanned ivory Jacks and jeweled gold crowns.',
    src: royalShieldImg,
  },
  {
    id: 'imperial-medallion',
    name: 'Imperial Medallion',
    shortLabel: 'Medallion',
    styleTag: 'Collector Coin',
    palette: '24K Gold · Forest Enamel',
    description:
      'Milled scalloped coin crest with classic J corner pips and deep burgundy-and-obsidian crowned Jack faces.',
    src: imperialMedallionImg,
  },
  {
    id: 'mahogany-vault',
    name: 'Mahogany Vault',
    shortLabel: 'Gold Vault',
    styleTag: 'Riveted Brass',
    palette: 'Brushed Brass · Gold Foil',
    description:
      'Bold octagonal parlor vault frame with riveted corners and solid gold-plate Jack cards that pop sharply at 48px.',
    src: mahoganyVaultImg,
    imgClassName: 'scale-[1.03]',
  },
  {
    id: 'noir-emerald',
    name: 'Noir Emerald Hexagon',
    shortLabel: 'Noir Hexagon',
    styleTag: 'Guilloché Luxury',
    palette: 'Obsidian · Liquid Gold',
    description:
      'Radial engine-turned sunburst behind a diamond-riveted hexagon holding one ivory hero Jack flanked by black-lacquer Jacks.',
    src: noirEmeraldImg,
    imgClassName: 'scale-[1.16]',
  },
  {
    id: 'current',
    name: 'Current Icon',
    shortLabel: 'Current',
    styleTag: 'Installed Now',
    palette: 'Flat Gold · Emerald Felt',
    description:
      'The current Android app icon shown here as your baseline for direct side-by-side comparison.',
    src: '/assets/current_android_icon.png',
    isCurrent: true,
  },
];

const SHAPE_STYLES: Record<IconShape, {label: string; radiusClass: string}> = {
  squircle: {label: 'Squircle', radiusClass: 'rounded-[23%]'},
  circle: {label: 'Circle', radiusClass: 'rounded-full'},
  rounded: {label: 'Rounded', radiusClass: 'rounded-[14%]'},
  square: {label: 'Full', radiusClass: 'rounded-none'},
};

const BG_STYLES: Record<PreviewBg, {label: string; containerClass: string; textClass: string}> = {
  emerald: {
    label: 'Dark',
    containerClass: 'bg-[#081F17]',
    textClass: 'text-emerald-100/80',
  },
  wallpaper: {
    label: 'Wallpaper',
    containerClass:
      'bg-[radial-gradient(circle_at_30%_20%,#1b4d3e_0%,#0b2119_48%,#070c11_100%)]',
    textClass: 'text-white/90',
  },
  light: {
    label: 'Light',
    containerClass: 'bg-[#ECEEEB]',
    textClass: 'text-slate-900',
  },
};

function SafeIconImage({
  option,
  className,
}: {
  option: IconOption;
  className?: string;
}) {
  const [failed, setFailed] = useState(false);
  if (failed) {
    return (
      <div
        className={`w-full h-full flex flex-col items-center justify-center bg-gradient-to-br from-[#0F5132] to-[#061812] text-[#EED27E] ${className ?? ''}`}
      >
        <span className="font-casino text-2xl font-bold leading-none">J</span>
        <span className="text-[10px] mt-1 opacity-80">{option.shortLabel}</span>
      </div>
    );
  }
  return (
    <img
      src={option.src}
      alt={`${option.name} app icon preview`}
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
      className={`w-full h-full object-cover ${option.imgClassName ?? ''} ${className ?? ''}`}
    />
  );
}

interface IconPreviewViewProps {
  onClose: () => void;
}

export function IconPreviewView({onClose}: IconPreviewViewProps) {
  const [selectedId, setSelectedId] = useState<string>(() => {
    try {
      const saved = window.localStorage.getItem(STORAGE_KEY);
      if (saved && ICON_OPTIONS.some((o) => o.id === saved)) return saved;
    } catch {
      // Ignore storage errors
    }
    return 'royal-shield';
  });
  const [shape, setShape] = useState<IconShape>('squircle');
  const [previewBg, setPreviewBg] = useState<PreviewBg>('emerald');
  const [copied, setCopied] = useState(false);

  const selected = ICON_OPTIONS.find((o) => o.id === selectedId) ?? ICON_OPTIONS[0];
  const shapeInfo = SHAPE_STYLES[shape];
  const bgInfo = BG_STYLES[previewBg];

  useEffect(() => {
    try {
      window.localStorage.setItem(STORAGE_KEY, selectedId);
    } catch {
      // Ignore storage errors
    }
  }, [selectedId]);

  const handleCopySelection = () => {
    const label = `Apply "${selected.name}" as the Club Regale app icon`;
    if (navigator.clipboard?.writeText) {
      navigator.clipboard.writeText(label).catch(() => {});
    }
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1800);
  };

  return (
    <section className="max-w-6xl mx-auto px-4 sm:px-6 py-8 sm:py-10 space-y-10">
      {/* Header Row */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 border-b border-[#C9A44C]/20 pb-6">
        <div className="space-y-1.5">
          <div className="text-xs text-[#EED27E]/80 tracking-wide">
            Club Regale · Android &amp; PWA Launcher
          </div>
          <h1
            className="font-casino text-2xl sm:text-4xl font-bold text-[#FFF7DF] tracking-tight"
            style={{textWrap: 'balance'}}
          >
            Royal App Icon Preview
          </h1>
          <p className="text-sm sm:text-base text-emerald-100/75 max-w-2xl">
            Compare four luxury three-Jack designs next to your current icon, test launcher shapes
            and sizes, then reply with your pick to update the Android APK icons.
          </p>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="inline-flex items-center justify-center gap-2 px-4 py-2 text-sm font-medium text-[#FFF7DF] border border-[#C9A44C]/40 rounded-lg hover:border-[#EED27E] hover:bg-[#0D2E23] transition-colors whitespace-nowrap shrink-0 cursor-pointer self-start sm:self-auto"
        >
          <span>Open Lobby</span>
          <ArrowRight className="w-4 h-4" />
        </button>
      </div>

      {/* Hero Spotlight Split */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-stretch">
        {/* Large Preview Canvas */}
        <div
          className={`lg:col-span-6 rounded-2xl p-6 sm:p-8 flex flex-col justify-between gap-6 border border-[#C9A44C]/25 transition-colors duration-200 ${bgInfo.containerClass}`}
        >
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="inline-flex items-center p-1 rounded-lg bg-black/35 backdrop-blur-sm">
              {(Object.keys(SHAPE_STYLES) as IconShape[]).map((k) => (
                <button
                  key={k}
                  type="button"
                  onClick={() => setShape(k)}
                  className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    shape === k
                      ? 'bg-[#EED27E] text-[#1A1204]'
                      : 'text-emerald-50/75 hover:text-white'
                  }`}
                >
                  {SHAPE_STYLES[k].label}
                </button>
              ))}
            </div>

            <div className="inline-flex items-center p-1 rounded-lg bg-black/35 backdrop-blur-sm">
              {(Object.keys(BG_STYLES) as PreviewBg[]).map((k) => (
                <button
                  key={k}
                  type="button"
                  onClick={() => setPreviewBg(k)}
                  className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap shrink-0 cursor-pointer ${
                    previewBg === k
                      ? 'bg-white text-slate-900'
                      : 'text-emerald-50/75 hover:text-white'
                  }`}
                >
                  {BG_STYLES[k].label}
                </button>
              ))}
            </div>
          </div>

          <div className="flex items-center justify-center py-4 sm:py-6">
            <div
              className={`w-56 h-56 sm:w-64 sm:h-64 overflow-hidden shadow-[0_24px_60px_rgba(0,0,0,0.55)] transition-all duration-200 ${shapeInfo.radiusClass}`}
            >
              <SafeIconImage option={selected} />
            </div>
          </div>

          <div className={`text-center text-xs tracking-wide ${bgInfo.textClass}`}>
            Club Regale · {shapeInfo.label} mask · {bgInfo.label} surface
          </div>
        </div>

        {/* Details, True-Scale Strip & Home Screen Row */}
        <div className="lg:col-span-6 flex flex-col justify-between gap-6 py-1">
          <div className="space-y-4">
            <div className="text-xs text-[#EED27E]/85">
              <span>{selected.styleTag}</span>
              <span aria-hidden="true" className="mx-2 text-[#EED27E]/40">
                ·
              </span>
              <span>{selected.palette}</span>
            </div>

            <h2 className="font-casino text-2xl sm:text-3xl font-bold text-[#FFF7DF]">
              {selected.name}
            </h2>

            <p className="text-sm sm:text-base text-emerald-100/80 leading-relaxed max-w-[60ch]">
              {selected.description}
            </p>

            <div className="pt-2 flex flex-wrap items-center gap-3">
              <button
                type="button"
                onClick={handleCopySelection}
                className="inline-flex items-center gap-2 px-5 py-2.5 text-sm font-semibold rounded-lg bg-[#EED27E] text-[#1A1204] hover:bg-[#F6DF96] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
              >
                {copied ? <Check className="w-4 h-4" /> : <Copy className="w-4 h-4" />}
                <span>{copied ? 'Choice Copied' : `Select ${selected.shortLabel}`}</span>
              </button>
              <span className="text-xs text-emerald-100/60">
                Reply with the design name to apply it to Android.
              </span>
            </div>
          </div>

          {/* True-scale readability check */}
          <div className="border-t border-[#C9A44C]/20 pt-5 space-y-3">
            <div className="text-xs text-emerald-100/65">
              Actual launcher size check (pixels)
            </div>
            <div className="flex flex-wrap items-end gap-6">
              {[96, 64, 48, 36].map((sz) => (
                <div key={sz} className="flex flex-col items-center gap-2">
                  <div
                    style={{width: `${sz}px`, height: `${sz}px`}}
                    className={`overflow-hidden shadow-[0_8px_20px_rgba(0,0,0,0.45)] ${shapeInfo.radiusClass}`}
                  >
                    <SafeIconImage option={selected} />
                  </div>
                  <span className="text-xs text-emerald-100/60 font-mono tabular-nums">
                    {sz}px
                  </span>
                </div>
              ))}
            </div>
          </div>

          {/* Simulated phone home-screen row */}
          <div className="border-t border-[#C9A44C]/20 pt-5 space-y-3">
            <div className="text-xs text-emerald-100/65">Home screen dock context</div>
            <div
              className={`rounded-xl px-5 py-4 flex items-center justify-around gap-3 transition-colors duration-200 ${bgInfo.containerClass}`}
            >
              {[
                {label: 'Mail', bg: 'from-sky-600 to-sky-800', glyph: 'M'},
                {label: 'Photos', bg: 'from-amber-500 to-orange-700', glyph: 'P'},
              ].map((tile) => (
                <div key={tile.label} className="flex flex-col items-center gap-1.5">
                  <div
                    className={`w-12 h-12 bg-gradient-to-br ${tile.bg} opacity-80 flex items-center justify-center text-white/90 text-base font-semibold shadow-md ${shapeInfo.radiusClass}`}
                  >
                    {tile.glyph}
                  </div>
                  <span className={`text-[11px] opacity-75 ${bgInfo.textClass}`}>
                    {tile.label}
                  </span>
                </div>
              ))}

              <div className="flex flex-col items-center gap-1.5">
                <div
                  className={`w-12 h-12 overflow-hidden shadow-[0_8px_18px_rgba(0,0,0,0.55)] ring-2 ring-[#EED27E]/80 ${shapeInfo.radiusClass}`}
                >
                  <SafeIconImage option={selected} />
                </div>
                <span className={`text-[11px] font-semibold ${bgInfo.textClass}`}>
                  Club Regale
                </span>
              </div>

              {[
                {label: 'Notes', bg: 'from-stone-500 to-stone-700', glyph: 'N'},
                {label: 'Clock', bg: 'from-slate-600 to-slate-900', glyph: 'C'},
              ].map((tile) => (
                <div key={tile.label} className="flex flex-col items-center gap-1.5">
                  <div
                    className={`w-12 h-12 bg-gradient-to-br ${tile.bg} opacity-80 flex items-center justify-center text-white/90 text-base font-semibold shadow-md ${shapeInfo.radiusClass}`}
                  >
                    {tile.glyph}
                  </div>
                  <span className={`text-[11px] opacity-75 ${bgInfo.textClass}`}>
                    {tile.label}
                  </span>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>

      {/* All Options Comparison Grid */}
      <div className="space-y-4 border-t border-[#C9A44C]/20 pt-8">
        <div className="flex items-baseline justify-between gap-4">
          <h2 className="font-casino text-lg sm:text-xl font-bold text-[#FFF7DF]">
            Compare All Designs
          </h2>
          <span className="text-xs text-emerald-100/60 tabular-nums">
            4 new concepts · 1 current baseline
          </span>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-4 sm:gap-5">
          {ICON_OPTIONS.map((option) => {
            const isSelected = option.id === selectedId;
            return (
              <button
                key={option.id}
                type="button"
                onClick={() => setSelectedId(option.id)}
                aria-pressed={isSelected}
                className={`group text-left rounded-xl p-3.5 transition-all duration-150 cursor-pointer border ${
                  isSelected
                    ? 'bg-[#0E3125] border-[#EED27E] shadow-[0_12px_28px_rgba(0,0,0,0.42)]'
                    : 'bg-[#081F17] border-[#C9A44C]/20 hover:border-[#C9A44C]/55'
                }`}
              >
                <div
                  className={`aspect-square w-full overflow-hidden mb-3 shadow-[0_10px_22px_rgba(0,0,0,0.45)] transition-transform duration-200 group-hover:scale-[1.03] ${shapeInfo.radiusClass}`}
                >
                  <SafeIconImage option={option} />
                </div>

                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-[#FFF7DF] truncate">
                    {option.shortLabel}
                  </span>
                  {isSelected && (
                    <Check className="w-4 h-4 text-[#EED27E] shrink-0" aria-label="Selected" />
                  )}
                </div>

                <div className="text-xs text-emerald-100/65 mt-0.5 truncate">
                  {option.isCurrent ? 'Current baseline' : option.styleTag}
                </div>
              </button>
            );
          })}
        </div>
      </div>
    </section>
  );
}
