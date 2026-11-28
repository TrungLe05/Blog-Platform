import { useState, useEffect } from "react";
import { toast } from "sonner";
import blogApi from "@/features/blog/api/blogApi";
import followApi from "@/features/user/api/followApi";
import { userApi } from "@/features/user/api/userApi";
import useAuthStore from "@/features/auth/stores/authStore";
import { extractApiError } from "@/shared/api/apiError";
import { PublicUser } from "@/features/user/types/user.types";
import { BlogResponse } from "@/features/blog/types/blog.types";

export function useUserDetail(userId: string | undefined) {
  const { user: currentUser } = useAuthStore();

  const [profileUser, setProfileUser] = useState<PublicUser | null>(null);
  const [blogs, setBlogs] = useState<BlogResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isFollowLoading, setIsFollowLoading] = useState(false);
  const [followOverride, setFollowOverride] = useState<boolean | null>(null);

  const isOwnProfile = profileUser?.id === currentUser?.id;
  const isFollowing =
    followOverride !== null
      ? followOverride
      : (profileUser?.following ?? false);

  useEffect(() => {
    if (!userId) return;
    setFollowOverride(null);

    const load = async () => {
      setIsLoading(true);
      try {
        // Profile comes from /users/{id}: deriving it from the first blog's author left
        // the page empty for users without published posts.
        const [userRes, blogsRes] = await Promise.all([
          userApi.getUserById(userId),
          blogApi.getAllBlogPublishByUserId(userId),
        ]);
        setProfileUser(userRes.data.result);
        setBlogs(blogsRes.data.result.filter(Boolean));
      } catch (e) {
        toast.error("Failed to load user profile.");
        console.error(e);
      } finally {
        setIsLoading(false);
      }
    };

    load();
  }, [userId]);

  const handleFollowToggle = async () => {
    if (!profileUser?.id || isFollowLoading || isOwnProfile) return;
    setIsFollowLoading(true);
    try {
      if (isFollowing) {
        toast("Confirm", {
          description: "Are you sure you want to unfollow this user?",
          action: {
            label: "Confirm",
            onClick: async () => {
              await followApi.unfollow(profileUser.id);
              setFollowOverride(false);
              toast.success("Unfollowed successfully");
            },
          },
          cancel: { label: "Cancel", onClick: () => {} },
        });
      } else {
        await followApi.follow(profileUser.id);
        setFollowOverride(true);
        toast.success("Following! They'll be notified.");
      }
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setIsFollowLoading(false);
    }
  };

  const totalViews = blogs.reduce((sum, b) => sum + (b.viewCount ?? 0), 0);
  const totalLikes = blogs.reduce((sum, b) => sum + (b.likeCount ?? 0), 0);

  return {
    profileUser,
    blogs,
    isLoading,
    isFollowLoading,
    isOwnProfile,
    isFollowing,
    totalViews,
    totalLikes,
    handleFollowToggle,
  };
}
