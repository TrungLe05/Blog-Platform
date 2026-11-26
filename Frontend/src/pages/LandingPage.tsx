import { Link, useNavigate } from "react-router-dom";
import { useEffect, useMemo, useState } from "react";
import { toast } from "sonner";
import blogApi from "@/features/blog/api/blogApi";
import tagApi from "@/features/blog/api/tagApi";
import BlogListItem from "@/features/blog/components/BlogListItem";
import BlogCardMini from "@/features/blog/components/BlogCardMini";
import useAuthStore from "@/features/auth/stores/authStore";
import { extractApiError } from "@/shared/api/apiError";
import { BlogResponse, TagStatsResponse } from "@/features/blog/types/blog.types";

const ALL = "For you";

/** "dd/MM/yyyy" → sortable number */
function dateKey(value?: string) {
  const m = value?.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})/);
  return m ? Number(`${m[3]}${m[2].padStart(2, "0")}${m[1].padStart(2, "0")}`) : 0;
}

function FeedSkeleton() {
  return (
    <div aria-hidden="true">
      {Array.from({ length: 4 }).map((_, i) => (
        <div key={i} className="flex gap-8 border-b border-border py-7">
          <div className="flex flex-1 flex-col gap-3">
            <div className="h-4 w-32 rounded bg-surface" />
            <div className="h-6 w-4/5 rounded bg-surface" />
            <div className="h-4 w-3/5 rounded bg-surface" />
          </div>
          <div className="h-[100px] w-[150px] rounded bg-surface" />
        </div>
      ))}
    </div>
  );
}

function LandingPage() {
  const navigate = useNavigate();
  const accessToken = useAuthStore((s) => s.accessToken);
  const [mostRead, setMostRead] = useState<BlogResponse[]>([]);
  const [feed, setFeed] = useState<BlogResponse[]>([]);
  const [tags, setTags] = useState<TagStatsResponse[]>([]);
  const [activeTab, setActiveTab] = useState(ALL);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    const fetchAll = async () => {
      setLoading(true);
      try {
        // Only /blogs/4-viewest is public; the full feed and tag stats need a session.
        const viewest = blogApi.get4BlogViewest();
        const [mostReadRes, feedRes, tagRes] = await Promise.all([
          viewest,
          accessToken ? blogApi.getAllBlog() : Promise.resolve(null),
          accessToken ? tagApi.getTopTagsByViews(8) : Promise.resolve(null),
        ]);
        if (cancelled) return;
        setMostRead(mostReadRes.data.result ?? []);
        setFeed((feedRes?.data.result ?? []).filter(Boolean));
        setTags(tagRes?.data.result ?? []);
      } catch (e) {
        if (!cancelled) toast.error(extractApiError(e));
      } finally {
        if (!cancelled) setLoading(false);
      }
    };
    fetchAll();
    return () => {
      cancelled = true;
    };
  }, [accessToken]);

  const visibleFeed = useMemo(() => {
    const list = activeTab === ALL ? feed : feed.filter((b) => b.tags?.includes(activeTab));
    return [...list].sort((a, b) => dateKey(b.createdAt) - dateKey(a.createdAt));
  }, [feed, activeTab]);

  const tabs = [ALL, ...tags.slice(0, 6).map((t) => t.tag)];
  const goToTag = (tag: string) => navigate("/explore", { state: { selectedTag: tag } });

  return (
    <main className="flex-1">
      {!accessToken && (
        <section className="border-b border-border">
          <div className="mx-auto flex max-w-[1336px] flex-col gap-6 px-6 py-16 sm:py-24">
            <h1 className="max-w-3xl font-serif text-[clamp(40px,7vw,76px)] font-bold leading-[1.05] tracking-tight">
              Technical writing, with an editor that helps.
            </h1>
            <p className="max-w-xl text-lg leading-relaxed text-muted-foreground sm:text-xl">
              Write about what you build, ask the AI to tighten a paragraph or review your draft, and talk with the
              writers you follow.
            </p>
            <div className="flex flex-wrap gap-3">
              <Link to="/register" className="btn btn-primary btn-lg">
                Start writing
              </Link>
              <Link to="/login" className="btn btn-outline btn-lg">
                Sign in
              </Link>
            </div>
          </div>
        </section>
      )}

      <div className="mx-auto flex max-w-[1336px] flex-wrap justify-center gap-x-18 px-6">
        <section className="min-w-0 max-w-[728px] flex-[999_1_560px] pb-16 pt-7">
          {accessToken ? (
            <>
              <nav aria-label="Feed" className="tabs">
                {tabs.map((tab) => (
                  <button
                    key={tab}
                    type="button"
                    className="tab"
                    aria-selected={activeTab === tab}
                    onClick={() => setActiveTab(tab)}
                  >
                    {tab}
                  </button>
                ))}
              </nav>
              {loading ? (
                <FeedSkeleton />
              ) : visibleFeed.length === 0 ? (
                <div className="flex flex-col items-start gap-3 py-16">
                  <p className="font-serif text-xl font-bold">Nothing here yet</p>
                  <p className="text-muted-foreground">Be the first to write about this.</p>
                  <Link to="/dashboard" className="btn btn-primary mt-2">
                    Write a story
                  </Link>
                </div>
              ) : (
                visibleFeed.map((blog) => <BlogListItem key={blog.blogId} blog={blog} onTagClick={goToTag} />)
              )}
            </>
          ) : (
            <>
              <h2 className="border-b border-border pb-4 text-base font-semibold">Most read this week</h2>
              {loading ? <FeedSkeleton /> : mostRead.map((blog) => <BlogListItem key={blog.blogId} blog={blog} />)}
              <div className="pt-8">
                <Link to="/register" className="text-sm font-medium text-brand hover:underline">
                  Create a free account to see every story
                </Link>
              </div>
            </>
          )}
        </section>

        {accessToken && (
          <aside className="hidden max-w-[340px] min-w-0 flex-[1_1_300px] flex-col gap-10 border-l border-border pb-16 pl-10 pt-10 lg:flex">
            {mostRead.length > 0 && (
              <section className="flex flex-col gap-5">
                <h3 className="text-[15px] font-semibold">Most read this week</h3>
                {mostRead.map((blog, i) => (
                  <BlogCardMini key={blog.blogId} blog={blog} rank={i + 1} />
                ))}
              </section>
            )}
            {tags.length > 0 && (
              <section className="flex flex-col gap-4">
                <h3 className="text-[15px] font-semibold">Recommended topics</h3>
                <div className="flex flex-wrap gap-2">
                  {tags.map((t) => (
                    <button key={t.tag} type="button" className="chip text-sm" onClick={() => goToTag(t.tag)}>
                      {t.tag}
                    </button>
                  ))}
                </div>
                <Link to="/explore" className="text-sm text-brand hover:underline">
                  See more topics
                </Link>
              </section>
            )}
          </aside>
        )}
      </div>
    </main>
  );
}

export default LandingPage;
