import { useEffect, useId, useRef, useState } from "react";
import { Hash, Loader2, Plus, X } from "lucide-react";
import tagApi from "@/features/blog/api/tagApi";
import type { TagSuggestion } from "@/features/blog/types/blog.types";
import { MAX_TAGS, isValidTag, normalizeTag } from "@/features/blog/utils/tagName";

interface Props {
  value: string[];
  onChange: (tags: string[]) => void;
}

type Option = { kind: "suggestion"; item: TagSuggestion } | { kind: "create"; tag: string };

const SUGGEST_DELAY = 180;

/**
 * Tag field for the editor: chips plus a combobox that suggests existing tags while typing
 * (popular ones when empty) and lets the writer add a new one. Tags are kept in their stored,
 * normalized form ("Spring Boot" → "spring-boot"), so what the writer sees is what is saved.
 */
export function TagInput({ value, onChange }: Props) {
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const [results, setResults] = useState<{ q: string; items: TagSuggestion[] } | null>(null);
  const [highlighted, setHighlighted] = useState(0);
  const cache = useRef(new Map<string, TagSuggestion[]>());
  const inputRef = useRef<HTMLInputElement>(null);
  const listId = useId();

  const q = normalizeTag(query);
  const full = value.length >= MAX_TAGS;

  // Debounced suggestions for the current query; answers are cached per query.
  useEffect(() => {
    if (!open || full) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      const hit = cache.current.get(q);
      if (hit) {
        setResults({ q, items: hit });
        return;
      }
      tagApi
        .suggest(q, 8, controller.signal)
        .then(({ data }) => {
          cache.current.set(q, data.result);
          setResults({ q, items: data.result });
        })
        .catch(() => {
          /* aborted or offline: the writer can still add the typed tag */
        });
    }, cache.current.has(q) ? 0 : SUGGEST_DELAY);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [q, open, full]);

  const loading = open && !full && results?.q !== q;
  const suggestions = (results?.q === q ? results.items : []).filter((s) => !value.includes(s.tag));
  const exact = suggestions.some((s) => s.tag === q);
  const options: Option[] = [
    ...suggestions.map((item) => ({ kind: "suggestion", item }) as const),
    ...(isValidTag(q) && !exact && !value.includes(q) ? [{ kind: "create", tag: q } as const] : []),
  ];
  const active = Math.min(highlighted, Math.max(options.length - 1, 0));
  const showList = open && !full && (options.length > 0 || loading);

  /** Adds the usable, new ones among `raws`, up to the limit. */
  const addMany = (raws: string[]) => {
    const next = [...value];
    for (const raw of raws) {
      const tag = normalizeTag(raw);
      if (isValidTag(tag) && !next.includes(tag) && next.length < MAX_TAGS) next.push(tag);
    }
    if (next.length !== value.length) onChange(next);
  };

  const add = (raw: string) => {
    addMany([raw]);
    setQuery("");
    setHighlighted(0);
  };

  const remove = (tag: string) => {
    onChange(value.filter((t) => t !== tag));
    inputRef.current?.focus();
  };

  const choose = (option: Option) => add(option.kind === "create" ? option.tag : option.item.tag);

  const onKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === "ArrowDown" || e.key === "ArrowUp") {
      e.preventDefault();
      setOpen(true);
      if (!options.length) return;
      const step = e.key === "ArrowDown" ? 1 : -1;
      setHighlighted((active + step + options.length) % options.length);
    } else if (e.key === "Enter") {
      e.preventDefault(); // never submits a form from here
      if (showList && options[active]) choose(options[active]);
      else add(query);
    } else if (e.key === "Tab" && isValidTag(q) && open) {
      e.preventDefault();
      add(query);
    } else if (e.key === "Backspace" && !query && value.length) {
      onChange(value.slice(0, -1));
    } else if (e.key === "Escape" && open) {
      e.stopPropagation();
      setOpen(false);
    }
  };

  return (
    <div className="flex flex-col gap-1.5">
      <div className="relative">
        <div
          className="flex min-h-11 flex-wrap items-center gap-1.5 rounded-lg border border-border bg-background px-2 py-1.5 transition-colors focus-within:border-foreground/40"
          onMouseDown={(e) => {
            // clicking the empty part of the box focuses the input
            if (e.target === e.currentTarget) {
              e.preventDefault();
              inputRef.current?.focus();
            }
          }}
        >
          {value.map((tag) => (
            <span key={tag} className="chip py-1 pl-2.5 pr-1 text-[13px]">
              <Hash size={12} className="text-subtle-foreground" aria-hidden="true" />
              {tag}
              <button
                type="button"
                onClick={() => remove(tag)}
                aria-label={`Remove tag ${tag}`}
                className="flex size-5 items-center justify-center rounded-full text-muted-foreground hover:bg-surface-strong hover:text-foreground"
              >
                <X size={12} />
              </button>
            </span>
          ))}
          {!full && (
            <input
              ref={inputRef}
              role="combobox"
              aria-label="Add a tag"
              aria-expanded={showList}
              aria-controls={listId}
              aria-autocomplete="list"
              aria-activedescendant={showList && options[active] ? `${listId}-${active}` : undefined}
              value={query}
              maxLength={60}
              placeholder={value.length ? "Add another tag…" : "Add up to 5 tags, e.g. react, spring-boot…"}
              onChange={(e) => {
                const text = e.target.value;
                setHighlighted(0);
                setOpen(true);
                // a comma ends a tag, also when several are pasted at once ("react, vue")
                if (text.includes(",")) {
                  const parts = text.split(",");
                  addMany(parts.slice(0, -1));
                  setQuery(parts[parts.length - 1]);
                } else {
                  setQuery(text);
                }
              }}
              onFocus={() => setOpen(true)}
              onBlur={() => setOpen(false)}
              onKeyDown={onKeyDown}
              className="h-8 min-w-[12rem] flex-1 bg-transparent px-1.5 text-sm outline-none placeholder:text-subtle-foreground focus-visible:outline-none"
            />
          )}
        </div>

        {showList && (
          <ul
            id={listId}
            role="listbox"
            aria-label="Tag suggestions"
            className="absolute inset-x-0 top-full z-30 mt-1.5 max-h-72 overflow-y-auto rounded-xl border border-border bg-popover p-1 text-popover-foreground shadow-[0_12px_32px_rgb(0_0_0/0.12)]"
          >
            {!q && suggestions.length > 0 && (
              <li role="presentation" className="eyebrow px-3 pb-1 pt-2">
                Popular tags
              </li>
            )}
            {options.map((option, i) => (
              <li
                key={option.kind === "create" ? `create:${option.tag}` : option.item.tag}
                id={`${listId}-${i}`}
                role="option"
                aria-selected={i === active}
                // mousedown, not click: the input must not blur (and close the list) first
                onMouseDown={(e) => {
                  e.preventDefault();
                  choose(option);
                }}
                onMouseEnter={() => setHighlighted(i)}
                className={`flex cursor-pointer items-center gap-3 rounded-lg px-3 py-2 text-sm ${
                  i === active ? "bg-surface" : ""
                }`}
              >
                {option.kind === "create" ? (
                  <>
                    <Plus size={14} className="shrink-0 text-brand" aria-hidden="true" />
                    <span className="min-w-0 flex-1 truncate">
                      Create tag <span className="font-medium">{option.tag}</span>
                    </span>
                    {option.tag !== query.trim() && (
                      <span className="shrink-0 text-xs text-subtle-foreground">saved as “{option.tag}”</span>
                    )}
                  </>
                ) : (
                  <>
                    <Hash size={14} className="shrink-0 text-subtle-foreground" aria-hidden="true" />
                    <span className="min-w-0 flex-1 truncate">
                      <Highlight text={option.item.tag} match={q} />
                    </span>
                    {option.item.groupName && (
                      <span className="hidden shrink-0 text-xs text-subtle-foreground sm:inline">
                        {option.item.groupName}
                      </span>
                    )}
                    <span className="w-20 shrink-0 text-right text-xs tabular-nums text-muted-foreground">
                      {option.item.postCount > 0
                        ? `${option.item.postCount} ${option.item.postCount === 1 ? "story" : "stories"}`
                        : "new"}
                    </span>
                  </>
                )}
              </li>
            ))}
            {loading && options.length === 0 && (
              <li role="presentation" className="flex items-center gap-2 px-3 py-2 text-sm text-muted-foreground">
                <Loader2 size={14} className="animate-spin" /> Looking for tags…
              </li>
            )}
          </ul>
        )}
      </div>
      <p className="text-xs text-subtle-foreground">
        {full
          ? `Up to ${MAX_TAGS} tags. Remove one to add another.`
          : "Press Enter or comma to add. Tags are saved in lowercase with hyphens."}
      </p>
    </div>
  );
}

/** Bold part of a suggestion that matches what was typed. */
function Highlight({ text, match }: { text: string; match: string }) {
  const at = match ? text.indexOf(match) : -1;
  if (at < 0) return <>{text}</>;
  return (
    <>
      {text.slice(0, at)}
      <span className="font-semibold">{text.slice(at, at + match.length)}</span>
      {text.slice(at + match.length)}
    </>
  );
}
