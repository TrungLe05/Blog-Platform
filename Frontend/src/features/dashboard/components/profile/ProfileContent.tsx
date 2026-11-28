import { useState, useEffect } from "react";
import useAuthStore from "@/features/auth/stores/authStore";
import { userApi } from "@/features/user/api/userApi";
import blogApi from "@/features/blog/api/blogApi";
import { toast } from "sonner";
import { validationUpdateMe } from "@/features/user/utils/userValidation";
import { extractApiError } from "@/shared/api/apiError";
import followApi from "@/features/user/api/followApi";

import { BlogResponse } from "@/features/blog/types/blog.types";
import { PublicUser } from "@/features/user/types/user.types";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
import ProfileBanner from "./ProfileBanner";
import BlogPostsList from "./BlogPostsList";
import ProfileSettingsForm from "./ProfileSettingsForm";
import FollowModal from "./FollowModal";

/* ── ProfileContent ────────────────────────────────── */
interface ProfileContentProps {
  onEditBlog: (blogId: string) => void;
}

export function ProfileContent({ onEditBlog }: ProfileContentProps) {
  const [activeTab, setActiveTab] = useState<"published" | "drafts">(
    "published",
  );

  const { user } = useAuthStore();

  const [form, setForm] = useState<{
    fullName: string;
    email: string;
    avatarUrl: string;
  }>({
    fullName: user?.fullName ?? "",
    email: user?.email ?? "",
    avatarUrl: user?.avatarUrl ?? "",
  });

  const [saved, setSaved] = useState(false);
  const [avatarPreview, setAvatarPreview] = useState(user?.avatarUrl);
  const setUser = useAuthStore((state) => state.setUser);

  const [myPublishBlog, setMyPublishBlog] = useState<BlogResponse[]>([]);
  const [myDraftBlog, setMyDraftBlog] = useState<BlogResponse[]>([]);
  const [followModal, setFollowModal] = useState<
    "followers" | "following" | null
  >(null);
  const [followers, setFollowers] = useState<PublicUser[]>([]);
  const [following, setFollowing] = useState<PublicUser[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [deletingBlogId, setDeletingBlogId] = useState<string | null>(null);

  useEffect(() => {
    const fetchAll = async () => {
      try {
        const [blogPublish, blogDraft, followers, following] =
          await Promise.all([
            blogApi.getAllBlogPublishByAuthor(),
            blogApi.getAllBlogDraftByAuthor(),
            followApi.getFollowers(),
            followApi.getFollowing(),
          ]);
        setMyPublishBlog(blogPublish.data.result);
        setMyDraftBlog(blogDraft.data.result);
        setFollowers(followers.data.result);
        setFollowing(following.data.result);
      } catch (e) {
        console.error(e);
        toast.error(extractApiError(e));
      }
    };
    fetchAll();
  }, []);

  const filterPublishBlog = myPublishBlog.filter((blog) => blog != null);
  const filterDraftBlog = myDraftBlog.filter((blog) => blog != null);

  const handleSave = async () => {
    const fullName = form.fullName.trim();
    if (!fullName || fullName.length > 50) return; // the form shows why
    setIsLoading(true);
    try {
      const { data } = await userApi.updateMe({ fullName });
      // show what the server stored, not what was typed (M-4)
      setUser(data.result);
      setForm((f) => ({ ...f, fullName: data.result.fullName }));
      setSaved(true);
    } catch (err) {
      toast.error(extractApiError(err));
    } finally {
      setTimeout(() => setSaved(false), 2500);
      setIsLoading(false);
    }
  };

  const handleAvatarChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setAvatarPreview(URL.createObjectURL(file));
    const errors = validationUpdateMe({ avatarUrl: file });
    if (errors.length > 0) {
      errors.forEach((e) => {
        toast.error(e.message);
        return;
      });
    }
    setIsLoading(true);
    try {
      const { data } = await userApi.updateMe({ avatarUrl: file });
      setUser(data.result);
    } catch {
      setAvatarPreview(user?.avatarUrl);
    } finally {
      setIsLoading(false);
    }
  };

  const fmtNum = (n: number) =>
    n >= 1000 ? `${(n / 1000).toFixed(1)}K` : String(n);

  const handleDeleteBlog = async () => {
    if (!deletingBlogId) return;
    try {
      await blogApi.deleteBlog(deletingBlogId);
      setMyPublishBlog((prev) =>
        prev.filter((b) => b.blogId !== deletingBlogId),
      );
      setMyDraftBlog((prev) => prev.filter((b) => b.blogId !== deletingBlogId));
      toast.success("Blog deleted successfully");
    } catch {
      toast.error("Failed to delete blog");
    } finally {
      setDeletingBlogId(null);
    }
  };

  const handleUnfollow = async (id: string) => {
    try {
      await followApi.unfollow(id);
      setFollowing((prev) => prev.filter((u) => u.id !== id));
      toast.success("Unfollowed successfully");
    } catch (e) {
      toast.error(extractApiError(e));
    }
  };

  return (
    <>
      {isLoading && <LoadingSpinner />}
      <div className="h-full overflow-auto">
        <div className="mx-auto flex max-w-[1120px] flex-col gap-8 px-5 py-10 sm:px-10">
          <ProfileBanner
            user={user}
            avatarPreview={avatarPreview}
            form={form}
            followers={followers}
            following={following}
            myPublishBlog={myPublishBlog}
            myDraftBlog={myDraftBlog}
            fmtNum={fmtNum}
            onFollowersClick={() => setFollowModal("followers")}
            onFollowingClick={() => setFollowModal("following")}
            onAvatarChange={handleAvatarChange}
          />
          <div className="flex flex-wrap-reverse items-start gap-10">
            <div className="min-w-0 flex-[999_1_520px]">
              <BlogPostsList
                activeTab={activeTab}
                onTabChange={setActiveTab}
                filterPublishBlog={filterPublishBlog}
                filterDraftBlog={filterDraftBlog}
                fmtNum={fmtNum}
                onMarkDelete={setDeletingBlogId}
                onConfirmDelete={handleDeleteBlog}
                onCancelDelete={() => setDeletingBlogId(null)}
                onEditBlog={onEditBlog}
              />
            </div>
            <div className="min-w-0 flex-[1_1_300px] lg:max-w-[360px]">
              <ProfileSettingsForm
                form={form}
                saved={saved}
                onFormChange={(key, value) =>
                  setForm({ ...form, [key]: value })
                }
                onSave={handleSave}
              />
            </div>
          </div>
        </div>
        <FollowModal
          mode={followModal}
          followers={followers}
          following={following}
          onClose={() => setFollowModal(null)}
          onUnfollow={handleUnfollow}
        />
      </div>
    </>
  );
}

export default ProfileContent;
