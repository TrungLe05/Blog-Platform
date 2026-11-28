// src/components/dashboard/RichEditor.tsx
import { useEditor, EditorContent } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import UnderlineExt from "@tiptap/extension-underline";
import ImageExt from "@tiptap/extension-image";
import TextAlign from "@tiptap/extension-text-align";
import Placeholder from "@tiptap/extension-placeholder";
import LinkExt from "@tiptap/extension-link";
import CodeBlockLowlight from "@tiptap/extension-code-block-lowlight";
import Youtube from "@tiptap/extension-youtube";
import { ReactNodeViewRenderer } from "@tiptap/react";
import { toast } from "sonner";
import { lowlight } from "@/features/editor/lib/codeLanguages";
import { isYoutubeEmbedCode, parseVideoInput } from "@/features/editor/lib/videoEmbed";
import { CodeBlockView } from "./CodeBlockView";
import { LinkDialog, VideoDialog } from "./EditorInsertDialogs";
import { useEffect, useRef, useState } from "react";
import { useAIToolbar } from "@/features/editor/hooks/useAIToolbar";
import { AIFloatingToolbar } from "./AIFloatingToolbar";
import { AIResultPanel } from "./AIResultPanel";
import {
  Bold,
  Italic,
  Underline,
  Heading1,
  Heading2,
  Heading3,
  Quote,
  Link2,
  Image,
  List,
  ListOrdered,
  AlignLeft,
  AlignCenter,
  AlignRight,
  Undo,
  Redo,
  Ellipsis,
  AlignJustify,
  SquareCode,
  Video,
} from "lucide-react";
import type { Editor } from "@tiptap/react";

interface RichEditorProps {
  content: string;
  onChange: (html: string) => void;
}

/**
 * Starts a command chain outside any code block: a divider or video inserted while the cursor is in
 * code would otherwise split the block in two. exitCode moves to a new paragraph after the block.
 */
function leaveCodeBlock(editor: Editor) {
  const chain = editor.chain().focus();
  return editor.isActive("codeBlock") ? chain.exitCode() : chain;
}

// ── Toolbar buttons config ────────────────────────────────────────
function buildToolbarButtons(
  editor: Editor,
  onImageClick: () => void,
  onLinkClick: () => void,
  onVideoClick: () => void,
) {
  return [
    {
      group: "format",
      items: [
        {
          icon: <Bold size={14} />,
          title: "Bold",
          onClick: () => editor.chain().focus().toggleBold().run(),
          active: editor.isActive("bold"),
        },
        {
          icon: <Italic size={14} />,
          title: "Italic",
          onClick: () => editor.chain().focus().toggleItalic().run(),
          active: editor.isActive("italic"),
        },
        {
          icon: <Underline size={14} />,
          title: "Underline",
          onClick: () => editor.chain().focus().toggleUnderline().run(),
          active: editor.isActive("underline"),
        },
      ],
    },
    {
      group: "heading",
      items: [
        {
          icon: <Heading1 size={14} />,
          title: "H1",
          onClick: () =>
            editor.chain().focus().toggleHeading({ level: 1 }).run(),
          active: editor.isActive("heading", { level: 1 }),
        },
        {
          icon: <Heading2 size={14} />,
          title: "H2",
          onClick: () =>
            editor.chain().focus().toggleHeading({ level: 2 }).run(),
          active: editor.isActive("heading", { level: 2 }),
        },
        {
          icon: <Heading3 size={14} />,
          title: "H3",
          onClick: () =>
            editor.chain().focus().toggleHeading({ level: 3 }).run(),
          active: editor.isActive("heading", { level: 3 }),
        },
      ],
    },
    {
      group: "list",
      items: [
        {
          icon: <List size={14} />,
          title: "Bullet list",
          onClick: () => editor.chain().focus().toggleBulletList().run(),
          active: editor.isActive("bulletList"),
        },
        {
          icon: <ListOrdered size={14} />,
          title: "Numbered list",
          onClick: () => editor.chain().focus().toggleOrderedList().run(),
          active: editor.isActive("orderedList"),
        },
        {
          icon: <SquareCode size={14} />,
          title: "Code block",
          onClick: () => editor.chain().focus().toggleCodeBlock().run(),
          active: editor.isActive("codeBlock"),
        },
        {
          icon: <Quote size={14} />,
          title: "Blockquote",
          onClick: () => editor.chain().focus().toggleBlockquote().run(),
          active: editor.isActive("blockquote"),
        },
      ],
    },
    {
      group: "align",
      items: [
        {
          icon: <AlignLeft size={14} />,
          title: "Align left",
          onClick: () => editor.chain().focus().setTextAlign("left").run(),
          active: editor.isActive({ textAlign: "left" }),
        },
        {
          icon: <AlignCenter size={14} />,
          title: "Align center",
          onClick: () => editor.chain().focus().setTextAlign("center").run(),
          active: editor.isActive({ textAlign: "center" }),
        },
        {
          icon: <AlignRight size={14} />,
          title: "Align right",
          onClick: () => editor.chain().focus().setTextAlign("right").run(),
          active: editor.isActive({ textAlign: "right" }),
        },
        {
          icon: <AlignJustify size={14} />,
          title: "Align justify",
          onClick: () => editor.chain().focus().setTextAlign("justify").run(),
          active: editor.isActive({ textAlign: "justify" }),
        },
      ],
    },
    {
      group: "insert",
      items: [
        {
          icon: <Link2 size={14} />,
          title: "Link",
          onClick: onLinkClick,
          active: editor.isActive("link"),
        },
        {
          icon: <Image size={14} />,
          title: "Image",
          onClick: onImageClick,
          active: false,
        },
        {
          icon: <Video size={14} />,
          title: "Embed YouTube video",
          onClick: onVideoClick,
          active: false,
        },
        {
          icon: <Ellipsis size={14} />,
          title: "Section break (· · ·)",
          onClick: () => leaveCodeBlock(editor).setHorizontalRule().run(),
          active: false,
        },
      ],
    },
    {
      group: "history",
      items: [
        {
          icon: <Undo size={14} />,
          title: "Undo",
          onClick: () => editor.chain().focus().undo().run(),
          active: false,
        },
        {
          icon: <Redo size={14} />,
          title: "Redo",
          onClick: () => editor.chain().focus().redo().run(),
          active: false,
        },
      ],
    },
  ];
}

// ── Toolbar Button ────────────────────────────────────────────────
function ToolbarBtn({
  onClick,
  active = false,
  title,
  children,
  vertical = false,
}: {
  onClick: () => void;
  active?: boolean;
  title: string;
  children: React.ReactNode;
  vertical?: boolean;
}) {
  return (
    <button
      type="button"
      title={title}
      // mousedown is cancelled so the editor keeps its selection; the action runs on click, after
      // the pointer is released (a dialog opened on mousedown would see the release as an outside click)
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      aria-label={title}
      aria-pressed={active}
      className={`rich-toolbar-btn flex shrink-0 items-center justify-center rounded-md transition-colors ${
        active ? "bg-foreground text-background" : "text-muted-foreground hover:bg-surface hover:text-foreground"
      } ${vertical ? "w-10" : ""}`}
    >
      {children}
    </button>
  );
}

// ── Separator ────────────────────────────────────────────────────
function Separator({ vertical }: { vertical: boolean }) {
  return (
    <div
      aria-hidden="true"
      className={`shrink-0 bg-border ${vertical ? "mx-auto my-1 h-px w-3/5" : "mx-1 h-5 w-px"}`}
    />
  );
}

export function RichEditor({ content, onChange }: RichEditorProps) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const toolbarRef = useRef<HTMLDivElement>(null);
  const editorWrapperRef = useRef<HTMLDivElement>(null);
  const editorRef = useRef<Editor | null>(null);

  const editor = useEditor({
    extensions: [
      // The plain code block is replaced by the highlighted one below
      StarterKit.configure({ codeBlock: false }),
      CodeBlockLowlight.extend({
        addNodeView() {
          return ReactNodeViewRenderer(CodeBlockView);
        },
      }).configure({ lowlight, defaultLanguage: "plaintext" }),
      Youtube.configure({ nocookie: true, modestBranding: true, width: 640, height: 360 }),
      UnderlineExt,
      ImageExt.configure({ inline: false, allowBase64: true }),
      TextAlign.configure({ types: ["heading", "paragraph"] }),
      Placeholder.configure({ placeholder: "Tell your story…" }),
      LinkExt.configure({ openOnClick: false }),
    ],
    content,
    onUpdate: ({ editor }) => onChange(editor.getHTML()),
    editorProps: {
      // YouTube's "Embed" code pasted as text becomes a video (plain YouTube links are handled by the extension)
      handlePaste: (_view, event) => {
        const text = event.clipboardData?.getData("text/plain") ?? "";
        const target = editorRef.current;
        if (!target || !isYoutubeEmbedCode(text)) return false;
        const video = parseVideoInput(text);
        if (!video) return false;
        return leaveCodeBlock(target).setYoutubeVideo(video).run();
      },
    },
  });

  useEffect(() => {
    editorRef.current = editor;
  }, [editor]);

  // ── AI Toolbar cho content ──
  const contentAI = useAIToolbar({
    mode: "tiptap",
    fieldType: "content",
    editor,
  });

  // Gắn selectionUpdate listener
  useEffect(() => {
    if (!editor) return;
    editor.on("selectionUpdate", contentAI.handleTiptapSelection);
    return () => {
      editor.off("selectionUpdate", contentAI.handleTiptapSelection);
    };
  }, [editor, contentAI.handleTiptapSelection]);

  // Sync content khi load blog để edit
  useEffect(() => {
    if (editor && content !== editor.getHTML()) {
      // Keep the caret: after a save only image srcs change (base64 → uploaded URL), so positions hold.
      const { from, to } = editor.state.selection;
      editor.commands.setContent(content, { emitUpdate: false });
      const max = editor.state.doc.content.size;
      if (editor.isFocused) editor.commands.setTextSelection({ from: Math.min(from, max), to: Math.min(to, max) });
    }
  }, [content]);

  const [videoOpen, setVideoOpen] = useState(false);
  const [link, setLinkState] = useState<{ open: boolean; url: string; hasSelection: boolean }>({
    open: false,
    url: "",
    hasSelection: false,
  });

  if (!editor) return null;

  const handleImageUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(e.target.files ?? []);
    files.forEach((file) => {
      const reader = new FileReader();
      reader.onload = () => {
        editor
          .chain()
          .focus()
          .setImage({ src: reader.result as string })
          .run();
      };
      reader.readAsDataURL(file);
    });
    e.target.value = "";
  };

  const setLink = () => {
    setLinkState({
      open: true,
      url: (editor.getAttributes("link").href as string | undefined) ?? "",
      hasSelection: !editor.state.selection.empty || editor.isActive("link"),
    });
  };

  const applyLink = (href: string, text?: string) => {
    if (!link.hasSelection) {
      // nothing selected: insert the text (or the URL itself) already linked
      editor
        .chain()
        .focus()
        .insertContent({ type: "text", text: text ?? href, marks: [{ type: "link", attrs: { href } }] })
        .run();
    } else {
      editor.chain().focus().extendMarkRange("link").setLink({ href }).run();
    }
    setLinkState((l) => ({ ...l, open: false }));
  };

  const removeLink = () => {
    editor.chain().focus().extendMarkRange("link").unsetLink().run();
    setLinkState((l) => ({ ...l, open: false }));
  };

  const openImagePicker = () => fileInputRef.current?.click();

  const embedVideo = () => setVideoOpen(true);

  const insertVideo = (video: { src: string; start?: number }) => {
    const ok = leaveCodeBlock(editor).setYoutubeVideo(video).run();
    if (!ok) toast.error("Only YouTube links or YouTube embed code can be embedded");
    else setVideoOpen(false);
  };

  // openImagePicker only reads the ref when a toolbar button is clicked, never during render
  // eslint-disable-next-line react-hooks/refs
  const groups = buildToolbarButtons(editor, openImagePicker, setLink, embedVideo);

  return (
    <div
      ref={editorWrapperRef}
      className="relative"
    >
      {/* ── Toolbar ngang gốc (luôn render để giữ layout) ── */}
      <div
        ref={toolbarRef}
        role="toolbar"
        aria-label="Formatting"
        className="rich-toolbar-scroll sticky top-0 z-10 mb-4 flex flex-nowrap items-center overflow-x-auto border-y border-border bg-background py-1"
      >
        {groups.map((group, gi) => (
          <div key={group.group} className="flex shrink-0 items-center">
            {group.items.map((btn) => (
              <ToolbarBtn
                key={btn.title}
                onClick={btn.onClick}
                active={btn.active}
                title={btn.title}
              >
                {btn.icon}
              </ToolbarBtn>
            ))}
            {gi < groups.length - 1 && <Separator vertical={false} />}
          </div>
        ))}
      </div>

      {/* Editor content */}
      <EditorContent
        editor={editor}
        className="rich-editor-content"
      />

      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        multiple
        className="hidden"
        onChange={handleImageUpload}
      />

      {/* AI Floating Toolbar cho content selection */}
      <AIFloatingToolbar
        visible={contentAI.state.visible}
        position={contentAI.state.position}
        isLoading={contentAI.state.isLoading}
        activeInstruction={contentAI.state.activeInstruction}
        availableActions={[
          "improve",
          "shorten",
          "expand",
          "tone:formal",
          "tone:casual",
          "tone:professional",
          "grammar",
        ]}
        onAction={contentAI.triggerRewrite}
        onClose={contentAI.closeToolbar}
      />

      {/* AI Result Panel */}
      {(contentAI.state.isLoading || contentAI.state.result) && (
        <AIResultPanel
          originalText={contentAI.state.originalText}
          resultText={contentAI.state.result}
          isLoading={contentAI.state.isLoading}
          onAccept={contentAI.acceptResult}
          onDiscard={contentAI.discardResult}
        />
      )}

      <VideoDialog open={videoOpen} onOpenChange={setVideoOpen} onInsert={insertVideo} />
      <LinkDialog
        open={link.open}
        onOpenChange={(open) => setLinkState((l) => ({ ...l, open }))}
        initialUrl={link.url}
        hasSelection={link.hasSelection}
        onApply={applyLink}
        onRemove={removeLink}
      />
    </div>
  );
}
