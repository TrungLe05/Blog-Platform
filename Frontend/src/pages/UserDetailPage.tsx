import { Link, useParams } from "react-router-dom";
import { Loader2, MessageCircle } from "lucide-react";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
import Avatar from "@/shared/components/common/Avatar";
import { useUserDetail } from "@/features/user/hooks/useUserDetail";
import BlogListItem from "@/features/blog/components/BlogListItem";
import Header from "@/app/layouts/Header";
import { formatCount } from "@/features/blog/utils/blogFormat";
import { useSeo } from "@/shared/lib/seo";

export default function UserDetailPage() {
  useSeo({ title: "Profile", noindex: true });
  const { userId } = useParams<{ userId: string }>();
  const {
    profileUser,
    blogs,
    isLoading,
    isFollowLoading,
    isOwnProfile,
    isFollowing,
    totalViews,
    totalLikes,
    handleFollowToggle,
  } = useUserDetail(userId);

  if (isLoading) return <LoadingSpinner />;
  if (!profileUser) return null;

  return (
    <div className="min-h-screen bg-background text-foreground">
      <Header />

      <div className="mx-auto flex max-w-[1336px] flex-wrap-reverse justify-center gap-x-18 px-6">
        <main className="min-w-0 max-w-[728px] flex-[999_1_560px] pb-16 pt-12">
          <h1 className="mb-7 hidden text-[40px] font-bold tracking-tight lg:block">{profileUser.fullName}</h1>
          <div className="tabs">
            <span className="tab" aria-current="page">
              Stories <span className="text-muted-foreground">{blogs.length}</span>
            </span>
          </div>
          {blogs.length === 0 ? (
            <p className="py-12 text-muted-foreground">
              {isOwnProfile ? "You haven't published a story yet." : "No published stories yet."}
            </p>
          ) : (
            blogs.map((blog) => <BlogListItem key={blog.blogId} blog={blog} hideAuthor />)
          )}
        </main>

        <aside className="flex w-full min-w-0 flex-col gap-4 border-border pt-12 lg:max-w-[340px] lg:flex-[1_1_300px] lg:border-l lg:pl-10">
          <Avatar src={profileUser.avatarUrl} name={profileUser.fullName} className="size-22" textClassName="text-2xl" />
          <div className="flex flex-col gap-1">
            <span className="text-2xl font-bold tracking-tight lg:text-base lg:font-semibold lg:tracking-normal">
              {profileUser.fullName}
            </span>
            <span className="text-sm text-muted-foreground">
              {formatCount(totalViews)} views · {formatCount(totalLikes)} likes
            </span>
          </div>

          {isOwnProfile ? (
            <Link to="/dashboard?view=profile" className="btn btn-outline w-fit">
              Edit profile
            </Link>
          ) : (
            <>
              <div className="flex flex-wrap gap-2.5">
                <button
                  type="button"
                  onClick={handleFollowToggle}
                  disabled={isFollowLoading}
                  aria-pressed={isFollowing}
                  className={`btn ${isFollowing ? "btn-outline-strong" : "btn-brand"}`}
                >
                  {isFollowLoading && <Loader2 size={15} className="animate-spin" />}
                  {isFollowing ? "Following" : "Follow"}
                </button>
                <Link
                  to="/messages"
                  aria-label={`Message ${profileUser.fullName}`}
                  className="flex size-10 items-center justify-center rounded-full bg-brand text-brand-foreground transition-colors hover:bg-brand-hover"
                >
                  <MessageCircle size={18} />
                </Link>
              </div>
              <span className="text-xs text-muted-foreground">Messaging unlocks when you follow each other.</span>
            </>
          )}
        </aside>
      </div>
    </div>
  );
}
