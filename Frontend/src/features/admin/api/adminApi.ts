import axiosClient from "@/shared/api/axiosClient";
import { ApiResponse } from "@/shared/api/types";
import { PagedResponse } from "@/features/user/api/userApi";
import {
  AccountStatus,
  AdminStats,
  AdminUser,
  AiPrompt,
  AiPromptHistoryEntry,
  AuditLogEntry,
  BlogReview,
  MetricsQuery,
  ModerationReport,
  ReportSource,
  SystemMetrics,
} from "@/features/admin/types/admin.types";

/** /admin/** (docs/admin-roadmap.md). Every call needs an ADMIN with two-factor authentication on. */
export const adminApi = {
  stats: () => axiosClient.get<ApiResponse<AdminStats>>("/admin/stats"),
  /** System metrics sampled in the app (last 24 h since the restart); Grafana keeps the long history. */
  metrics: (params: MetricsQuery) => axiosClient.get<ApiResponse<SystemMetrics>>("/admin/metrics", { params }),

  // users
  users: (params: { q?: string; status?: AccountStatus; page?: number; size?: number }) =>
    axiosClient.get<ApiResponse<PagedResponse<AdminUser>>>("/admin/users", { params }),
  warn: (userId: string, reason: string) =>
    axiosClient.post<ApiResponse<AdminUser>>(`/admin/users/${userId}/warn`, { reason }),
  suspend: (userId: string, reason: string, days: number | null) =>
    axiosClient.post<ApiResponse<AdminUser>>(`/admin/users/${userId}/suspend`, { reason, days }),
  reactivate: (userId: string, reason: string) =>
    axiosClient.post<ApiResponse<AdminUser>>(`/admin/users/${userId}/reactivate`, { reason }),

  // moderation
  reports: (params: { status?: "OPEN" | "RESOLVED"; source?: ReportSource; page?: number; size?: number }) =>
    axiosClient.get<ApiResponse<PagedResponse<ModerationReport>>>("/admin/moderation/reports", { params }),
  review: (blogId: string) => axiosClient.get<ApiResponse<BlogReview>>(`/admin/moderation/blogs/${blogId}`),
  decide: (blogId: string, action: "CLEAR" | "HIDE", note: string) =>
    axiosClient.post<ApiResponse<BlogReview>>(`/admin/moderation/blogs/${blogId}/decision`, { action, note }),

  // prompts
  prompts: () => axiosClient.get<ApiResponse<AiPrompt[]>>("/admin/ai-prompts"),
  savePrompt: (key: string, content: string, version: number | null) =>
    axiosClient.put<ApiResponse<AiPrompt>>(`/admin/ai-prompts/${key}`, { content, version }),
  resetPrompt: (key: string) => axiosClient.post<ApiResponse<AiPrompt>>(`/admin/ai-prompts/${key}/reset`),
  promptHistory: (key: string) =>
    axiosClient.get<ApiResponse<AiPromptHistoryEntry[]>>(`/admin/ai-prompts/${key}/history`),
  restorePrompt: (key: string, historyId: string) =>
    axiosClient.post<ApiResponse<AiPrompt>>(`/admin/ai-prompts/${key}/history/${historyId}/restore`),
  previewPrompt: (
    key: string,
    body: { content: string; sampleText: string; title?: string; summary?: string; fieldType?: string },
  ) => axiosClient.post<ApiResponse<unknown>>(`/admin/ai-prompts/${key}/preview`, body),

  // audit log
  auditLog: (page = 0, size = 30) =>
    axiosClient.get<ApiResponse<PagedResponse<AuditLogEntry>>>("/admin/audit-log", { params: { page, size } }),
};

