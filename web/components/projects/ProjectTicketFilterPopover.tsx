"use client";

import { useState } from "react";
import { format } from "date-fns";
import type { DateRange } from "react-day-picker";
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Button } from "@/components/ui/button";
import { SlidersHorizontal, ChevronDown } from "lucide-react";
import { SelectItem } from "@/components/ui/select";
import { Label } from "@/components/ui/label";
import { PRIORITY_OPTIONS, PRIORITY_META } from "@/lib/ticket-priority";
import { cn, parseDateRange, toDueDateQueryParams } from "@/lib/utils";
import { Calendar } from "@/components/ui/calendar";
import { apiClient } from "@/lib/api/client";
import { useQuery } from "@tanstack/react-query";
import {
  getTicketStatusesOptions,
  getProjectSprintsOptions,
} from "@/lib/api/generated/@tanstack/react-query.gen";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import FilterDropdown from "./FilterDropdown";

interface FilterDraft {
  sprintId?: string | null;
  statusId?: string | null;
  priority?: string | null;
  dueDateRange?: DateRange | undefined;
}

interface ProjectTicketFilterPopoverProps {
  codePrefix: string;
  updateParams: (updates: Record<string, string | undefined>) => void;
}

export default function ProjectTicketFilterPopover({
  codePrefix,
  updateParams,
}: ProjectTicketFilterPopoverProps) {
  const searchParams = useSearchParams();
  const [open, setOpen] = useState<boolean>(false);
  const [filterDraft, setFilterDraft] = useState<FilterDraft>({
    sprintId: searchParams.get("sprintId"),
    statusId: searchParams.get("statusId"),
    priority: searchParams.get("priority"),
    dueDateRange: parseDateRange(
      searchParams.get("dueFrom"),
      searchParams.get("dueTo"),
    ),
  });

  const { data: workflowResponse } = useQuery({
    ...getTicketStatusesOptions({ path: { codePrefix }, client: apiClient }),
  });
  const { data: sprintResponse } = useQuery({
    ...getProjectSprintsOptions({ path: { codePrefix }, client: apiClient }),
  });

  const workflows = workflowResponse?.data ?? [];
  const sprints = sprintResponse?.data ?? [];

  const dueDateLabel = filterDraft.dueDateRange?.from
    ? filterDraft.dueDateRange.to
      ? `${format(filterDraft.dueDateRange.from, "dd MMM")} – ${format(filterDraft.dueDateRange.to, "dd MMM")}`
      : format(filterDraft.dueDateRange.from, "dd MMM yyyy")
    : "Select date range";

  function onSelectChange(key: keyof FilterDraft, value: string) {
    setFilterDraft((prev) => ({ ...prev, [key]: value }));
  }

  function onApply() {
    updateParams({
      sprintId: filterDraft.sprintId ?? undefined,
      statusId: filterDraft.statusId ?? undefined,
      priority: filterDraft.priority ?? undefined,
      ...toDueDateQueryParams(filterDraft.dueDateRange),
      page: "1",
    });
    setOpen(false);
  }

  function onReset() {
    updateParams({
      sprintId: undefined,
      statusId: undefined,
      priority: undefined,
      dueFrom: undefined,
      dueTo: undefined,
      page: "1",
    });
    setOpen(false);
  }

  function onPopoverOpen(value: boolean) {
    if (value) {
      setFilterDraft({
        sprintId: searchParams.get("sprintId"),
        statusId: searchParams.get("statusId"),
        priority: searchParams.get("priority"),
        dueDateRange: parseDateRange(
          searchParams.get("dueFrom"),
          searchParams.get("dueTo"),
        ),
      });
    }
    setOpen(value);
  }

  return (
    <Popover open={open} onOpenChange={onPopoverOpen}>
      <PopoverTrigger asChild>
        <Button
          type="button"
          variant="outline"
          size="sm"
          className="h-8 text-sm"
          title="Search & advanced filters coming soon"
        >
          <SlidersHorizontal className="h-3.5 w-3.5" />
          <span>Advance Filter</span>
        </Button>
      </PopoverTrigger>
      <PopoverContent align="end" className="min-w-96 space-y-4">
        <div className="grid grid-cols-2 gap-4">
          <FilterDropdown
            label="Sprint"
            value={filterDraft.sprintId ?? ""}
            onValueChange={(value) => onSelectChange("sprintId", value)}
            renderItem={sprints.map((sp) => (
              <SelectItem key={sp.id} value={sp.id}>
                {sp.title}
              </SelectItem>
            ))}
          />

          <FilterDropdown
            label="Status"
            value={filterDraft.statusId ?? ""}
            onValueChange={(value) => onSelectChange("statusId", value)}
            renderItem={workflows.map((wf) => (
              <SelectItem key={wf.id} value={wf.id}>
                <span
                  className="inline-block h-2 w-2 shrink-0 rounded-full"
                  style={{ backgroundColor: wf.colorHex }}
                />
                <span className="capitalize">{wf.name}</span>
              </SelectItem>
            ))}
          />

          <FilterDropdown
            label="Priority"
            value={filterDraft.priority ?? ""}
            onValueChange={(value) => onSelectChange("priority", value)}
            renderItem={PRIORITY_OPTIONS.map((option) => {
              const {
                label,
                icon: PriorityIcon,
                colorClass,
              } = PRIORITY_META[option];
              return (
                <SelectItem key={option} value={option}>
                  <PriorityIcon className={cn("h-4 w-4", colorClass)} />
                  {label}
                </SelectItem>
              );
            })}
          />

          <div className="space-y-1.5">
            <Label>Due Date</Label>
            <Popover>
              <PopoverTrigger asChild>
                <Button
                  type="button"
                  variant="outline"
                  className={cn(
                    "w-full flex justify-between font-normal hover:bg-transparent",
                    filterDraft.dueDateRange?.from
                      ? "text-foreground hover:text-foreground"
                      : "text-muted-foreground hover:text-muted-foreground",
                  )}
                >
                  <span className="truncate">{dueDateLabel}</span>
                  <ChevronDown className="h-4 w-4 shrink-0 text-muted-foreground" />
                </Button>
              </PopoverTrigger>
              <PopoverContent className="w-auto p-0" align="end">
                <Calendar
                  mode="range"
                  selected={filterDraft.dueDateRange}
                  onSelect={(range) =>
                    setFilterDraft((prev) => ({ ...prev, dueDateRange: range }))
                  }
                  defaultMonth={filterDraft.dueDateRange?.from}
                  numberOfMonths={2}
                  initialFocus
                />
                {filterDraft.dueDateRange?.from && (
                  <div className="flex justify-end border-t p-2">
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      className="h-7 text-xs"
                      onClick={() =>
                        setFilterDraft((prev) => ({
                          ...prev,
                          dueDateRange: undefined,
                        }))
                      }
                    >
                      Clear
                    </Button>
                  </div>
                )}
              </PopoverContent>
            </Popover>
          </div>
        </div>

        <div className="flex justify-between">
          <Button variant="outline" size="sm" onClick={onReset}>
            Reset
          </Button>
          <Button size="sm" onClick={onApply}>
            Apply
          </Button>
        </div>
      </PopoverContent>
    </Popover>
  );
}
