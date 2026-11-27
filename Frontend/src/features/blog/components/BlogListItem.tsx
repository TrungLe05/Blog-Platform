import { Link } from "react-router-dom";
import { Eye, Heart } from "lucide-react";
import Avatar from "@/shared/components/common/Avatar";
import { BlogResponse } from "@/features/blog/types/blog.types";
import { formatBlogDate, formatCount } from "@/features/blog/utils/blogFormat";

interface Props {
  blog: BlogResponse;
  /** Hide the author line, e.g. on the author's own profile */
  hideAuthor?: boolean;
  onTagClick?: (tag: string) => void;
}

/** Feed row: text first, thumbnail on the right, one hairline divider. */
export default function BlogListItem({ blog, hideAuthor, onTagClick }: Props) {
  const tag = blog.tags?.[0];

  return (
    <article className="flex items-start gap-6 border-b border-border py-7 sm:gap-8">
      <div className="flex min-w-0 flex-1 flex-col gap-2">
        {!hideAuthor && blog.author && (
          <Link to={`/user/${blog.author.id}`} className="flex w-fit items-center gap-2 text-[13px] font-medium hover:underline">
            <Avatar src={blog.author.avatarUrl} name={blog.author.fullName} className="size-6" textClassName="text-[9px]" />
            {blog.author.fullName}
          </Link>
        )}
        <Link to={`/blog/${blog.blogId}`} className="flex flex-col gap-1.5">
          <h2 className="line-clamp-3 font-serif text-xl font-bold leading-snug sm:text-[22px]">{blog.title}</h2>
          {blog.summary && (
            <p className="line-clamp-2 text-[15px] leading-relaxed text-muted-foreground">{blog.summary}</p>
          )}
        </Link>
        <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-2 text-[13px] text-muted-foreground">
          {blog.createdAt && <span>{formatBlogDate(blog.createdAt)}</span>}
          <span className="flex items-center gap-1" title="Views">
            <Eye size={15} strokeWidth={1.8} aria-hidden="true" />
            <span className="sr-only">Views</span>
            {formatCount(blog.viewCount)}
          </span>
          <span className="flex items-center gap-1" title="Likes">
            <Heart size={15} strokeWidth={1.8} aria-hidden="true" />
            <span className="sr-only">Likes</span>
            {formatCount(blog.likeCount)}
          </span>
          {tag &&
            (onTagClick ? (
              <button type="button" onClick={() => onTagClick(tag)} className="chip px-2.5 py-1 text-xs">
                {tag}
              </button>
            ) : (
              <span className="chip px-2.5 py-1 text-xs">{tag}</span>
            ))}
        </div>
      </div>
      {blog.coverImageUrl && (
        <Link to={`/blog/${blog.blogId}`} tabIndex={-1} aria-hidden="true" className="shrink-0">
          <img
            src={blog.coverImageUrl}
            alt=""
            loading="lazy"
            className="h-16 w-24 rounded object-cover sm:h-[100px] sm:w-[150px]"
          />
        </Link>
      )}
    </article>
  );
}
