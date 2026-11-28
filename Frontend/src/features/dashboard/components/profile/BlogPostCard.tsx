import { ExternalLink, Eye, Heart, PenLine, Trash2 } from "lucide-react";
import { Link } from "react-router-dom";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/shared/components/ui/alert-dialog";
import { BlogResponse } from "@/features/blog/types/blog.types";
import { formatBlogDate } from "@/features/blog/utils/blogFormat";

interface BlogPostCardProps {
  post: BlogResponse;
  type: "published" | "draft";
  fmtNum: (n: number) => string;
  onMarkDelete: (blogId: string) => void;
  onConfirmDelete: () => void;
  onCancelDelete: () => void;
  onEdit?: (blogId: string) => void;
}

/** One of the author's own stories, with edit / view / delete actions. */
function BlogPostCard({ post, type, fmtNum, onMarkDelete, onConfirmDelete, onCancelDelete, onEdit }: BlogPostCardProps) {
  return (
    <article className="flex items-start gap-5 border-b border-border py-6">
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        {type === "published" ? (
          <Link to={`/blog/${post.blogId}`} className="line-clamp-2 font-serif text-xl font-bold leading-snug hover:underline">
            {post.title}
          </Link>
        ) : (
          <button
            type="button"
            onClick={() => onEdit?.(post.blogId)}
            className="line-clamp-2 text-left font-serif text-xl font-bold leading-snug hover:underline"
          >
            {post.title || "Untitled draft"}
          </button>
        )}
        {post.summary && <p className="line-clamp-2 text-sm leading-relaxed text-muted-foreground">{post.summary}</p>}
        <div className="mt-1.5 flex flex-wrap items-center gap-x-4 gap-y-1 text-[13px] text-muted-foreground">
          {type === "draft" && <span className="chip px-2 py-0.5 text-xs">Draft</span>}
          {/* only the author sees these (admin-roadmap §3.5) */}
          {post.moderationState === "HIDDEN" && (
            <span className="rounded-full bg-danger-soft px-2 py-0.5 text-xs font-medium text-danger">Hidden</span>
          )}
          {post.moderationState === "FLAGGED" && (
            <span className="rounded-full bg-warning-soft px-2 py-0.5 text-xs font-medium text-warning">Under review</span>
          )}
          {post.createdAt && <span>{formatBlogDate(post.createdAt)}</span>}
          {type === "published" && (
            <>
              <span className="flex items-center gap-1">
                <Eye size={14} aria-hidden="true" /> {fmtNum(post.viewCount)}
                <span className="sr-only">views</span>
              </span>
              <span className="flex items-center gap-1">
                <Heart size={14} aria-hidden="true" /> {fmtNum(post.likeCount)}
                <span className="sr-only">likes</span>
              </span>
            </>
          )}
          {post.tags?.slice(0, 2).map((tag) => (
            <span key={tag}>{tag}</span>
          ))}
        </div>
      </div>

      {post.coverImageUrl && (
        <img src={post.coverImageUrl} alt="" className="hidden h-[72px] w-28 shrink-0 rounded object-cover sm:block" />
      )}

      <div className="flex shrink-0 gap-1">
        {type === "published" ? (
          <Link to={`/blog/${post.blogId}`} className="icon-btn size-9" aria-label="View story" title="View">
            <ExternalLink size={16} />
          </Link>
        ) : (
          <button
            type="button"
            className="icon-btn size-9"
            aria-label="Edit draft"
            title="Edit"
            onClick={() => onEdit?.(post.blogId)}
          >
            <PenLine size={16} />
          </button>
        )}
        <AlertDialog>
          <AlertDialogTrigger
            className="icon-btn size-9 hover:text-danger"
            aria-label="Delete story"
            title="Delete"
            onClick={() => onMarkDelete(post.blogId)}
          >
            <Trash2 size={16} />
          </AlertDialogTrigger>
          <AlertDialogContent className="w-[calc(100%-2rem)] sm:w-auto">
            <AlertDialogHeader>
              <AlertDialogTitle>Delete this story?</AlertDialogTitle>
              <AlertDialogDescription>
                “{post.title || "Untitled draft"}” and its images will be deleted. This can't be undone.
              </AlertDialogDescription>
            </AlertDialogHeader>
            <AlertDialogFooter className="flex-col-reverse gap-2 sm:flex-row sm:gap-0">
              <AlertDialogCancel onClick={onCancelDelete} className="w-full sm:w-auto">
                Cancel
              </AlertDialogCancel>
              <AlertDialogAction
                onClick={onConfirmDelete}
                className="w-full bg-danger text-white hover:bg-danger/90 sm:w-auto"
              >
                Delete
              </AlertDialogAction>
            </AlertDialogFooter>
          </AlertDialogContent>
        </AlertDialog>
      </div>
    </article>
  );
}

export default BlogPostCard;
