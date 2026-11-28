import { useParams, Link } from "react-router-dom";
import { Share2, Heart, Eye, Flag } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { useBlogDetail } from "@/features/blog/hooks/useBlogDetail";
import AuthorCard from "@/features/blog/components/AuthorCard";
import { ReportStoryDialog } from "@/features/blog/components/ReportStoryDialog";
import { ModerationNotice } from "@/features/blog/components/ModerationNotice";
import useAuthStore from "@/features/auth/stores/authStore";
import BlogCard from "@/features/blog/components/BlogCard";
import TagPill from "@/features/blog/components/TagPill";
import Avatar from "@/shared/components/common/Avatar";
import RichContent from "@/shared/components/common/RichContent";
import { formatBlogDate, formatCount, readingTime } from "@/features/blog/utils/blogFormat";
import { absoluteUrl, SITE_NAME, snippet, useSeo } from "@/shared/lib/seo";
import { BlogResponse } from "@/features/blog/types/blog.types";

/** schema.org BlogPosting, so Google can show the story as an article (docs/seo.md). */
function blogPostingJsonLd(blog: BlogResponse, url: string, description: string) {
  return {
    "@context": "https://schema.org",
    "@type": "BlogPosting",
    headline: blog.title.slice(0, 110),
    description,
    ...(blog.coverImageUrl ? { image: [blog.coverImageUrl] } : {}),
    ...(blog.publishedAt ? { datePublished: blog.publishedAt } : {}),
    ...(blog.updatedAt ? { dateModified: blog.updatedAt } : {}),
    author: { "@type": "Person", name: blog.author.fullName },
    publisher: { "@type": "Organization", name: SITE_NAME, logo: { "@type": "ImageObject", url: absoluteUrl("/favicon.svg") } },
    mainEntityOfPage: { "@type": "WebPage", "@id": url },
    ...(blog.tags?.length ? { keywords: blog.tags.join(", ") } : {}),
  };
}

function ArticleSkeleton() {
  return (
    <div className="flex flex-col gap-5" aria-hidden="true">
      <div className="h-10 w-full rounded bg-surface" />
      <div className="h-10 w-2/3 rounded bg-surface" />
      <div className="h-5 w-1/2 rounded bg-surface" />
      <div className="mt-4 h-80 w-full rounded bg-surface" />
    </div>
  );
}

export default function BlogDetailPage() {
  const { blogId } = useParams<{ blogId: string }>();

  const {
    blogDetail,
    relatedBlogs,
    isLiking,
    isFollowLoading,
    isBlogLoading,
    isAuthor,
    isFollowing,
    handleClickTag,
    handleToggleLike,
    handleFollowAuthor,
  } = useBlogDetail(blogId);

  // drafts and hidden stories are only visible to their author: never indexed
  const indexable =
    !!blogDetail && blogDetail.blogStatus === "PUBLISHED" && blogDetail.moderationState !== "HIDDEN";
  const description = blogDetail ? snippet(blogDetail.summary || blogDetail.content) : undefined;
  const path = blogId ? `/blog/${blogId}` : undefined;
  useSeo(
    blogDetail
      ? {
          title: blogDetail.title,
          description,
          path,
          image: blogDetail.coverImageUrl,
          type: "article",
          noindex: !indexable,
          jsonLd: indexable && path ? blogPostingJsonLd(blogDetail, absoluteUrl(path), description ?? "") : null,
        }
      : { title: isBlogLoading ? undefined : "Story not found", path, noindex: !isBlogLoading },
  );

  const liked = !!blogDetail?.likedByCurrentUser;
  const signedIn = useAuthStore((s) => !!s.accessToken && !!s.user);
  const [reportOpen, setReportOpen] = useState(false);

  const handleShare = async () => {
    try {
      await navigator.clipboard.writeText(window.location.href);
      toast.success("Link copied");
    } catch {
      toast.error("Could not copy the link");
    }
  };

  const likeButton = (
    <button
      type="button"
      onClick={handleToggleLike}
      disabled={isLiking}
      aria-pressed={liked}
      aria-label={liked ? "Unlike" : "Like"}
      className={`flex h-10 items-center gap-1.5 rounded-full px-2 text-sm transition-colors disabled:opacity-60 ${
        liked ? "text-brand" : "text-muted-foreground hover:text-foreground"
      }`}
    >
      <Heart size={20} strokeWidth={1.6} fill={liked ? "currentColor" : "none"} />
      {formatCount(blogDetail?.likeCount)}
    </button>
  );

  return (
    <main className="flex-1">
      <article className="mx-auto flex max-w-[728px] flex-col gap-7 px-6 pb-12 pt-12">
        {!blogDetail && isBlogLoading ? (
          <ArticleSkeleton />
        ) : !blogDetail ? (
          <div className="flex flex-col items-start gap-3 py-16">
            <h1 className="font-serif text-3xl font-bold">Story not found</h1>
            <p className="text-muted-foreground">It may have been removed or is not published yet.</p>
            <Link to="/explore" className="btn btn-primary mt-2">
              Explore stories
            </Link>
          </div>
        ) : (
          <>
            {isAuthor && <ModerationNotice blogId={blogDetail.blogId} state={blogDetail.moderationState} />}
            <header className="flex flex-col gap-3.5">
              <h1 className="font-serif text-[clamp(30px,5vw,42px)] font-bold leading-[1.18] tracking-tight">
                {blogDetail.title}
              </h1>
              {blogDetail.summary && (
                <p className="text-xl leading-snug text-muted-foreground">{blogDetail.summary}</p>
              )}
            </header>

            <div className="flex items-center gap-3">
              <Link to={`/user/${blogDetail.author.id}`} aria-label={`${blogDetail.author.fullName}'s profile`}>
                <Avatar src={blogDetail.author.avatarUrl} name={blogDetail.author.fullName} className="size-11" textClassName="text-sm" />
              </Link>
              <div className="flex min-w-0 flex-col gap-0.5">
                <div className="flex items-center gap-2.5 text-[15px]">
                  <Link to={`/user/${blogDetail.author.id}`} className="font-semibold hover:underline">
                    {blogDetail.author.fullName}
                  </Link>
                  {!isAuthor && (
                    <>
                      <span className="text-subtle-foreground" aria-hidden="true">
                        ·
                      </span>
                      <button
                        type="button"
                        onClick={handleFollowAuthor}
                        disabled={isFollowLoading}
                        className="font-medium text-brand hover:underline disabled:opacity-60"
                      >
                        {isFollowing ? "Following" : "Follow"}
                      </button>
                    </>
                  )}
                </div>
                <span className="text-sm text-muted-foreground">
                  {readingTime(blogDetail.content)} min read
                  {blogDetail.createdAt && ` · ${formatBlogDate(blogDetail.createdAt)}`}
                </span>
              </div>
            </div>

            <div className="flex items-center gap-4 border-y border-border py-1">
              {likeButton}
              <span className="flex items-center gap-1.5 px-2 text-sm text-muted-foreground" title="Views">
                <Eye size={20} strokeWidth={1.6} aria-hidden="true" />
                <span className="sr-only">Views</span>
                {formatCount(blogDetail.viewCount)}
              </span>
              <span className="flex-1" />
              <button type="button" onClick={handleShare} aria-label="Copy link" className="icon-btn">
                <Share2 size={19} strokeWidth={1.6} />
              </button>
              {signedIn && !isAuthor && (
                <button type="button" onClick={() => setReportOpen(true)} aria-label="Report this story" title="Report this story" className="icon-btn">
                  <Flag size={18} strokeWidth={1.6} />
                </button>
              )}
            </div>

            {blogDetail.coverImageUrl && (
              <img src={blogDetail.coverImageUrl} alt="" className="mt-2 w-full rounded object-cover" />
            )}

            <RichContent html={blogDetail.content} />

            {blogDetail.tags?.length > 0 && (
              <div className="flex flex-wrap gap-2">
                {blogDetail.tags.map((tag) => (
                  <TagPill key={tag} tag={tag} size="md" onClick={() => handleClickTag(tag)} />
                ))}
              </div>
            )}

            <div className="flex items-center gap-2 border-b border-border pb-4">{likeButton}</div>

            {signedIn && !isAuthor && (
              <ReportStoryDialog blogId={blogDetail.blogId} open={reportOpen} onOpenChange={setReportOpen} />
            )}

            {!isAuthor && (
              <AuthorCard
                blogDetail={blogDetail}
                isFollowing={isFollowing}
                isFollowLoading={isFollowLoading}
                isBlogLoading={isBlogLoading}
                onFollow={handleFollowAuthor}
              />
            )}
          </>
        )}
      </article>

      {relatedBlogs.length > 0 && (
        <section className="bg-surface px-6 py-14">
          <div className="mx-auto flex max-w-[1080px] flex-col gap-7">
            <h2 className="text-lg font-bold">More from Codequill</h2>
            <div className="grid grid-cols-[repeat(auto-fit,minmax(260px,1fr))] gap-8">
              {relatedBlogs.slice(0, 3).map((blog) => (
                <BlogCard key={blog.blogId} blog={blog} />
              ))}
            </div>
          </div>
        </section>
      )}
    </main>
  );
}
