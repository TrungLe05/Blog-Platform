import { Link } from "react-router-dom";
import Avatar from "@/shared/components/common/Avatar";
import { BlogResponse } from "@/features/blog/types/blog.types";

interface Props {
  blogDetail: BlogResponse;
  isFollowing: boolean;
  isFollowLoading: boolean;
  isBlogLoading: boolean;
  onFollow: () => void;
}

/** "Written by …" block at the end of an article. */
export default function AuthorCard({ blogDetail, isFollowing, isFollowLoading, isBlogLoading, onFollow }: Props) {
  const { author } = blogDetail;

  return (
    <section className="flex flex-col gap-4 border-t border-border py-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <Link to={`/user/${author.id}`} aria-label={`${author.fullName}'s profile`}>
          <Avatar src={author.avatarUrl} name={author.fullName} className="size-16" textClassName="text-lg" />
        </Link>
        <button
          type="button"
          className={`btn ${isFollowing ? "btn-outline-strong" : "btn-primary"}`}
          disabled={isFollowLoading || isBlogLoading}
          onClick={onFollow}
          aria-pressed={isFollowing}
        >
          {isFollowing ? "Following" : "Follow"}
        </button>
      </div>
      <Link to={`/user/${author.id}`} className="w-fit text-[22px] font-bold hover:underline">
        Written by {author.fullName}
      </Link>
      <Link to={`/user/${author.id}`} className="w-fit text-sm text-brand hover:underline">
        See all stories
      </Link>
    </section>
  );
}
