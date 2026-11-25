import axiosClient from "@/shared/api/axiosClient";
import { ApiResponse } from "@/shared/api/types";
import { AIFieldType, PrePublishReviewResult } from "@/features/editor/types/editor.types";

const aiApi = {
  generateTitles: (content: string) =>
    axiosClient.post<ApiResponse<string[]>>("/ai/generate-titles", { content }),

  generateSummary: (content: string) =>
    axiosClient.post<ApiResponse<string>>("/ai/generate-summary", { content }),

  rewriteText: (text: string, instruction: string, fieldType: AIFieldType) =>
    axiosClient.post<ApiResponse<string>>("/ai/rewrite", {
      text,
      instruction,
      fieldType,
    }),

  reviewPrePublish: (payload: {
    title: string;
    summary: string;
    content: string;
  }) =>
    axiosClient.post<ApiResponse<PrePublishReviewResult>>(
      "/ai/review-prepublish",
      payload,
    ),
};

export default aiApi;
