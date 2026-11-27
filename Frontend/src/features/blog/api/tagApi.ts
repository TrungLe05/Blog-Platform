import { ApiResponse } from "@/shared/api/types";
import axiosClient from "@/shared/api/axiosClient";
import { TagStatsResponse, TagSuggestion } from "@/features/blog/types/blog.types";
const tagApi = {
  getTopTagsByViews: (limit = 10) =>
    axiosClient.get<ApiResponse<TagStatsResponse[]>>("/tags/top-views", {
      params: { limit },
    }),

  getTopTagsByLikes: (limit = 10) =>
    axiosClient.get<ApiResponse<TagStatsResponse[]>>("/tags/top-likes", {
      params: { limit },
    }),
  /** Autocomplete for the tag field; an empty query returns popular tags. */
  suggest: (q: string, limit = 8, signal?: AbortSignal) =>
    axiosClient.get<ApiResponse<TagSuggestion[]>>("/tags/suggest", {
      params: { q, limit },
      signal,
    }),
  getTrendingGroups: (limit = 3) =>
    axiosClient.get<ApiResponse<TagStatsResponse[]>>("/tags/trending-groups", {
      params: { limit },
    }),
};

export default tagApi;
