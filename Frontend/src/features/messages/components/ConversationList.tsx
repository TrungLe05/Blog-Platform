import { Search } from "lucide-react";
import ConversationItem from "./ConversationItem";
import { ConversationResponse } from "@/features/messages/types/message.types";

interface Props {
  conversations: ConversationResponse[];
  selectedConv: ConversationResponse | null;
  searchQuery: string;
  userId?: string;
  onSelect: (c: ConversationResponse) => void;
  onSearch: (q: string) => void;
}

export default function ConversationList({ conversations, selectedConv, searchQuery, userId, onSelect, onSearch }: Props) {
  return (
    <div className="flex h-full flex-1 flex-col overflow-hidden">
      <div className="flex flex-col gap-3.5 px-5 pb-3 pt-5">
        <h1 className="text-[22px] font-bold">Messages</h1>
        <label className="flex h-10 items-center gap-2 rounded-full bg-surface px-3.5 text-muted-foreground">
          <Search size={15} aria-hidden="true" />
          <input
            type="search"
            value={searchQuery}
            onChange={(e) => onSearch(e.target.value)}
            placeholder="Search conversations"
            aria-label="Search conversations"
            className="min-w-0 flex-1 bg-transparent text-sm text-foreground outline-none placeholder:text-muted-foreground focus-visible:outline-none"
          />
        </label>
      </div>

      <div className="flex-1 overflow-y-auto">
        {conversations.length === 0 ? (
          <div className="flex h-full flex-col items-center justify-center gap-1.5 px-6 text-center">
            <p className="text-sm font-medium">{searchQuery ? "No one matches that search" : "No conversations yet"}</p>
            <p className="text-[13px] text-muted-foreground">Chat opens with writers who follow you back.</p>
          </div>
        ) : (
          conversations.map((conv) => (
            <ConversationItem
              key={conv.otherUser.id}
              conv={conv}
              isActive={selectedConv?.otherUser.id === conv.otherUser.id}
              userId={userId}
              onSelect={onSelect}
            />
          ))
        )}
      </div>
    </div>
  );
}
