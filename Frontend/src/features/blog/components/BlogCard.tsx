import { Link } from "react-router-dom";
import Avatar from "@/shared/components/common/Avatar";
import { BlogResponse } from "@/features/blog/types/blog.types";
import { formatBlogDate, formatCount } from "@/features/blog/utils/blogFormat";

interface Props {
  blog: BlogResponse;
  onTagClick?: (tag: string) => void;
}

/** Grid card for Explore and "More from Codequill": cover, author, serif title, meta. */
export default function BlogCard({ blog, onTagClick }: Props) {
  const tag = blog.tags?.[0];

  return (
    <article className="flex flex-col gap-2.5">
      <Link to={`/blog/${blog.blogId}`} tabIndex={-1} aria-hidden="true" className="block overflow-hidden rounded bg-surface">
        {blog.coverImageUrl ? (
          <img
            src={blog.coverImageUrl}
            alt=""
            loading="lazy"
            className="aspect-[16/10] w-full object-cover transition-transform duration-500 hover:scale-[1.02]"
          />
        ) : (
          <div className="aspect-[16/10] w-full" />
        )}
      </Link>
      {blog.author && (
        <Link to={`/user/${blog.author.id}`} className="mt-1 flex w-fit items-center gap-2 text-[13px] font-medium hover:underline">
          <Avatar src={blog.author.avatarUrl} name={blog.author.fullName} className="size-5" textClassName="text-[8px]" />
          {blog.author.fullName}
        </Link>
      )}
      <Link to={`/blog/${blog.blogId}`} className="flex flex-col gap-1.5">
        <h3 className="line-clamp-3 font-serif text-[21px] font-bold leading-snug">{blog.title}</h3>
        {blog.summary && <p className="line-clamp-2 text-sm leading-relaxed text-muted-foreground">{blog.summary}</p>}
      </Link>
      <div className="flex flex-wrap items-center gap-x-3.5 gap-y-2 text-[13px] text-muted-foreground">
        {blog.createdAt && <span>{formatBlogDate(blog.createdAt)}</span>}
        <span>{formatCount(blog.viewCount)} views</span>
        {tag &&
          (onTagClick ? (
            <button type="button" onClick={() => onTagClick(tag)} className="chip px-2.5 py-0.5 text-xs">
              {tag}
            </button>
          ) : (
            <span className="chip px-2.5 py-0.5 text-xs">{tag}</span>
          ))}
      </div>
    </article>
  );
}
