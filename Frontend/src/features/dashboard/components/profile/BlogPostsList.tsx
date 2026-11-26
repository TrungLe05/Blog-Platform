import { Link } from "react-router-dom";
import { BlogResponse } from "@/features/blog/types/blog.types";
import BlogPostCard from "./BlogPostCard";

interface BlogPostsListProps {
  activeTab: "published" | "drafts";
  onTabChange: (tab: "published" | "drafts") => void;
  filterPublishBlog: BlogResponse[];
  filterDraftBlog: BlogResponse[];
  fmtNum: (n: number) => string;
  onMarkDelete: (blogId: string) => void;
  onConfirmDelete: () => void;
  onCancelDelete: () => void;
  onEditBlog: (blogId: string) => void;
}

function BlogPostsList({
  activeTab,
  onTabChange,
  filterPublishBlog,
  filterDraftBlog,
  fmtNum,
  onMarkDelete,
  onConfirmDelete,
  onCancelDelete,
  onEditBlog,
}: BlogPostsListProps) {
  const list = activeTab === "published" ? filterPublishBlog : filterDraftBlog;

  return (
    <div>
      <div className="tabs" role="tablist" aria-label="Your stories">
        {(["published", "drafts"] as const).map((t) => (
          <button
            key={t}
            type="button"
            role="tab"
            aria-selected={activeTab === t}
            onClick={() => onTabChange(t)}
            className="tab capitalize"
          >
            {t}{" "}
            <span className="text-muted-foreground">
              {t === "published" ? filterPublishBlog.length : filterDraftBlog.length}
            </span>
          </button>
        ))}
      </div>

      {list.length === 0 ? (
        <div className="flex flex-col items-start gap-3 py-12">
          <p className="text-muted-foreground">
            {activeTab === "published" ? "You haven't published a story yet." : "No drafts."}
          </p>
          <Link to="/dashboard?view=write" className="btn btn-primary btn-sm">
            Write a story
          </Link>
        </div>
      ) : (
        list.map((post) => (
          <BlogPostCard
            key={post.blogId}
            post={post}
            type={activeTab === "published" ? "published" : "draft"}
            fmtNum={fmtNum}
            onMarkDelete={onMarkDelete}
            onConfirmDelete={onConfirmDelete}
            onCancelDelete={onCancelDelete}
            onEdit={onEditBlog}
          />
        ))
      )}
    </div>
  );
}

export default BlogPostsList;
