import { ApiResponse } from "@/shared/api/types";
import axiosClient from "@/shared/api/axiosClient";
import { ConversationResponse } from "@/features/messages/types/message.types";
const conversationApi = {
  getAllConversation: () =>
    axiosClient.get<ApiResponse<ConversationResponse[]>>("/conversations"),
  openConversation: (targetUserId: string) =>
    axiosClient.post<ApiResponse<ConversationResponse>>(
      `/conversations/open?targetUserId=${targetUserId}`,
    ),
};

export default conversationApi;
