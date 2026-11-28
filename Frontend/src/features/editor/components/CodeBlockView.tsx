import { NodeViewContent, NodeViewWrapper, type ReactNodeViewProps } from "@tiptap/react";
import { CODE_LANGUAGES } from "@/features/editor/lib/codeLanguages";
import { Select } from "@/shared/components/ui/select";

/** Code block in the editor: highlighted code with a language picker in the corner. */
export function CodeBlockView({ node, updateAttributes, editor }: ReactNodeViewProps) {
  const language = (node.attrs.language as string | null) ?? "plaintext";

  return (
    <NodeViewWrapper className="code-block group relative">
      <div
        contentEditable={false}
        className="absolute right-2 top-2 z-10 font-sans opacity-70 transition-opacity hover:opacity-100 focus-within:opacity-100 group-focus-within:opacity-100"
      >
        <Select
          size="sm"
          aria-label="Code language"
          value={language}
          options={CODE_LANGUAGES}
          disabled={!editor.isEditable}
          onValueChange={(v) => updateAttributes({ language: v })}
          className="h-7 w-auto gap-1.5 border-border text-xs text-muted-foreground"
        />
      </div>
      <pre>
        <NodeViewContent<"code"> as="code" className={`hljs language-${language}`} />
      </pre>
    </NodeViewWrapper>
  );
}
