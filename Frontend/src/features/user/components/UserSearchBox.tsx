import { useUserSearch } from "@/features/user/hooks/useUserSearch";
import { User } from "@/features/user/types/user.types";
import { Loader2, Search, UserRound, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import Avatar from "@/shared/components/common/Avatar";

interface Props {
  /** Gọi khi user chọn kết quả hoặc nhấn Escape (chỉ cần ở mobile menu) */
  onClose?: () => void;
}

function UserRow({ user, onClick }: { user: User; onClick: () => void }) {
  return (
    <button
      type="button"
      onMouseDown={(e) => e.preventDefault()} // giữ focus input khi click kết quả
      onClick={onClick}
      className="flex w-full items-center gap-3 px-4 py-2.5 text-left transition-colors hover:bg-surface"
    >
      <Avatar src={user.avatarUrl} name={user.fullName} className="size-9" />
      <div className="flex-1 min-w-0">
        <p className="truncate text-sm font-medium leading-tight">
          {user.fullName}
        </p>
        <p className="mt-0.5 truncate text-xs leading-tight text-muted-foreground">
          {user.email}
        </p>
      </div>
      {user.following && (
        <span className="shrink-0 rounded-full bg-brand-soft px-2 py-0.5 text-[11px] font-medium text-brand">
          Following
        </span>
      )}
    </button>
  );
}

export default function UserSearchBox({ onClose }: Props) {
  const navigate = useNavigate();
  const inputRef = useRef<HTMLInputElement>(null);
  const wrapperRef = useRef<HTMLDivElement>(null);
  const [isFocused, setFocused] = useState(false);

  const {
    keyword,
    setKeyword,
    results,
    isLoading,
    pagination,
    loadMore,
    clear,
  } = useUserSearch();

  // Đóng dropdown khi click ra ngoài
  useEffect(() => {
    function handle(e: MouseEvent) {
      if (
        wrapperRef.current &&
        !wrapperRef.current.contains(e.target as Node)
      ) {
        setFocused(false);
      }
    }
    document.addEventListener("mousedown", handle);
    return () => document.removeEventListener("mousedown", handle);
  }, []);

  // Escape đóng và clear
  useEffect(() => {
    function handle(e: KeyboardEvent) {
      if (e.key === "Escape") {
        clear();
        setFocused(false);
        onClose?.();
      }
    }
    document.addEventListener("keydown", handle);
    return () => document.removeEventListener("keydown", handle);
  }, [clear, onClose]);

  const handleSelect = (userId: string) => {
    navigate(`/user/${userId}`);
    clear();
    setFocused(false);
    onClose?.();
  };

  const showDropdown = isFocused && keyword.trim().length > 0;
  const hasResults = results.length > 0;

  return (
    <div ref={wrapperRef} className="relative w-full">
      {/* ── Input wrapper ──────────────────────────────── */}
      <div
        className={`flex h-10 items-center gap-2 rounded-full bg-surface px-4 transition-shadow ${
          isFocused ? "ring-1 ring-border" : ""
        }`}
      >
        {/* Icon search / spinner — nằm trong input bên trái */}
        {isLoading ? (
          <Loader2 size={16} className="shrink-0 animate-spin text-muted-foreground" />
        ) : (
          <Search size={16} className="shrink-0 text-muted-foreground" />
        )}

        {/* Input */}
        <input
          ref={inputRef}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onFocus={() => setFocused(true)}
          placeholder="Search people"
          aria-label="Search people"
          className="min-w-0 flex-1 border-none bg-transparent text-sm outline-none placeholder:text-muted-foreground focus-visible:outline-none"
        />

        {/* Clear button — chỉ hiện khi có keyword */}
        {keyword && (
          <button
            type="button"
            onMouseDown={(e) => e.preventDefault()}
            onClick={() => {
              clear();
              inputRef.current?.focus();
            }}
            className="flex size-5 shrink-0 items-center justify-center rounded-full text-muted-foreground transition-colors hover:bg-surface-strong hover:text-foreground"
            aria-label="Clear search"
          >
            <X size={12} />
          </button>
        )}
      </div>

      {/* ── Dropdown ───────────────────────────────────── */}
      {showDropdown && (
        <div
          className="absolute left-0 top-full z-50 mt-2 w-[min(22.5rem,calc(100vw-2rem))] overflow-hidden rounded-xl border border-border bg-popover shadow-[0_8px_30px_rgb(0_0_0/0.10)]"
        >
          {/* Không có kết quả */}
          {!isLoading && !hasResults && (
            <div className="flex flex-col items-center gap-2 py-10">
              <UserRound size={26} strokeWidth={1.5} className="text-muted-foreground" />
              <p className="text-sm font-medium">No people found</p>
              <p className="text-xs text-muted-foreground">
                Try a different name or email
              </p>
            </div>
          )}

          {/* Kết quả */}
          {hasResults && (
            <>
              {/* Header tóm tắt */}
              <div className="border-b border-border px-4 py-2">
                <p className="eyebrow">
                  {pagination?.totalElements ?? results.length} result
                  {(pagination?.totalElements ?? results.length) !== 1
                    ? "s"
                    : ""}
                </p>
              </div>

              <div className="py-1">
                {results.map((user) => (
                  <UserRow
                    key={user.id}
                    user={user}
                    onClick={() => handleSelect(user.id)}
                  />
                ))}
              </div>

              {/* Load more */}
              {pagination?.hasNext && (
                <div className="border-t border-border">
                  <button
                    type="button"
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={loadMore}
                    disabled={isLoading}
                    className="w-full py-2.5 text-sm text-brand transition-colors hover:bg-surface disabled:opacity-40"
                  >
                    {isLoading ? (
                      <span className="flex items-center justify-center gap-1.5">
                        <Loader2 size={11} className="animate-spin" /> Loading…
                      </span>
                    ) : (
                      "Show more results"
                    )}
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
}
