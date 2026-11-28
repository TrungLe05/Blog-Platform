import { Search, ChevronLeft, ChevronRight, TrendingUp } from "lucide-react";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
import BlogCard from "@/features/blog/components/BlogCard";
import { Select } from "@/shared/components/ui/select";
import { useExplore } from "@/features/blog/hooks/useExplore";
import { useSeo } from "@/shared/lib/seo";

export default function ExplorePage() {
  useSeo({ title: "Explore stories", path: "/explore", description: "Browse technical stories on Codequill by topic: backend, frontend, DevOps, AI and more, written by developers." });
  const {
    search,
    setSearch,
    activeTag,
    setActiveTag,
    activeGroup,
    activeSort,
    setActiveSort,
    groups,
    filteredTagsByGroup,
    filteredAndSorted,
    paginated,
    totalPages,
    page,
    setPage,
    loading,
    groupTrending,
    SORTS,
    handleGroupClick,
    handleTagClick,
  } = useExplore();

  if (loading) return <LoadingSpinner />;

  return (
    <main className="flex-1">
      <section className="flex flex-col items-center gap-6 px-6 pb-8 pt-14 text-center">
        <h1 className="font-serif text-[clamp(34px,5vw,44px)] font-bold tracking-tight">Explore topics</h1>
        <label className="flex h-13 w-full max-w-[620px] items-center gap-2.5 rounded-full bg-surface px-5 text-muted-foreground">
          <Search size={18} aria-hidden="true" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search stories by title or summary"
            aria-label="Search stories"
            className="min-w-0 flex-1 bg-transparent text-base text-foreground outline-none placeholder:text-muted-foreground focus-visible:outline-none"
          />
        </label>

        <div className="flex max-w-[900px] flex-wrap justify-center gap-2" role="group" aria-label="Topic groups">
          {groups.map((group) => (
            <button
              key={group}
              type="button"
              onClick={() => handleGroupClick(group)}
              aria-pressed={activeGroup === group}
              className={`chip text-sm ${activeGroup === group ? "chip-active" : ""}`}
            >
              {group}
            </button>
          ))}
        </div>

        {activeGroup !== "All" && filteredTagsByGroup.length > 0 && (
          <div className="flex max-w-[900px] flex-wrap justify-center gap-2" role="group" aria-label={`Tags in ${activeGroup}`}>
            <button
              type="button"
              onClick={() => setActiveTag("All")}
              aria-pressed={activeTag === "All"}
              className={`rounded-full border px-3 py-1.5 text-[13px] transition-colors ${
                activeTag === "All" ? "border-foreground" : "border-border text-muted-foreground hover:text-foreground"
              }`}
            >
              All in {activeGroup}
            </button>
            {filteredTagsByGroup.map((t) => (
              <button
                key={t.tag}
                type="button"
                onClick={() => handleTagClick(t.tag)}
                aria-pressed={activeTag === t.tag}
                className={`rounded-full border px-3 py-1.5 text-[13px] transition-colors ${
                  activeTag === t.tag ? "border-foreground" : "border-border text-muted-foreground hover:text-foreground"
                }`}
              >
                {t.tag}
              </button>
            ))}
          </div>
        )}

        {groupTrending.length > 0 && (
          <p className="flex flex-wrap items-center justify-center gap-x-3 gap-y-1 text-sm text-muted-foreground">
            <span className="flex items-center gap-1.5">
              <TrendingUp size={15} aria-hidden="true" /> Trending
            </span>
            {groupTrending.map((t) => (
              <button
                key={t.tag}
                type="button"
                onClick={() => handleGroupClick(t.tag)}
                className="text-foreground hover:underline"
              >
                {t.tag} <span className="text-muted-foreground">({t.count})</span>
              </button>
            ))}
          </p>
        )}
      </section>

      <div className="mx-auto flex max-w-[1192px] flex-col gap-7 px-6 pb-20">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-border pb-4">
          <span className="text-sm text-muted-foreground">
            {filteredAndSorted.length} {filteredAndSorted.length === 1 ? "story" : "stories"}
          </span>
          <div className="flex items-center gap-2 text-sm text-muted-foreground">
            Sort by
            <Select
              size="sm"
              aria-label="Sort by"
              value={activeSort}
              options={SORTS.map((sort) => ({ value: sort, label: sort }))}
              onValueChange={setActiveSort}
              className="h-9 w-auto min-w-[140px] border-border"
            />
          </div>
        </div>

        {paginated.length > 0 ? (
          <>
            <div className="grid grid-cols-[repeat(auto-fill,minmax(280px,1fr))] gap-x-8 gap-y-10">
              {paginated.map((blog) => (
                <BlogCard key={blog.blogId} blog={blog} onTagClick={handleTagClick} />
              ))}
            </div>

            {totalPages > 1 && (
              <nav aria-label="Pagination" className="mt-4 flex flex-wrap items-center justify-center gap-1.5">
                <button
                  type="button"
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                  disabled={page === 1}
                  aria-label="Previous page"
                  className="icon-btn disabled:opacity-40"
                >
                  <ChevronLeft size={18} />
                </button>
                {Array.from({ length: totalPages }, (_, i) => i + 1).map((p) => (
                  <button
                    key={p}
                    type="button"
                    onClick={() => setPage(p)}
                    aria-current={page === p ? "page" : undefined}
                    className={`flex size-10 items-center justify-center rounded-full text-sm transition-colors ${
                      page === p ? "bg-foreground text-background" : "hover:bg-surface"
                    }`}
                  >
                    {p}
                  </button>
                ))}
                <button
                  type="button"
                  onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  disabled={page === totalPages}
                  aria-label="Next page"
                  className="icon-btn disabled:opacity-40"
                >
                  <ChevronRight size={18} />
                </button>
              </nav>
            )}
          </>
        ) : (
          <div className="flex flex-col items-center gap-2 py-20 text-center">
            <p className="font-serif text-xl font-bold">No stories found</p>
            <p className="text-muted-foreground">Try a different search or topic.</p>
          </div>
        )}
      </div>
    </main>
  );
}
