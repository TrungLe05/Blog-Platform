/** Types of the admin API (docs/admin-roadmap.md). */

export type AccountStatus = "ACTIVE" | "WARNED" | "SUSPENDED";

export interface AdminUser {
  id: string;
  email: string;
  fullName: string;
  avatarUrl: string | null;
  role: "USER" | "ADMIN";
  provider: string;
  status: AccountStatus;
  statusReason: string | null;
  suspendedUntil: string | null;
  emailVerified: boolean;
  twoFactorEnabled: boolean;
  createdAt: string;
  publishedCount: number;
  hiddenCount: number;
}

export interface DayCount {
  day: string;
  count: number;
}

export interface AdminStats {
  usersTotal: number;
  usersNew7d: number;
  usersWarned: number;
  usersSuspended: number;
  blogsPublished: number;
  blogsPublished7d: number;
  blogsFlagged: number;
  blogsHidden: number;
  blogsPending: number;
  reportsOpen: number;
  userReports7d: number;
  aiRequests: number;
  aiErrors: number;
  aiMeanSeconds: number;
  signups: DayCount[];
  publications: DayCount[];
  grafanaUrl: string | null;
}

export type ReportSource = "AI" | "USER_REPORT" | "APPEAL";
export type ModerationState = "NONE" | "PENDING" | "FLAGGED" | "HIDDEN" | "CLEARED";

export interface ModerationReport {
  id: string;
  blogId: string;
  blogTitle: string;
  blogModerationState: ModerationState;
  authorId: string;
  authorName: string;
  source: ReportSource;
  verdict: "OK" | "REVIEW" | "BLOCK" | null;
  categories: string[];
  confidence: number | null;
  evidence: string | null;
  reason: string | null;
  model: string | null;
  promptVersion: number | null;
  reporterId: string | null;
  status: "OPEN" | "RESOLVED";
  resolution: "KEEP" | "HIDE" | "RESTORE" | null;
  resolutionNote: string | null;
  resolvedAt: string | null;
  createdAt: string;
}

export interface BlogReview {
  blogId: string;
  title: string;
  summary: string | null;
  content: string;
  coverImageUrl: string | null;
  status: "DRAFT" | "PUBLISHED";
  moderationState: ModerationState;
  updatedAt: string;
  authorId: string;
  authorName: string;
  authorEmail: string;
  authorStatus: AccountStatus;
  reports: ModerationReport[];
}

export interface AiPrompt {
  key: string;
  description: string;
  content: string;
  defaultContent: string;
  customized: boolean;
  /** Send back on save; null while the default is in force. */
  version: number | null;
  updatedBy: string | null;
  updatedAt: string | null;
  /** Appended by the server after the guidance; read only. */
  contract: string;
}

export interface AiPromptHistoryEntry {
  id: string;
  content: string;
  updatedBy: string | null;
  createdAt: string;
}

export interface AuditLogEntry {
  id: string;
  adminId: string | null;
  action: string;
  targetType: string | null;
  targetId: string | null;
  details: string | null;
  createdAt: string;
}

/** Backend ErrorCode.ADMIN_2FA_REQUIRED */
export const ADMIN_2FA_REQUIRED = 1009;

