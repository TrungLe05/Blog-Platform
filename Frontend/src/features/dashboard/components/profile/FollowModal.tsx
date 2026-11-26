import { Link } from "react-router-dom";
import { Dialog, DialogContent, DialogHeader, DialogTitle } from "@/shared/components/ui/dialog";
import Avatar from "@/shared/components/common/Avatar";
import { User } from "@/features/user/types/user.types";

interface FollowModalProps {
  mode: "followers" | "following" | null;
  followers: User[];
  following: User[];
  onClose: () => void;
  onUnfollow: (id: string) => void;
}

function FollowModal({ mode, followers, following, onClose, onUnfollow }: FollowModalProps) {
  const list = mode === "followers" ? followers : following;

  return (
    <Dialog open={mode !== null} onOpenChange={onClose}>
      <DialogContent className="w-[calc(100%-2rem)] sm:max-w-md">
        <DialogHeader>
          <DialogTitle>{mode === "followers" ? "Followers" : "Following"}</DialogTitle>
        </DialogHeader>
        <div className="flex max-h-[60vh] flex-col overflow-y-auto sm:max-h-96">
          {list.length === 0 ? (
            <p className="py-8 text-center text-sm text-muted-foreground">
              {mode === "followers" ? "No followers yet" : "Not following anyone yet"}
            </p>
          ) : (
            list.map((u) => (
              <div key={u.id} className="flex items-center gap-3 border-b border-border py-3 last:border-0">
                <Avatar src={u.avatarUrl} name={u.fullName} className="size-10" />
                <Link to={`/user/${u.id}`} onClick={onClose} className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium hover:underline">{u.fullName}</p>
                  <p className="truncate text-xs text-muted-foreground">{u.email}</p>
                </Link>
                {mode === "following" && (
                  <button type="button" className="btn btn-outline btn-sm" onClick={() => onUnfollow(u.id)}>
                    Unfollow
                  </button>
                )}
              </div>
            ))
          )}
        </div>
      </DialogContent>
    </Dialog>
  );
}

export default FollowModal;
