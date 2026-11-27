import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { Sparkles, Scissors, Expand, MessageSquare, SpellCheck2, Loader2, ChevronDown, Check } from "lucide-react";
import type { AIInstruction, AIToolbarPosition } from "@/features/editor/hooks/useAIToolbar";

interface Props {
  visible: boolean;
  position: AIToolbarPosition;
  isLoading: boolean;
  activeInstruction: AIInstruction | null;
  availableActions: AIInstruction[];
  onAction: (instruction: AIInstruction) => void;
  onClose: () => void;
}

const ACTION_CONFIG: { key: AIInstruction; label: string; icon: React.ReactNode }[] = [
  { key: "improve", label: "Improve", icon: <Sparkles size={14} /> },
  { key: "shorten", label: "Shorten", icon: <Scissors size={14} /> },
  { key: "expand", label: "Expand", icon: <Expand size={14} /> },
  { key: "grammar", label: "Fix grammar", icon: <SpellCheck2 size={14} /> },
];

const TONE_OPTIONS: { key: AIInstruction; label: string; hint: string }[] = [
  { key: "tone:formal", label: "Formal", hint: "Precise, no slang" },
  { key: "tone:casual", label: "Casual", hint: "Friendly and relaxed" },
  { key: "tone:professional", label: "Professional", hint: "Clear and confident" },
];

/** Gap between the selection and the bottom of the toolbar. */
const TOOLBAR_GAP = 8;
/** Room the tone menu needs above the toolbar; with less, it opens below instead. */
const TONE_MENU_HEIGHT = 150;

/**
 * Dark floating toolbar shown above a text selection (TipTap content and plain fields).
 * It is position: fixed with no overflow on its row, so the tone menu is never clipped:
 * the menu is a sibling of the row and flips below the toolbar near the top of the window.
 */
export function AIFloatingToolbar({
  visible,
  position,
  isLoading,
  activeInstruction,
  availableActions,
  onAction,
  onClose,
}: Props) {
  const [toneOpen, setToneOpen] = useState(false);
  const [mounted, setMounted] = useState(false);
  const [toneLeft, setToneLeft] = useState(0);
  const [toneBelow, setToneBelow] = useState(false);

  const ref = useRef<HTMLDivElement>(null);
  const toneBtnRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const id = requestAnimationFrame(() => {
      setMounted(visible);
      if (!visible) setToneOpen(false);
    });
    return () => cancelAnimationFrame(id);
  }, [visible]);

  // Close on a click outside the toolbar and outside the AI result panel (separate DOM trees)
  useEffect(() => {
    if (!visible) return;
    // The path is read from the event, not the live DOM: clicking a tone item or a button whose icon
    // turns into a spinner removes the clicked node before this runs, and contains() would then call
    // it an outside click and wipe the selection the rewrite needs.
    const handler = (e: MouseEvent) => {
      const path = e.composedPath();
      const inside = path.some(
        (n) => n === ref.current || (n instanceof HTMLElement && n.hasAttribute("data-ai-result-panel")),
      );
      if (!inside) onClose();
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      if (toneOpen) setToneOpen(false);
      else onClose();
    };
    // capture phase: runs before React handles the click, while the clicked nodes are still in place
    document.addEventListener("mousedown", handler, true);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", handler, true);
      document.removeEventListener("keydown", onKey);
    };
  }, [visible, onClose, toneOpen]);

  // Keep the toolbar inside the window when the selection is near an edge. Done on the DOM node
  // (margin-left) rather than in state, so measuring does not cause another render.
  useLayoutEffect(() => {
    const el = ref.current;
    if (!visible || !el) return;
    el.style.marginLeft = "0px";
    const rect = el.getBoundingClientRect();
    const margin = 8;
    let shift = 0;
    if (rect.left < margin) shift = margin - rect.left;
    else if (rect.right > window.innerWidth - margin) shift = window.innerWidth - margin - rect.right;
    el.style.marginLeft = `${shift}px`;
  }, [visible, position.x, position.y, mounted]);

  /** Opens the tone menu next to its button, flipping below the toolbar when there is no room above. */
  const toggleTone = () => {
    if (toneOpen) {
      setToneOpen(false);
      return;
    }
    const btn = toneBtnRef.current?.getBoundingClientRect();
    const box = ref.current?.getBoundingClientRect();
    if (btn && box) {
      setToneLeft(btn.left - box.left + btn.width / 2);
      setToneBelow(box.top < TONE_MENU_HEIGHT + 8);
    }
    setToneOpen(true);
  };

  if (!visible) return null;

  const hasTone = availableActions.some((a) => a.startsWith("tone:"));
  const visibleActions = ACTION_CONFIG.filter((a) => availableActions.includes(a.key));
  const toneActive = !!activeInstruction?.startsWith("tone:");

  const actionClass = (active: boolean, dimmed: boolean) =>
    `flex h-8 shrink-0 items-center gap-1.5 rounded-full px-2.5 text-[13px] font-medium transition-colors ${
      active ? "bg-brand text-brand-foreground" : "text-white/80 hover:bg-white/10 hover:text-white"
    } ${dimmed ? "cursor-not-allowed opacity-40" : ""}`;

  return (
    <div
      ref={ref}
      role="toolbar"
      aria-label="AI writing tools"
      className="fixed z-[9999] w-max max-w-[94vw] transition-[opacity,transform] duration-150 ease-out"
      style={{
        // the bottom edge sits just above the selection, however many rows the toolbar wraps to
        top: position.y + 12 - TOOLBAR_GAP,
        left: position.x,
        transform: `translate(-50%, -100%) scale(${mounted ? 1 : 0.92})`,
        transformOrigin: "bottom center",
        opacity: mounted ? 1 : 0,
      }}
    >
      <div className="flex flex-wrap items-center justify-center gap-0.5 rounded-[22px] border border-white/10 bg-[#191919] p-1 shadow-[0_8px_28px_rgb(0_0_0/0.30)]">
        <span className="mr-0.5 flex h-8 shrink-0 items-center gap-1.5 rounded-full px-2.5 text-[12px] font-semibold text-[#3fb37a]">
          <Sparkles size={14} />
          AI
        </span>
        <span className="mx-0.5 h-5 w-px shrink-0 bg-white/15" aria-hidden="true" />

        {visibleActions.map((action) => {
          const isActive = activeInstruction === action.key;
          const dimmed = isLoading && !isActive;
          return (
            <button
              key={action.key}
              type="button"
              onMouseDown={(e) => {
                e.preventDefault(); // keep the selection
                if (!isLoading) onAction(action.key);
              }}
              disabled={dimmed}
              className={actionClass(isActive, dimmed)}
            >
              {isLoading && isActive ? <Loader2 size={14} className="animate-spin" /> : action.icon}
              {action.label}
            </button>
          );
        })}

        {hasTone && (
          <button
            ref={toneBtnRef}
            type="button"
            aria-haspopup="menu"
            aria-expanded={toneOpen}
            onMouseDown={(e) => {
              e.preventDefault();
              if (!isLoading) toggleTone();
            }}
            disabled={isLoading && !toneActive}
            className={actionClass(toneActive || toneOpen, isLoading && !toneActive)}
          >
            {isLoading && toneActive ? <Loader2 size={14} className="animate-spin" /> : <MessageSquare size={14} />}
            Tone
            <ChevronDown size={13} className={`transition-transform ${toneOpen !== toneBelow ? "rotate-180" : ""}`} />
          </button>
        )}
      </div>

      {hasTone && toneOpen && !isLoading && (
        <div
          role="menu"
          aria-label="Change tone"
          className={`absolute w-56 -translate-x-1/2 rounded-xl border border-white/10 bg-[#191919] p-1 shadow-[0_12px_32px_rgb(0_0_0/0.35)] ${
            toneBelow ? "top-full mt-2" : "bottom-full mb-2"
          }`}
          style={{ left: toneLeft }}
        >
          {TONE_OPTIONS.filter((t) => availableActions.includes(t.key)).map((tone) => {
            const current = activeInstruction === tone.key;
            return (
              <button
                key={tone.key}
                type="button"
                role="menuitem"
                onMouseDown={(e) => {
                  e.preventDefault();
                  setToneOpen(false);
                  onAction(tone.key);
                }}
                className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-left transition-colors hover:bg-white/10"
              >
                <span className="flex min-w-0 flex-1 flex-col">
                  <span className="text-[13px] font-medium text-white">{tone.label}</span>
                  <span className="text-[11px] text-white/55">{tone.hint}</span>
                </span>
                {current && <Check size={14} className="shrink-0 text-[#3fb37a]" />}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}
