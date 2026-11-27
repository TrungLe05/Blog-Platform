import { Link } from "react-router-dom";
import { BlogResponse } from "@/features/blog/types/blog.types";

interface Props {
  blog: BlogResponse;
  /** Optional rank shown as a large faded number ("01") */
  rank?: number;
}

/** Compact sidebar entry: rank, author, serif title. */
export default function BlogCardMini({ blog, rank }: Props) {
  return (
    <Link to={`/blog/${blog.blogId}`} className="group flex gap-3.5">
      {rank !== undefined && (
        <span className="font-serif text-[26px] font-bold leading-none text-surface-strong">
          {String(rank).padStart(2, "0")}
        </span>
      )}
      <span className="flex min-w-0 flex-col gap-1">
        {blog.author && <span className="truncate text-xs font-medium">{blog.author.fullName}</span>}
        <span className="line-clamp-2 font-serif text-base font-bold leading-snug group-hover:underline">{blog.title}</span>
      </span>
    </Link>
  );
}
