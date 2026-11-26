// src/components/dashboard/AIEditableField.tsx
import { useRef } from "react";
import {
  useAIToolbar,
  type AIInstruction,
} from "@/features/editor/hooks/useAIToolbar";
import { AIFloatingToolbar } from "./AIFloatingToolbar";
import { AIResultPanel } from "./AIResultPanel";

interface AIEditableFieldProps {
  as: "input" | "textarea";
  fieldType: "title" | "summary";
  value: string;
  onChange: (value: string) => void;
  availableActions: AIInstruction[];
  placeholder?: string;
  className?: string;
  maxLength?: number;
  rows?: number; // chỉ dùng khi as="textarea"
}

export function AIEditableField({
  as,
  fieldType,
  value,
  onChange,
  availableActions,
  placeholder,
  className,
  maxLength,
  rows,
}: AIEditableFieldProps) {
  const inputRef = useRef<HTMLInputElement | HTMLTextAreaElement>(null);

  const ai = useAIToolbar({
    mode: "plain",
    fieldType,
    inputRef,
    onChange,
  });

  const commonProps = {
    value,
    onChange: (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) =>
      onChange(e.target.value),
    onSelect: ai.handlePlainSelection,
    onMouseUp: ai.handlePlainSelection,
    onKeyUp: ai.handlePlainSelection,
    placeholder,
    "aria-label": placeholder,
    className,
    maxLength,
  };

  return (
    <div className="relative">
      {as === "input" ? (
        <input
          {...commonProps}
          ref={inputRef as React.RefObject<HTMLInputElement>}
          type="text"
        />
      ) : (
        <textarea
          {...commonProps}
          ref={inputRef as React.RefObject<HTMLTextAreaElement>}
          rows={rows}
        />
      )}

      <AIFloatingToolbar
        visible={ai.state.visible}
        position={ai.state.position}
        isLoading={ai.state.isLoading}
        activeInstruction={ai.state.activeInstruction}
        availableActions={availableActions}
        onAction={ai.triggerRewrite}
        onClose={ai.closeToolbar}
      />

      {(ai.state.isLoading || ai.state.result) && (
        <AIResultPanel
          originalText={ai.state.originalText}
          resultText={ai.state.result}
          isLoading={ai.state.isLoading}
          onAccept={ai.acceptResult}
          onDiscard={ai.discardResult}
        />
      )}
    </div>
  );
}
