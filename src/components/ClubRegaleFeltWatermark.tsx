interface ClubRegaleFeltWatermarkProps {
  compact?: boolean;
}

export function ClubRegaleFeltWatermark({compact = false}: ClubRegaleFeltWatermarkProps) {
  return (
    <div
      aria-hidden="true"
      className="pointer-events-none select-none absolute inset-0 flex items-center justify-center z-0 overflow-hidden"
    >
      <div className="relative flex flex-col items-center justify-center">
        <svg
          viewBox="0 0 160 160"
          className={
            compact
              ? 'w-28 h-28 text-[#F2D275]/[0.12]'
              : 'w-40 h-40 sm:w-48 sm:h-48 text-[#F2D275]/[0.12]'
          }
          fill="none"
        >
          <polygon
            points="80,8 142,44 142,116 80,152 18,116 18,44"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinejoin="round"
          />
          <polygon
            points="80,22 130,51 130,109 80,138 30,109 30,51"
            stroke="currentColor"
            strokeWidth="1.1"
            strokeOpacity="0.65"
            strokeLinejoin="round"
          />
        </svg>

        <div className="absolute inset-0 flex flex-col items-center justify-center text-center whitespace-nowrap">
          <span
            className={`font-semibold text-[#F2D275]/[0.18] tracking-[0.35em] ${
              compact ? 'text-[8px] mb-0.5' : 'text-[9px] sm:text-[10px] mb-1'
            }`}
          >
            ✦ ♛ ✦
          </span>
          <span
            className={`font-display font-extrabold uppercase text-[#F2D275]/[0.20] ${
              compact
                ? 'text-sm tracking-[0.26em]'
                : 'text-lg sm:text-2xl tracking-[0.30em]'
            }`}
          >
            Club Regale
          </span>
          <div className="mt-1 flex items-center gap-2">
            <span
              className={`h-px bg-[#F2D275]/[0.16] ${compact ? 'w-5' : 'w-8 sm:w-10'}`}
            />
            <span
              className={`text-[#F2D275]/[0.16] tracking-[0.25em] ${
                compact ? 'text-[7.5px]' : 'text-[8.5px] sm:text-[9.5px]'
              }`}
            >
              ♠ ♥ ♣ ♦
            </span>
            <span
              className={`h-px bg-[#F2D275]/[0.16] ${compact ? 'w-5' : 'w-8 sm:w-10'}`}
            />
          </div>
          {!compact && (
            <span className="mt-1 text-[7.5px] sm:text-[8px] font-medium uppercase tracking-[0.34em] text-[#F2D275]/[0.13]">
              Private Card Club
            </span>
          )}
        </div>
      </div>
    </div>
  );
}
