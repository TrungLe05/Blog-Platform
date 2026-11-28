import { useState } from "react";
import { ChevronLeft, Info } from "lucide-react";
import { Link } from "react-router-dom";
import Avatar from "@/shared/components/common/Avatar";
import MessageBubble from "./MessageBubble";
import MessageInput from "./MessageInput";
import TypingDots from "./TypingDots";
import MessageSettings from "./MessageSettings";
import {
  ConversationResponse,
  MessageResponse,
  PendingFile,
} from "@/features/messages/types/message.types";

interface Props {
  conv: ConversationResponse;
  messages: MessageResponse[];
  inputText: string;
  isOtherTyping: boolean;
  isSending: boolean;
  userId?: string;
  inputRef: React.RefObject<HTMLInputElement | null>;
  messagesEndRef: React.RefObject<HTMLDivElement | null>;
  scrollContainerRef: React.RefObject<HTMLDivElement | null>;
  isLoadingMore: boolean;
  hasMore: boolean;
  pendingFile: PendingFile | null;
  onInputChange: (e: React.ChangeEvent<HTMLInputElement>) => void;
  onSend: () => void;
  onScroll: () => void;
  onFileSelect: (e: React.ChangeEvent<HTMLInputElement>) => void;
  onClearFile: () => void;
  onImageClick: (url: string) => void;
  onBack: () => void;
}

export default function ChatWindow({
  conv,
  messages,
  inputText,
  isOtherTyping,
  isSending,
  userId,
  inputRef,
  messagesEndRef,
  scrollContainerRef,
  isLoadingMore,
  hasMore,
  pendingFile,
  onInputChange,
  onSend,
  onScroll,
  onFileSelect,
  onClearFile,
  onImageClick,
  onBack
}: Props) {
  // Toggle riêng của ChatWindow — thuần UI, không cần đẩy lên component cha
  const [showSettings, setShowSettings] = useState(false);
  return (
    <div className="relative flex flex-1 flex-col overflow-hidden">
      <div className="flex h-[68px] shrink-0 items-center gap-3 border-b border-border px-3 sm:px-5">
        <button type="button" className="icon-btn sm:hidden" onClick={onBack} aria-label="Back to conversations">
          <ChevronLeft size={20} />
        </button>
        <Link to={`/user/${conv.otherUser.id}`} className="flex min-w-0 flex-1 items-center gap-3">
          <Avatar src={conv.otherUser.avatarUrl} name={conv.otherUser.fullName} className="size-[38px]" textClassName="text-xs" />
          <span className="truncate text-[15px] font-semibold hover:underline">{conv.otherUser.fullName}</span>
        </Link>
        <button
          type="button"
          onClick={() => setShowSettings(true)}
          className="icon-btn"
          aria-label="Conversation info"
          aria-expanded={showSettings}
        >
          <Info size={19} />
        </button>
      </div>

      <div
        ref={scrollContainerRef}
        onScroll={onScroll}
        className="flex flex-1 flex-col overflow-y-auto bg-surface/40 px-4 py-5 sm:px-7"
      >
        {isLoadingMore && <p className="py-2 text-center text-xs text-muted-foreground">Loading earlier messages…</p>}
        {!hasMore && messages.length > 0 && (
          <p className="py-2 text-center text-xs text-muted-foreground">This is the start of your conversation</p>
        )}

        {/* A new chat: say what it is instead of an empty pane (U-5). lastMessage avoids a flash while history loads. */}
        {messages.length === 0 && !conv.lastMessage && !isLoadingMore && (
          <div className="m-auto flex max-w-[320px] flex-col items-center gap-2 py-10 text-center">
            <Avatar src={conv.otherUser.avatarUrl} name={conv.otherUser.fullName} className="mb-1 size-16" textClassName="text-lg" />
            <p className="text-base font-semibold">{conv.otherUser.fullName}</p>
            <p className="text-sm text-muted-foreground">
              You follow each other now. Send the first message to say hello.
            </p>
          </div>
        )}

        {messages.map((msg, idx) => (
          <MessageBubble
            key={msg.id}
            msg={msg}
            isLast={idx === messages.length - 1}
            userId={userId}
            onImageClick={onImageClick}
          />
        ))}

        {isOtherTyping && (
          <div className="mb-2 flex items-center gap-2 text-xs text-muted-foreground">
            <TypingDots />
            {conv.otherUser.fullName.split(" ")[0]} is typing
          </div>
        )}
        <div ref={messagesEndRef} />
      </div>

      <MessageInput
        inputText={inputText}
        isSending={isSending}
        pendingFile={pendingFile}
        inputRef={inputRef}
        onInputChange={onInputChange}
        onSend={onSend}
        onFileSelect={onFileSelect}
        onClearFile={onClearFile}
      />

      <div
        onClick={() => setShowSettings(false)}
        aria-hidden="true"
        className={`absolute inset-0 z-20 bg-black/20 transition-opacity duration-300 ${
          showSettings ? "pointer-events-auto opacity-100" : "pointer-events-none opacity-0"
        }`}
      />

      <aside
        aria-label="Conversation info"
        aria-hidden={!showSettings}
        className={`absolute right-0 top-0 z-30 flex h-full w-full flex-col border-l border-border bg-background shadow-[-8px_0_30px_rgb(0_0_0/0.10)] transition-transform duration-300 ease-in-out sm:w-96 ${
          showSettings ? "translate-x-0" : "translate-x-full"
        }`}
      >
        <div className="flex h-[68px] shrink-0 items-center gap-2 border-b border-border px-3">
          <button type="button" onClick={() => setShowSettings(false)} className="icon-btn" aria-label="Close conversation info">
            <ChevronLeft size={19} />
          </button>
          <p className="text-[15px] font-semibold">Conversation info</p>
        </div>
        <MessageSettings conv={conv} messages={messages} onImageClick={onImageClick} />
      </aside>
    </div>
  );
}
