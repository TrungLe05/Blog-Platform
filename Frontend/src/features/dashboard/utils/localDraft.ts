/**
 * Copy of the story being written, kept in localStorage so a refresh, a crash or a lost
 * connection never loses text. One entry per user and story ("new" until the first save).
 * The cover image (a File) cannot be stored here; only the text fields and tags are.
 */
export interface LocalDraft {
  title: string;
  summary: string;
  content: string;
  tags: string[];
  savedAt: number;
}

const PREFIX = "codequill-draft";

export const localDraftKey = (userId: string | undefined, blogId: string | null) =>
  `${PREFIX}:${userId ?? "anon"}:${blogId ?? "new"}`;

export function readLocalDraft(key: string): LocalDraft | null {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as LocalDraft;
    return typeof parsed?.content === "string" ? parsed : null;
  } catch {
    return null;
  }
}

export function writeLocalDraft(key: string, draft: Omit<LocalDraft, "savedAt">) {
  try {
    localStorage.setItem(key, JSON.stringify({ ...draft, savedAt: Date.now() }));
  } catch {
    // storage full or blocked: nothing else to do, the server autosave still runs
  }
}

export function clearLocalDraft(key: string) {
  try {
    localStorage.removeItem(key);
  } catch {
    // ignore
  }
}

/** True when the editor holds nothing worth keeping. */
export const isEmptyDraft = (d: Pick<LocalDraft, "title" | "summary" | "content" | "tags">) =>
  !d.title.trim() && !d.summary.trim() && !d.content.replace(/<[^>]+>/g, "").trim() && d.tags.length === 0;

export const sameDraft = (
  a: Pick<LocalDraft, "title" | "summary" | "content" | "tags">,
  b: Pick<LocalDraft, "title" | "summary" | "content" | "tags">,
) => a.title === b.title && a.summary === b.summary && a.content === b.content && a.tags.join("\n") === b.tags.join("\n");
