import { Select as SelectPrimitive } from "@base-ui/react/select";
import { Check, ChevronDown } from "lucide-react";

import { cn } from "@/shared/lib/utils";

export interface SelectOption<T extends string> {
  value: T;
  label: string;
}

interface SelectProps<T extends string> {
  value: T;
  onValueChange: (value: T) => void;
  options: readonly SelectOption<T>[];
  "aria-label"?: string;
  disabled?: boolean;
  /** "md" matches `.input`; "sm" is the compact trigger used in toolbars and filters. */
  size?: "sm" | "md";
  className?: string;
}

/**
 * The one dropdown of the app (audit 28/11 U-3), on Base UI Select: a trigger styled like `.input`
 * and a rounded card popup that follows the theme, with keyboard support and a check on the
 * selected option. Use it instead of a native `<select>`, whose option list is drawn by the OS.
 */
export function Select<T extends string>({
  value,
  onValueChange,
  options,
  disabled,
  size = "md",
  className,
  ...rest
}: SelectProps<T>) {
  return (
    <SelectPrimitive.Root
      value={value}
      onValueChange={(v) => {
        if (v !== null) onValueChange(v as T);
      }}
      items={options}
      disabled={disabled}
    >
      <SelectPrimitive.Trigger
        aria-label={rest["aria-label"]}
        className={cn(
          "flex w-full items-center justify-between gap-2 rounded-[var(--radius)] border border-[var(--input)] bg-background text-left text-foreground transition-[border-color,box-shadow] outline-none",
          "focus-visible:border-brand focus-visible:ring-[3px] focus-visible:ring-brand-soft data-[popup-open]:border-brand",
          "disabled:cursor-not-allowed disabled:bg-surface disabled:text-muted-foreground",
          size === "md" ? "h-11 px-3.5 text-[0.9375rem]" : "h-8 px-2.5 text-[13px] font-medium",
          className,
        )}
      >
        <SelectPrimitive.Value className="truncate" />
        <SelectPrimitive.Icon className="shrink-0 text-muted-foreground">
          <ChevronDown size={size === "md" ? 16 : 14} />
        </SelectPrimitive.Icon>
      </SelectPrimitive.Trigger>
      <SelectPrimitive.Portal>
        <SelectPrimitive.Positioner sideOffset={6} alignItemWithTrigger={false} className="z-50 outline-none">
          <SelectPrimitive.Popup
            className={cn(
              "max-h-[min(320px,var(--available-height))] min-w-[var(--anchor-width)] overflow-y-auto rounded-xl border border-border bg-popover p-1 text-popover-foreground shadow-lg outline-none",
              "origin-[var(--transform-origin)] transition-[transform,opacity] duration-100 data-[ending-style]:scale-95 data-[ending-style]:opacity-0 data-[starting-style]:scale-95 data-[starting-style]:opacity-0",
            )}
          >
            <SelectPrimitive.List>
              {options.map((o) => (
                <SelectPrimitive.Item
                  key={o.value}
                  value={o.value}
                  className={cn(
                    "flex cursor-default items-center gap-2 rounded-lg py-2 pr-3 pl-2.5 text-sm outline-none select-none",
                    "data-[highlighted]:bg-surface data-[selected]:font-medium",
                  )}
                >
                  <span className="flex size-4 shrink-0 items-center justify-center text-brand">
                    <SelectPrimitive.ItemIndicator>
                      <Check size={14} strokeWidth={2.4} />
                    </SelectPrimitive.ItemIndicator>
                  </span>
                  <SelectPrimitive.ItemText>{o.label}</SelectPrimitive.ItemText>
                </SelectPrimitive.Item>
              ))}
            </SelectPrimitive.List>
          </SelectPrimitive.Popup>
        </SelectPrimitive.Positioner>
      </SelectPrimitive.Portal>
    </SelectPrimitive.Root>
  );
}
