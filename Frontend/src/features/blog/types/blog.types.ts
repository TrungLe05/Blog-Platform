import { PublicUser } from "@/features/user/types/user.types";

export interface CreateBlogRequest {
  title: string;
  content: string;
  summary: string;
  coverImageUrl: File;
  tags: string[]
}


export interface BlogResponse {
  blogId: string;
  title: string;
  content: string;
  summary?: string;
  coverImageUrl?: string;
  author: PublicUser;
  blogStatus: "PUBLISHED" | "DRAFT" | "SCHEDULED";
  viewCount: number;
  tags: string[];
  createdAt?: string;
  /** ISO-8601 (structured data); createdAt is dd/MM/yyyy for display. */
  publishedAt?: string;
  updatedAt?: string;
  likeCount: number;
  likedByCurrentUser: boolean;
  /** Author only (admin-roadmap §3.5): NONE, PENDING, FLAGGED, HIDDEN or CLEARED. */
  moderationState?: "NONE" | "PENDING" | "FLAGGED" | "HIDDEN" | "CLEARED" | null;
}

export interface TagResponse{
  tag: string
  /** null for tags writers added themselves */
  groupName: string | null
}

export interface TagSuggestion {
  tag: string;
  groupName: string | null;
  /** published stories using the tag */
  postCount: number;
}

export interface TagStatsResponse{
    tag:string;
    count: number
}
