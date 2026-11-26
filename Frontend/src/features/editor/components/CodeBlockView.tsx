import { NodeViewContent, NodeViewWrapper, type ReactNodeViewProps } from "@tiptap/react";
import { CODE_LANGUAGES } from "@/features/editor/lib/codeLanguages";

/** Code block in the editor: highlighted code with a language picker in the corner. */
export function CodeBlockView({ node, updateAttributes, editor }: ReactNodeViewProps) {
  const language = (node.attrs.language as string | null) ?? "plaintext";

  return (
    <NodeViewWrapper className="code-block group relative">
      <select
        contentEditable={false}
        value={language}
        disabled={!editor.isEditable}
        onChange={(e) => updateAttributes({ language: e.target.value })}
        aria-label="Code language"
        className="absolute right-2 top-2 z-10 h-7 rounded-md border border-border bg-background px-1.5 font-sans text-xs text-muted-foreground opacity-70 transition-opacity hover:opacity-100 focus:opacity-100 group-focus-within:opacity-100"
      >
        {CODE_LANGUAGES.map((l) => (
          <option key={l.value} value={l.value}>
            {l.label}
          </option>
        ))}
      </select>
      <pre>
        <NodeViewContent<"code"> as="code" className={`hljs language-${language}`} />
      </pre>
    </NodeViewWrapper>
  );
}
