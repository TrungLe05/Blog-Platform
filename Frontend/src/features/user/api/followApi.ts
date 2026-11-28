import { ApiResponse } from "@/shared/api/types";
import axiosClient from "@/shared/api/axiosClient";
import { PublicUser } from "@/features/user/types/user.types";

const followApi = {
  follow: (id: string) => axiosClient.post(`/follows/${id}`),
  unfollow: (id: string) => axiosClient.delete(`/follows/${id}`),
  getFollowers: () =>
    axiosClient.get<ApiResponse<PublicUser[]>>("/follows/followers"),
  getFollowing: () =>
    axiosClient.get<ApiResponse<PublicUser[]>>("/follows/following"),
};

export default followApi;
