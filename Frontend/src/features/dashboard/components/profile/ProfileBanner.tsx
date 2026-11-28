import { useRef } from "react";
import { Link } from "react-router-dom";
import { Camera } from "lucide-react";
import Avatar from "@/shared/components/common/Avatar";
import { PublicUser, User } from "@/features/user/types/user.types";
import { BlogResponse } from "@/features/blog/types/blog.types";

interface ProfileBannerProps {
  user: User | null;
  avatarPreview: string | undefined;
  form: { fullName: string; email: string; avatarUrl: string };
  followers: PublicUser[];
  following: PublicUser[];
  myPublishBlog: BlogResponse[];
  myDraftBlog: BlogResponse[];
  fmtNum: (n: number) => string;
  onFollowersClick: () => void;
  onFollowingClick: () => void;
  onAvatarChange: (e: React.ChangeEvent<HTMLInputElement>) => void;
}

function ProfileBanner({
  user,
  avatarPreview,
  form,
  followers,
  following,
  myPublishBlog,
  myDraftBlog,
  fmtNum,
  onFollowersClick,
  onFollowingClick,
  onAvatarChange,
}: ProfileBannerProps) {
  const fileRef = useRef<HTMLInputElement>(null);

  return (
    <div className="flex flex-col gap-6 border-b border-border pb-8 sm:flex-row sm:items-center">
      <div className="relative w-fit shrink-0">
        <Avatar src={avatarPreview} name={form.fullName} className="size-24" textClassName="text-2xl" />
        <button
          type="button"
          onClick={() => fileRef.current?.click()}
          aria-label="Change photo"
          className="absolute -bottom-1 -right-1 flex size-9 items-center justify-center rounded-full border-2 border-background bg-foreground text-background transition-opacity hover:opacity-85"
        >
          <Camera size={15} />
        </button>
        <input ref={fileRef} type="file" accept="image/*" className="hidden" onChange={onAvatarChange} />
      </div>

      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <h1 className="truncate text-[clamp(26px,4vw,34px)] font-bold tracking-tight">{form.fullName}</h1>
        <p className="truncate text-sm text-muted-foreground">{form.email}</p>
        <div className="mt-2 flex flex-wrap gap-x-5 gap-y-1 text-sm">
          <button type="button" onClick={onFollowersClick} className="hover:underline">
            <span className="font-semibold">{fmtNum(followers.length)}</span>{" "}
            <span className="text-muted-foreground">followers</span>
          </button>
          <button type="button" onClick={onFollowingClick} className="hover:underline">
            <span className="font-semibold">{following.length}</span>{" "}
            <span className="text-muted-foreground">following</span>
          </button>
          <span>
            <span className="font-semibold">{myPublishBlog.length + myDraftBlog.length}</span>{" "}
            <span className="text-muted-foreground">stories</span>
          </span>
        </div>
      </div>

      <div className="flex shrink-0 gap-2">
        <button
          type="button"
          className="btn btn-outline"
          onClick={() => document.getElementById("dash-edit-panel")?.scrollIntoView({ behavior: "smooth" })}
        >
          Edit profile
        </button>
        {user && (
          <Link to={`/user/${user.id}`} className="btn btn-ghost">
            View public page
          </Link>
        )}
      </div>
    </div>
  );
}

export default ProfileBanner;
