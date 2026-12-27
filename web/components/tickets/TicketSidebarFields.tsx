import { useState, type ReactNode } from "react";
import { CalendarIcon, ChevronDown } from "lucide-react";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Button } from "@/components/ui/button";
import { Calendar } from "@/components/ui/calendar";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { cn } from "@/lib/utils";

export interface TicketMember {
  userId: string;
  userName: string;
}

interface SidebarFieldProps {
  label: string;
  children: ReactNode;
}

/** Displays a key-value metadata row inside the ticket sidebar. */
export function SidebarField({ label, children }: SidebarFieldProps) {
  return (
    <div className="flex items-center justify-between gap-2">
      <span className="text-sm font-medium">{label}</span>
      {children}
    </div>
  );
}

interface SidebarDropdownFieldProps<T> {
  label: string;
  value: T;
  options: readonly T[];
  getOptionKey: (option: T) => string;
  renderItem: (item: T) => ReactNode;
  onSelect: (option: T) => void;
  disabled?: boolean;
}

/** Renders an inline dropdown selector row matching the ticket sidebar pattern. */
export function SidebarDropdownField<T>({
  label,
  value,
  options,
  getOptionKey,
  renderItem,
  onSelect,
  disabled = false,
}: SidebarDropdownFieldProps<T>) {
  return (
    <SidebarField label={label}>
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            disabled={disabled}
            className="flex items-center gap-2 h-auto p-1"
          >
            {renderItem(value)}
            {!disabled && <ChevronDown className="h-3 w-3 opacity-50" />}
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end">
          {options.map((option) => (
            <DropdownMenuItem
              key={getOptionKey(option)}
              onClick={() => onSelect(option)}
              className="flex items-center gap-2 cursor-pointer"
            >
              {renderItem(option)}
            </DropdownMenuItem>
          ))}
        </DropdownMenuContent>
      </DropdownMenu>
    </SidebarField>
  );
}

/** Displays a user avatar paired with their display name, or an unassigned label. */
export function MemberBadge({
  member,
  emptyLabel = "Unassigned",
}: {
  member: TicketMember | null;
  emptyLabel?: string;
}) {
  if (!member) {
    return <span className="text-sm text-muted-foreground">{emptyLabel}</span>;
  }

  return (
    <div className="flex items-center gap-2">
      <Avatar className="h-6 w-6">
        <AvatarFallback className="text-xs">
          {member.userName.charAt(0).toUpperCase()}
        </AvatarFallback>
      </Avatar>
      <span className="text-sm font-medium">{member.userName}</span>
    </div>
  );
}

interface SidebarDatePickerFieldProps {
  label: string;
  value?: Date;
  placeholder?: string;
  onSelect: (date: Date | undefined) => void;
  disabled?: boolean;
}

/** Renders an inline popover calendar picker row matching the ticket sidebar pattern. */
export function SidebarDatePickerField({
  label,
  value,
  placeholder = "Set date",
  onSelect,
  disabled = false,
}: SidebarDatePickerFieldProps) {
  const [open, setOpen] = useState(false);

  return (
    <SidebarField label={label}>
      <Popover
        open={open}
        onOpenChange={(nextOpen) => {
          if (!disabled) setOpen(nextOpen);
        }}
      >
        <PopoverTrigger asChild>
          <Button
            type="button"
            variant="ghost"
            size="sm"
            disabled={disabled}
            className="flex items-center gap-2 h-auto p-1 font-normal"
          >
            <CalendarIcon className="h-4 w-4 text-muted-foreground" />
            <span className={cn("text-sm", !value && "text-muted-foreground")}>
              {value ? value.toLocaleDateString() : placeholder}
            </span>
            {!disabled && <ChevronDown className="h-3 w-3 opacity-50" />}
          </Button>
        </PopoverTrigger>
        <PopoverContent className="w-auto p-0" align="end">
          <Calendar
            mode="single"
            selected={value}
            onSelect={(date) => {
              onSelect(date);
              setOpen(false);
            }}
            disabled={{ before: new Date() }}
            initialFocus
          />
        </PopoverContent>
      </Popover>
    </SidebarField>
  );
}
