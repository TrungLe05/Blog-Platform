import axiosClient from "@/shared/api/axiosClient";
import { updateUserRequest } from "@/features/auth/types/auth.types";
import { ApiResponse } from "@/shared/api/types";
import { PublicUser, User } from "@/features/user/types/user.types";

export interface PagedResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
}

export const userApi = {
  getMe: () => axiosClient.get<ApiResponse<User>>("/auth/me"),
  updateMe: (data: updateUserRequest) => {
    const formData = new FormData();

    // send an empty name too, so the server rejects it instead of silently keeping the old one (M-4)
    if (data.fullName !== undefined) formData.append("fullName", data.fullName);
    if (data.avatarUrl instanceof File)
      formData.append("avatarUrl", data.avatarUrl);

    return axiosClient.put<ApiResponse<User>>("/auth/me", formData, {
      headers: { "Content-Type": "multipart/form-data" },
    });
  },
  getUserById: (userId: string) =>
    axiosClient.get<ApiResponse<PublicUser>>(`/users/${userId}`),
  /**
   * Tìm kiếm user theo keyword với phân trang, thực hiện server-side.
   * Gọi sau khi user ngừng gõ (debounce 300ms ở hook).
   */
  searchUsers: (keyword: string, page = 0, size = 8) => {
    return axiosClient.get<ApiResponse<PagedResponse<PublicUser>>>("/users/search", {
      params: { keyword, page, size },
    });
  },
};
