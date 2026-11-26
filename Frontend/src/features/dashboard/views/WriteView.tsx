import { useState, useRef, useEffect } from "react";
import { useSearchParams } from "react-router-dom";
import { Eye, PenLine, ImagePlus, X, FilePlus2 } from "lucide-react";
import { toast } from "sonner";
import blogApi from "@/features/blog/api/blogApi";
import { RichEditor } from "@/features/editor/components/RichEditor";
import { AIEditableField } from "@/features/editor/components/AIEditableField";
import { AIPrePublishReviewPanel } from "@/features/editor/components/AIPrePublishReviewPanel";
import { usePrePublishReview } from "@/features/editor/hooks/usePrePublishReview";
import { extractApiError } from "@/shared/api/apiError";
import { validateCreateBlog, validateUpdateBlog } from "@/features/blog/utils/blogValidation";
import {
  FULL_AI_ACTIONS,
  TITLE_AI_ACTIONS,
} from "@/features/editor/constants/aiActions";
import { TagResponse } from "@/features/blog/types/blog.types";
import { sanitizeHtml } from "@/shared/lib/sanitizeHtml";

const emptyState = { title: "", summary: "", content: "", coverImageUrl: "" };

export function WriteView() {
  // ── 1. State giờ nằm hẳn ở đây, không nhận từ props nữa ──
  const [searchParams, setSearchParams] = useSearchParams();
  const editId = searchParams.get("editId");

  const [activeTab, setActiveTab] = useState<"write" | "preview">("write");
  const [title, setTitle] = useState(emptyState.title);
  const [summary, setSummary] = useState(emptyState.summary);
  const [content, setContent] = useState(emptyState.content);
  const [, setCoverImageUrl] = useState(emptyState.coverImageUrl);
  const [coverImageFile, setCoverImageFile] = useState<File | null>(null);
  const [tags, setTags] = useState<string[]>([]);
  const [editingBlogId, setEditingBlogId] = useState<string | null>(null);
  const [isDraftSaving, setIsDraftSaving] = useState(false);
  const [isPublishSaving, setIsPublishSaving] = useState(false);
  const [isLoadingBlog, setIsLoadingBlog] = useState(false);

  const [tagsData, setTagsData] = useState<TagResponse[] | null>([]);
  const [selectedGroup, setSelectedGroup] = useState("");
  const [selectedTagInGroup, setSelectedTagInGroup] = useState("");
  const [coverImagePreview, setCoverImagePreview] = useState<string | null>(
    null,
  );
  const fileInputRef = useRef<HTMLInputElement>(null);
  const wordCount = content.split(/\s+/).filter(Boolean).length;

  const prePublishReview = usePrePublishReview();

  // ── 2. Load danh sách tag (giữ nguyên logic cũ) ──
  useEffect(() => {
    blogApi
      .getAllTag()
      .then(({ data }) => setTagsData(data.result))
      .catch(console.error);
  }, []);

  // ── 3. QUAN TRỌNG: tự load bài viết khi URL có ?editId=... ──
  // (thay thế hoàn toàn cho handleEditBlog trước đây nằm ở DashboardPage)
  useEffect(() => {
    if (!editId || editId === editingBlogId) return;
    setIsLoadingBlog(true);
    blogApi
      .getBlogDetailById(editId)
      .then(({ data }) => {
        const blog = data.result;
        setTitle(blog.title ?? "");
        setSummary(blog.summary ?? "");
        setContent(blog.content ?? "");
        setCoverImageUrl(blog?.coverImageUrl ?? "");
        setCoverImagePreview(blog?.coverImageUrl ?? null);
        setCoverImageFile(null);
        setTags(blog.tags ?? []);
        setEditingBlogId(editId);
      })
      .catch((e) => console.error(e))
      .finally(() => setIsLoadingBlog(false));
  }, [editId, editingBlogId]);

  // ── 4. Reset form dùng chung cho: publish xong / save draft lần đầu / bấm New Post ──
  const resetForm = () => {
    setTitle(emptyState.title);
    setSummary(emptyState.summary);
    setContent(emptyState.content);
    setCoverImageUrl(emptyState.coverImageUrl);
    setCoverImageFile(null);
    setCoverImagePreview(null);
    setTags([]);
    setEditingBlogId(null);
    const next = new URLSearchParams(searchParams);
    next.delete("editId");
    setSearchParams(next, { replace: true });
  };

  const handleNewPost = () => {
    if (!editingBlogId) return;
    toast("Discard current edits?", {
      description: "You are currently editing a post.",
      action: { label: "Confirm", onClick: resetForm },
      cancel: { label: "Cancel", onClick: () => {} },
    });
  };

  const handleCoverUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    if (f) {
      setCoverImagePreview(URL.createObjectURL(f));
      setCoverImageFile(f);
    }
  };

  const handleRemoveCover = () => {
    setCoverImagePreview(null);
    setCoverImageFile(null);
    setCoverImageUrl("");
  };

  const removeTag = (t: string) => setTags(tags.filter((tag) => tag !== t));

  const groupedTags = tagsData?.reduce(
    (acc, item) => {
      if (!acc[item.groupName]) acc[item.groupName] = [];
      acc[item.groupName].push(item.tag);
      return acc;
    },
    {} as Record<string, string[]>,
  );

  const runValidation = (forPublish: boolean) =>
    editingBlogId
      ? validateUpdateBlog({
          title,
          summary,
          content,
          coverImage: coverImageFile,
        })
      : validateCreateBlog({
          title,
          summary,
          content,
          tags,
          coverImage: coverImageFile,
          requireCover: forPublish,
        });

  // ── 5. Copy nguyên 3 hàm này từ DashboardPage cũ, chỉ đổi tagsSelection → tags ──
  const handleSaveDraft = async () => {
    const errors = runValidation(false);
    if (errors.length > 0) {
      errors.forEach((e) => toast.error(e.message));
      return;
    }
    setIsDraftSaving(true);
    try {
      if (editingBlogId) {
        await blogApi.updateDraft(editingBlogId, {
          title,
          summary,
          content,
          tags,
          coverImage: coverImageFile,
        });
        toast.success("Draft updated successfully");
      } else {
        const { data } = await blogApi.saveDraft({
          title,
          summary,
          content,
          tags,
          coverImage: coverImageFile,
        });
        setEditingBlogId(data.result.blogId);
        toast.success("Draft saved successfully");
        resetForm();
      }
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setIsDraftSaving(false);
    }
  };

  const doPublish = async () => {
    setIsPublishSaving(true);
    try {
      if (editingBlogId) {
        await blogApi.updateDraft(editingBlogId, {
          title,
          summary,
          content,
          tags,
          coverImage: coverImageFile,
        });
        await blogApi.publishBlog(editingBlogId);
      } else {
        await blogApi.saveAndPublishBlog({
          title,
          summary,
          content,
          tags,
          coverImage: coverImageFile,
        });
      }
      toast.success("Blog published successfully!");
      resetForm();
    } catch (e) {
      toast.error(extractApiError(e));
    } finally {
      setIsPublishSaving(false);
    }
  };

  const handlePublishBlog = () => {
    const errors = runValidation(true);
    if (errors.length > 0) {
      errors.forEach((e) => toast.error(e.message));
      return;
    }
    toast("Ready to publish?", {
      description:
        "You can let AI check readability, SEO and engagement first, or publish right away.",
      action: {
        label: "AI Review",
        onClick: () => prePublishReview.runReview({ title, summary, content }),
      },
      cancel: { label: "Publish Now", onClick: () => doPublish() },
    });
  };

  return (
    <div className="flex h-full flex-col">
      <div className="flex shrink-0 flex-wrap items-center gap-3 border-b border-border px-4 sm:px-8">
        <div className="tabs border-0" role="tablist" aria-label="Editor mode">
          {(["write", "preview"] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              role="tab"
              aria-selected={activeTab === tab}
              onClick={() => setActiveTab(tab)}
              className="tab flex items-center gap-2 py-4"
            >
              {tab === "write" ? <PenLine size={15} /> : <Eye size={15} />}
              {tab === "write" ? "Write" : "Preview"}
            </button>
          ))}
        </div>
        <span className="hidden text-sm text-muted-foreground sm:inline">
          {isLoadingBlog ? "Loading post…" : editingBlogId ? "Editing draft" : "New story"}
        </span>
        <div className="ml-auto flex items-center gap-2 py-2.5">
          {editingBlogId && (
            <button type="button" onClick={handleNewPost} className="btn btn-ghost btn-sm">
              <FilePlus2 size={15} /> New
            </button>
          )}
          <button type="button" className="btn btn-outline btn-sm" onClick={handleSaveDraft} disabled={isDraftSaving}>
            {isDraftSaving ? "Saving…" : "Save draft"}
          </button>
          <button type="button" className="btn btn-brand btn-sm" onClick={handlePublishBlog} disabled={isPublishSaving}>
            {isPublishSaving ? "Publishing…" : "Publish"}
          </button>
        </div>
      </div>

      <div className="flex-1 overflow-auto">
        {activeTab === "write" && (
          <div className="mx-auto flex max-w-[760px] flex-col gap-6 px-5 py-8 sm:px-8 sm:py-10">
            {!coverImagePreview ? (
              <button
                type="button"
                className="flex h-44 flex-col items-center justify-center gap-2 rounded-lg border border-dashed border-subtle-foreground/50 bg-surface/50 px-4 text-sm text-muted-foreground transition-colors hover:bg-surface sm:h-52"
                onClick={() => fileInputRef.current?.click()}
              >
                <ImagePlus size={22} strokeWidth={1.6} />
                Add a cover image
                <span className="text-xs text-subtle-foreground">
                  Optional for drafts, required to publish · 1200 × 630px
                </span>
              </button>
            ) : (
              <div className="relative overflow-hidden rounded-lg">
                <img src={coverImagePreview} alt="Cover preview" className="h-52 w-full object-cover sm:h-80" />
                <div className="absolute right-3 top-3 flex gap-2">
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    className="btn btn-outline btn-sm bg-background/90"
                  >
                    Change
                  </button>
                  <button
                    type="button"
                    onClick={handleRemoveCover}
                    aria-label="Remove cover image"
                    className="flex size-[34px] items-center justify-center rounded-full bg-background/90 text-foreground transition-colors hover:bg-background"
                  >
                    <X size={16} />
                  </button>
                </div>
              </div>
            )}
            <input type="file" ref={fileInputRef} accept="image/*" onChange={handleCoverUpload} className="hidden" />

            <div className="flex flex-col gap-1">
              <AIEditableField
                as="input"
                fieldType="title"
                value={title}
                onChange={setTitle}
                availableActions={TITLE_AI_ACTIONS}
                placeholder="Title"
                className="w-full bg-transparent font-serif text-[clamp(28px,4vw,40px)] font-bold leading-tight tracking-tight outline-none placeholder:text-subtle-foreground focus-visible:outline-none"
                maxLength={120}
              />
              <p className="text-right text-xs text-subtle-foreground">
                {title.length}/120 · select text to rewrite with AI
              </p>
            </div>

            <div className="flex flex-col gap-1">
              <AIEditableField
                as="textarea"
                fieldType="summary"
                value={summary}
                onChange={setSummary}
                availableActions={FULL_AI_ACTIONS}
                placeholder="Add a short summary readers see in the feed…"
                className="w-full resize-none bg-transparent text-xl leading-snug text-muted-foreground outline-none placeholder:text-subtle-foreground focus-visible:outline-none"
                rows={2}
                maxLength={300}
              />
              <p className={`text-right text-xs ${summary.length > 200 ? "text-danger" : "text-subtle-foreground"}`}>
                {summary.length}/200
              </p>
            </div>

            <div className="flex flex-col gap-3">
              <div className="flex flex-wrap items-center gap-2">
                {tags.map((tag) => (
                  <span key={tag} className="chip py-1.5 pr-1.5">
                    {tag}
                    <button
                      type="button"
                      onClick={() => removeTag(tag)}
                      aria-label={"Remove tag " + tag}
                      className="flex size-5 items-center justify-center rounded-full text-muted-foreground hover:bg-surface-strong hover:text-foreground"
                    >
                      <X size={12} />
                    </button>
                  </span>
                ))}
                {tags.length >= 5 && <span className="text-xs text-muted-foreground">Up to 5 tags</span>}
              </div>
              {tags.length < 5 && (
                <div className="flex flex-col gap-2 sm:flex-row">
                  <select
                    aria-label="Tag group"
                    className="input h-10 sm:w-56"
                    value={selectedGroup}
                    onChange={(e) => {
                      setSelectedGroup(e.target.value);
                      setSelectedTagInGroup("");
                    }}
                  >
                    <option value="">Add a tag: choose a group</option>
                    {groupedTags &&
                      Object.keys(groupedTags).map((g) => (
                        <option key={g} value={g}>
                          {g}
                        </option>
                      ))}
                  </select>
                  <select
                    aria-label="Tag"
                    className="input h-10 sm:w-56"
                    disabled={!selectedGroup}
                    value={selectedTagInGroup}
                    onChange={(e) => {
                      const tag = e.target.value;
                      if (!tag) return;
                      if (!tags.includes(tag) && tags.length < 5) setTags([...tags, tag]);
                      setSelectedTagInGroup("");
                    }}
                  >
                    <option value="">Choose a tag</option>
                    {(groupedTags?.[selectedGroup] ?? []).map((tag: string) => (
                      <option key={tag} value={tag} disabled={tags.includes(tag)}>
                        {tag}
                      </option>
                    ))}
                  </select>
                </div>
              )}
            </div>

            <RichEditor content={content} onChange={setContent} />

            <p className="text-xs text-muted-foreground">
              {wordCount} words · about {Math.max(1, Math.ceil(wordCount / 220))} min read
            </p>
          </div>
        )}

        {activeTab === "preview" && (
          <article className="mx-auto flex max-w-[728px] flex-col gap-6 px-6 py-12">
            <h1 className="font-serif text-[clamp(30px,5vw,42px)] font-bold leading-[1.18] tracking-tight">
              {title || "Untitled story"}
            </h1>
            {summary && <p className="text-xl leading-snug text-muted-foreground">{summary}</p>}
            {coverImagePreview && <img src={coverImagePreview} alt="" className="w-full rounded object-cover" />}
            {content ? (
              <div className="prose-content" dangerouslySetInnerHTML={{ __html: sanitizeHtml(content) }} />
            ) : (
              <p className="text-muted-foreground">Start writing to see the preview.</p>
            )}
          </article>
        )}
      </div>

      <AIPrePublishReviewPanel
        open={prePublishReview.state.open}
        isLoading={prePublishReview.state.isLoading}
        result={prePublishReview.state.result}
        onEditMore={prePublishReview.close}
        onPublishAnyway={() => {
          prePublishReview.close();
          doPublish();
        }}
      />
    </div>
  );
}

export default WriteView;
