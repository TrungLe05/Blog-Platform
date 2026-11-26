import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "sonner";
import blogApi from "@/features/blog/api/blogApi";
import followApi from "@/features/user/api/followApi";
import useWebSocketStore from "@/shared/realtime/websocketStore";
import Avatar from "@/shared/components/common/Avatar";
import { extractApiError } from "@/shared/api/apiError";
import { BlogResponse } from "@/features/blog/types/blog.types";
import { formatBlogDate, formatCount } from "@/features/blog/utils/blogFormat";

type Metric = "views" | "likes";

const ACTIVITY_TEXT: Record<string, string> = {
  FOLLOW: "started following you",
  CHAT_UNLOCKED: "followed you back. You can now message each other.",
  NEW_MESSAGE: "sent you a message",
};

/**
 * Author stats computed from the author's own published stories and followers.
 * The API has no time series yet, so the chart compares stories instead of days.
 */
export default function StatsView() {
  const [posts, setPosts] = useState<BlogResponse[]>([]);
  const [followers, setFollowers] = useState(0);
  const [loading, setLoading] = useState(true);
  const [metric, setMetric] = useState<Metric>("views");
  const notifications = useWebSocketStore((s) => s.notifications);

  useEffect(() => {
    let cancelled = false;
    Promise.all([blogApi.getAllBlogPublishByAuthor(), followApi.getFollowers()])
      .then(([postRes, followerRes]) => {
        if (cancelled) return;
        setPosts((postRes.data.result ?? []).filter(Boolean));
        setFollowers(followerRes.data.result?.length ?? 0);
      })
      .catch((e) => !cancelled && toast.error(extractApiError(e)))
      .finally(() => !cancelled && setLoading(false));
    return () => {
      cancelled = true;
    };
  }, []);

  const totals = useMemo(
    () => ({
      views: posts.reduce((s, p) => s + (p.viewCount ?? 0), 0),
      likes: posts.reduce((s, p) => s + (p.likeCount ?? 0), 0),
    }),
    [posts],
  );

  const ranked = useMemo(
    () => [...posts].sort((a, b) => (metric === "views" ? b.viewCount - a.viewCount : b.likeCount - a.likeCount)),
    [posts, metric],
  );
  const chartPosts = ranked.slice(0, 12);
  const chartMax = Math.max(1, ...chartPosts.map((p) => (metric === "views" ? p.viewCount : p.likeCount)));

  const topTags = useMemo(() => {
    const counts = new Map<string, number>();
    posts.forEach((p) => p.tags?.forEach((t) => counts.set(t, (counts.get(t) ?? 0) + 1)));
    return [...counts.entries()].sort((a, b) => b[1] - a[1]).slice(0, 6);
  }, [posts]);

  const kpis = [
    { label: "Views", value: formatCount(totals.views) },
    { label: "Likes", value: formatCount(totals.likes) },
    { label: "Followers", value: formatCount(followers) },
    { label: "Published stories", value: String(posts.length) },
  ];

  return (
    <div className="h-full overflow-auto">
      <div className="mx-auto flex max-w-[1120px] flex-col gap-8 px-5 py-10 sm:px-10">
        <div className="flex flex-col gap-1.5">
          <h1 className="text-[32px] font-bold tracking-tight">Stats</h1>
          <p className="text-sm text-muted-foreground">How your published stories are doing, all time.</p>
        </div>

        <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
          {kpis.map((k) => (
            <div key={k.label} className="panel flex flex-col gap-2 p-5">
              <span className="text-[13px] text-muted-foreground">{k.label}</span>
              <span className="text-[30px] font-bold tracking-tight">{loading ? "–" : k.value}</span>
            </div>
          ))}
        </div>

        {!loading && posts.length === 0 ? (
          <div className="panel flex flex-col items-start gap-3 p-8">
            <p className="font-serif text-xl font-bold">No published stories yet</p>
            <p className="text-sm text-muted-foreground">Stats appear here once you publish your first story.</p>
            <Link to="/dashboard?view=write" className="btn btn-primary mt-1">
              Write a story
            </Link>
          </div>
        ) : (
          <>
            <section className="panel flex flex-col gap-5 p-6">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h2 className="text-base font-semibold">
                  {metric === "views" ? "Views" : "Likes"} by story
                </h2>
                <div className="flex gap-4" role="tablist" aria-label="Metric">
                  {(["views", "likes"] as const).map((m) => (
                    <button
                      key={m}
                      type="button"
                      role="tab"
                      aria-selected={metric === m}
                      onClick={() => setMetric(m)}
                      className={`border-b-2 py-1 text-[13px] capitalize transition-colors ${
                        metric === m ? "border-brand font-semibold" : "border-transparent text-muted-foreground"
                      }`}
                    >
                      {m}
                    </button>
                  ))}
                </div>
              </div>
              <div className="flex h-52 items-end gap-1.5 border-b border-border sm:gap-2.5">
                {chartPosts.map((p, i) => {
                  const value = metric === "views" ? p.viewCount : p.likeCount;
                  return (
                    <Link
                      key={p.blogId}
                      to={`/blog/${p.blogId}`}
                      title={`${p.title}: ${value} ${metric}`}
                      aria-label={`${p.title}: ${value} ${metric}`}
                      className={`min-h-1 flex-1 rounded-t-[3px] transition-opacity hover:opacity-80 ${
                        i === 0 ? "bg-brand" : "bg-chart-2"
                      }`}
                      style={{ height: `${(value / chartMax) * 100}%` }}
                    />
                  );
                })}
              </div>
              <p className="text-xs text-muted-foreground">
                Top {chartPosts.length} stories, highest first. Hover a bar for the story.
              </p>
            </section>

            <div className="flex flex-wrap gap-6">
              <section className="panel min-w-0 flex-[2_1_460px] px-3 pb-3 pt-6">
                <h2 className="mx-3 mb-3 text-base font-semibold">Top stories</h2>
                <div className="overflow-x-auto">
                  <table className="w-full border-collapse text-sm">
                    <thead>
                      <tr className="text-left text-xs font-semibold text-muted-foreground">
                        <th className="border-b border-border px-3 py-2.5 font-semibold">Story</th>
                        <th className="border-b border-border px-3 py-2.5 font-semibold">Views</th>
                        <th className="border-b border-border px-3 py-2.5 font-semibold">Likes</th>
                        <th className="border-b border-border px-3 py-2.5 font-semibold">Published</th>
                      </tr>
                    </thead>
                    <tbody>
                      {ranked.slice(0, 6).map((p) => (
                        <tr key={p.blogId} className="border-b border-border last:border-0">
                          <td className="px-3 py-3.5 font-medium">
                            <Link to={`/blog/${p.blogId}`} className="line-clamp-2 hover:underline">
                              {p.title}
                            </Link>
                          </td>
                          <td className="whitespace-nowrap px-3 py-3.5">{p.viewCount.toLocaleString()}</td>
                          <td className="whitespace-nowrap px-3 py-3.5">{p.likeCount.toLocaleString()}</td>
                          <td className="whitespace-nowrap px-3 py-3.5 text-muted-foreground">
                            {formatBlogDate(p.createdAt)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </section>

              <div className="flex min-w-0 flex-[1_1_280px] flex-col gap-6">
                <section className="panel flex flex-col gap-4 p-6">
                  <h2 className="text-base font-semibold">Recent activity</h2>
                  {notifications.length === 0 ? (
                    <p className="text-sm text-muted-foreground">New followers and messages show up here.</p>
                  ) : (
                    notifications.slice(0, 5).map((n, i) => (
                      <div key={i} className="flex items-start gap-3">
                        <Avatar src={n.fromAvatarUrl} name={n.fromUserName} className="size-7" textClassName="text-[10px]" />
                        <p className="text-sm leading-snug">
                          <span className="font-semibold">{n.fromUserName}</span>{" "}
                          {ACTIVITY_TEXT[n.type] ?? "sent you a notification"}
                        </p>
                      </div>
                    ))
                  )}
                </section>

                {topTags.length > 0 && (
                  <section className="panel flex flex-col gap-3 p-6">
                    <h2 className="text-base font-semibold">Your topics</h2>
                    {topTags.map(([tag, count]) => (
                      <div key={tag} className="flex items-center justify-between text-sm">
                        <span>{tag}</span>
                        <span className="text-muted-foreground">
                          {count} {count === 1 ? "story" : "stories"}
                        </span>
                      </div>
                    ))}
                  </section>
                )}
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
