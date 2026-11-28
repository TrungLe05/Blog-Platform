import axiosClient from "@/shared/api/axiosClient";
import { ApiResponse } from "@/shared/api/types";

/** Reader reports and author appeals (docs/admin-roadmap.md §3.5). */
export const reportApi = {
  report: (blogId: string, category: string, note: string) =>
    axiosClient.post<ApiResponse<void>>(`/blogs/${blogId}/report`, { category, note }),
  appeal: (blogId: string, note: string) =>
    axiosClient.post<ApiResponse<void>>(`/blogs/${blogId}/appeal`, { note }),
};

/** What a reader can pick when reporting a story (backend ReportRequest.category). */
export const REPORT_CATEGORIES = [
  { value: "SPAM", label: "Spam or advertising" },
  { value: "HARASSMENT", label: "Harassment or bullying" },
  { value: "HATE", label: "Hate speech" },
  { value: "SEXUAL", label: "Sexual content" },
  { value: "VIOLENCE", label: "Violence" },
  { value: "SELF_HARM", label: "Self-harm" },
  { value: "ILLEGAL", label: "Illegal activity" },
  { value: "PERSONAL_DATA", label: "Someone's personal data" },
  { value: "OTHER", label: "Something else" },
] as const;

export type ReportCategory = (typeof REPORT_CATEGORIES)[number]["value"];
