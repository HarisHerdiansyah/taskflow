"use client";

import { useEffect, useRef, type ComponentPropsWithoutRef } from "react";
import { EditorContent, useEditor, useEditorState } from "@tiptap/react";
import StarterKit from "@tiptap/starter-kit";
import { Markdown } from "@tiptap/markdown";
import Placeholder from "@tiptap/extension-placeholder";
import {
  Bold,
  Code,
  FileCode2,
  Heading2,
  Heading3,
  Italic,
  List,
  ListOrdered,
  Quote,
  Redo2,
  Strikethrough,
  Undo2,
  type LucideIcon,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Separator } from "@/components/ui/separator";
import { cn } from "@/lib/utils";

interface RichTextEditorProps
  extends Omit<ComponentPropsWithoutRef<"div">, "onChange" | "onBlur"> {
  value?: string;
  onChange: (value: string) => void;
  onBlur?: () => void;
  placeholder?: string;
  disabled?: boolean;
  editorClassName?: string;
}

type ToolbarAction = {
  id: string;
  label: string;
  icon: LucideIcon;
  isActive?: boolean;
  disabled?: boolean;
  run: () => void;
};

/**
 * Markdown-backed WYSIWYG rich text editor styled to match shadcn form inputs.
 */
export function RichTextEditor({
  value = "",
  onChange,
  onBlur,
  placeholder = "Write something...",
  disabled = false,
  className,
  editorClassName,
  ...props
}: RichTextEditorProps) {
  const lastEmittedValue = useRef(value);

  const editor = useEditor({
    immediatelyRender: false,
    extensions: [
      StarterKit.configure({
        heading: { levels: [2, 3] },
        link: false,
      }),
      Markdown,
      Placeholder.configure({
        placeholder,
      }),
    ],
    content: value ?? "",
    contentType: "markdown",
    editable: !disabled,
    editorProps: {
      attributes: {
        class: cn(
          "tiptap min-h-[140px] max-h-[280px] overflow-y-auto w-full px-3 py-2 text-sm outline-none",
          editorClassName,
        ),
      },
    },
    onUpdate: ({ editor: currentEditor }) => {
      const nextValue = currentEditor.isEmpty
        ? ""
        : currentEditor.getMarkdown();
      lastEmittedValue.current = nextValue;
      onChange(nextValue);
    },
    onBlur: () => {
      onBlur?.();
    },
  });

  useEffect(() => {
    if (!editor) return;
    editor.setEditable(!disabled);
  }, [editor, disabled]);

  useEffect(() => {
    if (!editor) return;
    if (value === lastEmittedValue.current) return;

    const currentMarkdown = editor.isEmpty ? "" : editor.getMarkdown();
    if (value === currentMarkdown) {
      lastEmittedValue.current = value;
      return;
    }

    lastEmittedValue.current = value;
    editor.commands.setContent(value ?? "", {
      contentType: "markdown",
      emitUpdate: false,
    });
  }, [editor, value]);

  const activeState = useEditorState({
    editor,
    selector: ({ editor: instance }) => ({
      bold: instance?.isActive("bold") ?? false,
      italic: instance?.isActive("italic") ?? false,
      strike: instance?.isActive("strike") ?? false,
      code: instance?.isActive("code") ?? false,
      h2: instance?.isActive("heading", { level: 2 }) ?? false,
      h3: instance?.isActive("heading", { level: 3 }) ?? false,
      bulletList: instance?.isActive("bulletList") ?? false,
      orderedList: instance?.isActive("orderedList") ?? false,
      blockquote: instance?.isActive("blockquote") ?? false,
      codeBlock: instance?.isActive("codeBlock") ?? false,
      canUndo: instance?.can().undo() ?? false,
      canRedo: instance?.can().redo() ?? false,
    }),
  });

  const toolbarGroups: ToolbarAction[][] = [
    [
      {
        id: "bold",
        label: "Bold",
        icon: Bold,
        isActive: activeState?.bold,
        run: () => editor?.chain().focus().toggleBold().run(),
      },
      {
        id: "italic",
        label: "Italic",
        icon: Italic,
        isActive: activeState?.italic,
        run: () => editor?.chain().focus().toggleItalic().run(),
      },
      {
        id: "strike",
        label: "Strikethrough",
        icon: Strikethrough,
        isActive: activeState?.strike,
        run: () => editor?.chain().focus().toggleStrike().run(),
      },
      {
        id: "code",
        label: "Inline Code",
        icon: Code,
        isActive: activeState?.code,
        run: () => editor?.chain().focus().toggleCode().run(),
      },
    ],
    [
      {
        id: "h2",
        label: "Heading 2",
        icon: Heading2,
        isActive: activeState?.h2,
        run: () => editor?.chain().focus().toggleHeading({ level: 2 }).run(),
      },
      {
        id: "h3",
        label: "Heading 3",
        icon: Heading3,
        isActive: activeState?.h3,
        run: () => editor?.chain().focus().toggleHeading({ level: 3 }).run(),
      },
    ],
    [
      {
        id: "bulletList",
        label: "Bullet List",
        icon: List,
        isActive: activeState?.bulletList,
        run: () => editor?.chain().focus().toggleBulletList().run(),
      },
      {
        id: "orderedList",
        label: "Ordered List",
        icon: ListOrdered,
        isActive: activeState?.orderedList,
        run: () => editor?.chain().focus().toggleOrderedList().run(),
      },
      {
        id: "blockquote",
        label: "Blockquote",
        icon: Quote,
        isActive: activeState?.blockquote,
        run: () => editor?.chain().focus().toggleBlockquote().run(),
      },
      {
        id: "codeBlock",
        label: "Code Block",
        icon: FileCode2,
        isActive: activeState?.codeBlock,
        run: () => editor?.chain().focus().toggleCodeBlock().run(),
      },
    ],
    [
      {
        id: "undo",
        label: "Undo",
        icon: Undo2,
        disabled: !activeState?.canUndo,
        run: () => editor?.chain().focus().undo().run(),
      },
      {
        id: "redo",
        label: "Redo",
        icon: Redo2,
        disabled: !activeState?.canRedo,
        run: () => editor?.chain().focus().redo().run(),
      },
    ],
  ];

  return (
    <div
      data-slot="rich-text-editor"
      onClick={() => {
        if (!disabled && editor && !editor.isFocused) {
          editor.commands.focus();
        }
      }}
      className={cn(
        "border-input dark:bg-input/30 focus-within:border-ring focus-within:ring-ring/50 aria-invalid:ring-destructive/20 dark:aria-invalid:ring-destructive/40 aria-invalid:border-destructive w-full overflow-hidden rounded-md border bg-transparent shadow-xs transition-[color,box-shadow] focus-within:ring-[3px]",
        disabled && "cursor-not-allowed opacity-50",
        className,
      )}
      {...props}
    >
      <div
        className="flex flex-wrap items-center gap-0.5 border-b bg-muted/40 px-1.5 py-1"
        onClick={(e) => e.stopPropagation()}
      >
        {toolbarGroups.map((group, groupIndex) => (
          <div key={groupIndex} className="flex items-center gap-0.5">
            {groupIndex > 0 && (
              <Separator orientation="vertical" className="mx-1 h-4" />
            )}
            {group.map((action) => {
              const Icon = action.icon;
              return (
                <Button
                  key={action.id}
                  type="button"
                  variant="ghost"
                  size="icon"
                  title={action.label}
                  aria-label={action.label}
                  aria-pressed={action.isActive}
                  disabled={disabled || !editor || action.disabled}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={action.run}
                  className={cn(
                    "size-7",
                    action.isActive && "bg-accent text-accent-foreground",
                  )}
                >
                  <Icon className="h-3.5 w-3.5" />
                </Button>
              );
            })}
          </div>
        ))}
      </div>

      <EditorContent editor={editor} />
    </div>
  );
}
