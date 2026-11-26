import useAuthStore from "@/features/auth/stores/authStore";
import Avatar from "@/shared/components/common/Avatar";

/** The signed-in user's avatar for the header. */
function UserAvatar() {
  const user = useAuthStore((s) => s.user);
  if (!user) return null;
  return <Avatar src={user.avatarUrl} name={user.fullName} className="size-8" />;
}

export default UserAvatar;
