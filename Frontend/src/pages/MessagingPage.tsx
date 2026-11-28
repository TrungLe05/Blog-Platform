import Header from "@/app/layouts/Header";
import { useState, useEffect, useRef, useCallback, useMemo } from "react";
import { useNavigate, useLocation } from "react-router-dom";
import {  MessageCircle } from "lucide-react";
import useAuthStore from "@/features/auth/stores/authStore";
import { toast } from "sonner";
import LoadingSpinner from "@/shared/components/common/LoadingSpinner";
import useWebSocketStore from "@/shared/realtime/websocketStore";
import messageApi from "@/features/messages/api/messageApi";

import { useConversations } from "@/features/messages/hooks/useConversations";
import { useMessages } from "@/features/messages/hooks/useMessages";
import { useFileUpload } from "@/features/messages/hooks/useFileUpload";
import { useChatSocket } from "@/features/messages/hooks/useChatSocket";

import ChatWindow from "@/features/messages/components/ChatWindow";
import ImageLightbox from "@/features/messages/components/ImageLightbox";
import ConversationList from "@/features/messages/components/ConversationList";
import { ConversationResponse } from "@/features/messages/types/message.types";
import { useSeo } from "@/shared/lib/seo";

export default function MessagingPage() {
  useSeo({ title: "Messages", noindex: true });
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const location = useLocation();

  const [selectedConv, setSelectedConv] = useState<ConversationResponse | null>(
    null,
  );
  const [inputText, setInputText] = useState("");
  const [isOtherTyping, setIsOtherTyping] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [searchQuery, setSearchQuery] = useState("");
  const [lightbox, setLightbox] = useState<{
    images: { url: string; fileName?: string }[];
    currentIndex: number;
  } | null>(null);
  // Mobile: "list" | "chat" — quyết định panel nào hiển thị
  const [mobilePanel, setMobilePanel] = useState<"list" | "chat">("list");

  const selectedConvRef = useRef<ConversationResponse | null>(null);
  const stopTypingTimeoutRef = useRef<ReturnType<typeof setTimeout> | null>(
    null,
  );
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const isInitialLoad = useRef(true);

  const { sendTyping, setCurrentConversationId } = useWebSocketStore();

  const {
    conversations,
    isLoading,
    updateConversationFromPayload,
    markConversationAsRead,
    updateLastMessage,
  } = useConversations();

  const {
    messages,
    hasMore,
    isLoadingMore,
    isLoadingMoreRef,
    prevMessageCountRef,
    scrollContainerRef,
    loadMessages,
    loadMore,
    appendMessage,
    replaceOptimistic,
    removeOptimistic,
    markAllAsRead,
  } = useMessages();

  const { pendingFile, handleFileSelect, clearFile } = useFileUpload();

  useEffect(() => {
    selectedConvRef.current = selectedConv;
  }, [selectedConv]);
  useEffect(() => () => setCurrentConversationId(null), []);

  // Scroll to bottom on new messages
  useEffect(() => {
    if (messages.length === 0 || isLoadingMoreRef.current) return;
    const prevCount = prevMessageCountRef.current;
    prevMessageCountRef.current = messages.length;
    if (messages.length > prevCount) {
      messagesEndRef.current?.scrollIntoView({
        behavior: isInitialLoad.current ? "instant" : "smooth",
      });
      isInitialLoad.current = false;
    }
  }, [messages]);

  useEffect(() => {
    if (isLoadingMoreRef.current) return;
    const container = scrollContainerRef.current;
    if (!container) return;
    const distanceFromBottom =
      container.scrollHeight - container.scrollTop - container.clientHeight;
    if (distanceFromBottom < 200)
      messagesEndRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [isOtherTyping]);

  // Auto-focus from notification
  useEffect(() => {
    // from a notification: a conversation id (NEW_MESSAGE) or the other user's id (CHAT_UNLOCKED)
    const focusId = location.state?.focusConversationId as string | undefined;
    const focusUserId = location.state?.focusUserId as string | undefined;
    if ((!focusId && !focusUserId) || conversations.length === 0) return;
    const target = conversations.find((c) =>
      focusId ? c.id === focusId : c.otherUser.id === focusUserId,
    );
    if (target) {
      handleSelectConv(target);
      // Xoá state của React Router để useEffect không bị trigger lại khi conversations thay đổi
      navigate(location.pathname, { replace: true, state: {} });
    }
  }, [location.state, conversations, navigate]);

  useChatSocket({
    selectedConvRef,
    appendMessage,
    markAllAsRead: () => markAllAsRead(user?.id ?? ""),
    updateConversationFromPayload,
    setIsOtherTyping,
    userId: user?.id,
  });

  const handleSelectConv = useCallback(async (conv: ConversationResponse) => {
    isInitialLoad.current = true;
    setCurrentConversationId(conv.id);
    setSelectedConv(conv);
    setIsOtherTyping(false);
    markConversationAsRead(conv.id);
    setMobilePanel("chat"); // chuyển sang chat panel trên mobile
    try {
      await loadMessages(conv.id);
    } catch {
      toast.error("Could not load messages");
    }
    inputRef.current?.focus();
  }, []);

  const handleScroll = useCallback(() => {
    const container = scrollContainerRef.current;
    if (!container || !selectedConv) return;
    if (container.scrollTop < 100) loadMore(selectedConv.id);
  }, [selectedConv, loadMore]);

  const handleSend = async () => {
    if (!inputText.trim() && !pendingFile) return;
    if (!selectedConv || isSending) return;

    const content = inputText.trim();
    setInputText("");
    setIsSending(true);
    sendTyping(selectedConv.id, selectedConv.otherUser.id, false);

    const capturedFile = pendingFile;
    if (capturedFile) clearFile();

    const type: "TEXT" | "IMAGE" | "FILE" = capturedFile
      ? capturedFile.isImage
        ? "IMAGE"
        : "FILE"
      : "TEXT";

    // Tạo url tạm ngay trên máy để hiển thị preview trong lúc upload
    const localPreviewUrl = capturedFile
      ? URL.createObjectURL(capturedFile.file)
      : undefined;

    const optimisticId = `optimistic-${Date.now()}`;

    // 1. Hiện bubble ngay lập tức, kèm cờ isUploading — spinner sẽ dựa vào cờ này
    appendMessage({
      id: optimisticId,
      conversationId: selectedConv.id,
      senderId: user?.id ?? "",
      senderName: user?.fullName ?? "",
      senderAvatar: user?.avatarUrl ?? "",
      content: content || "",
      type,
      fileUrl: localPreviewUrl,
      fileName: capturedFile?.file.name,
      fileSize: capturedFile?.file.size,
      isRead: false,
      createdAt: new Date().toISOString(),
      isUploading: !!capturedFile,
    });

    try {
      let fileData:
        | { fileUrl: string; fileName: string; fileSize: number }
        | undefined;

      // 2. Upload chạy nền — bubble vẫn đang hiện ảnh preview + spinner
      if (capturedFile) {
        const { data: uploadRes } = await messageApi.uploadChatFile(
          capturedFile.file,
          selectedConv.id,
        );
        fileData = {
          fileUrl: uploadRes.result.url,
          fileName: uploadRes.result.fileName,
          fileSize: uploadRes.result.fileSize,
        };
      }

      const { data } = await messageApi.sendMessage(
        selectedConv.id,
        content,
        type,
        fileData,
      );

      // 3. Thay optimistic bằng message thật từ server (đã có fileUrl thật, isUploading không còn true)
      replaceOptimistic(optimisticId, data.result);
      updateLastMessage(
        selectedConv.id,
        type === "IMAGE"
          ? "Sent an image"
          : type === "FILE"
            ? `File: ${fileData?.fileName}`
            : content,
        data.result.createdAt,
        user?.id ?? "",
      );
    } catch {
      toast.error("Could not send the message");
      removeOptimistic(optimisticId);
    } finally {
      if (localPreviewUrl) URL.revokeObjectURL(localPreviewUrl);
      setIsSending(false);
    }
  };

  const handleInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setInputText(e.target.value);
    if (!selectedConv) return;
    sendTyping(selectedConv.id, selectedConv.otherUser.id, true);
    if (stopTypingTimeoutRef.current)
      clearTimeout(stopTypingTimeoutRef.current);
    stopTypingTimeoutRef.current = setTimeout(() => {
      sendTyping(selectedConv.id, selectedConv.otherUser.id, false);
    }, 2000);
  };

  const conversationImages = useMemo(
    () =>
      messages
        .filter((m) => m.type === "IMAGE" && m.fileUrl)
        .map((m) => ({ url: m.fileUrl!, fileName: m.fileName })),
    [messages],
  );

  const handleOpenLightbox = useCallback(
    (fileUrl: string) => {
      const index = conversationImages.findIndex((img) => img.url === fileUrl);
      if (index !== -1)
        setLightbox({ images: conversationImages, currentIndex: index });
    },
    [conversationImages],
  );

  const filteredConvs = conversations.filter((c) => {
    const q = searchQuery.toLowerCase();
    return c.otherUser.fullName.toLowerCase().includes(q);
  });

  return (
    <>
      {isLoading && <LoadingSpinner />}
      <style>{`@keyframes typingBounce { 0%,60%,100%{transform:translateY(0);opacity:0.5} 30%{transform:translateY(-6px);opacity:1} }`}</style>
      <div className="flex h-dvh flex-col bg-background text-foreground">
        <Header />
        <div className="flex min-h-0 flex-1 overflow-hidden">
          {/* List: full width on mobile until a conversation is open; fixed sidebar from sm up */}
          <div
            className={`shrink-0 flex-col border-r border-border sm:flex sm:w-80 lg:w-[360px] ${
              mobilePanel === "list" ? "flex w-full" : "hidden"
            }`}
          >
            <ConversationList
              conversations={filteredConvs}
              selectedConv={selectedConv}
              searchQuery={searchQuery}
              userId={user?.id}
              onSelect={handleSelectConv}
              onSearch={setSearchQuery}
            />
          </div>

          <div className={`min-w-0 flex-1 flex-col overflow-hidden ${mobilePanel === "chat" ? "flex" : "hidden sm:flex"}`}>
            {selectedConv ? (
              <ChatWindow
                conv={selectedConv}
                messages={messages}
                inputText={inputText}
                isOtherTyping={isOtherTyping}
                isSending={isSending}
                userId={user?.id}
                inputRef={inputRef}
                messagesEndRef={messagesEndRef}
                scrollContainerRef={scrollContainerRef}
                isLoadingMore={isLoadingMore}
                hasMore={hasMore}
                pendingFile={pendingFile}
                onInputChange={handleInputChange}
                onSend={handleSend}
                onScroll={handleScroll}
                onFileSelect={handleFileSelect}
                onClearFile={clearFile}
                onImageClick={handleOpenLightbox}
                onBack={() => {
                  setSelectedConv(null);
                  setMobilePanel("list");
                }}
              />
            ) : (
              <div className="hidden flex-1 flex-col items-center justify-center gap-3 bg-surface/40 text-center sm:flex">
                <span className="flex size-14 items-center justify-center rounded-2xl bg-brand-soft text-brand">
                  <MessageCircle size={26} />
                </span>
                <p className="text-base font-semibold">Your messages</p>
                <p className="max-w-xs text-sm text-muted-foreground">
                  Pick a conversation. Chat opens with writers who follow you back.
                </p>
              </div>
            )}
          </div>
        </div>
      </div>

      {lightbox && (
        <ImageLightbox
          images={lightbox.images}
          currentIndex={lightbox.currentIndex}
          onClose={() => setLightbox(null)}
          onNavigate={(idx) =>
            setLightbox((prev) =>
              prev ? { ...prev, currentIndex: idx } : null,
            )
          }
        />
      )}
    </>
  );
}
