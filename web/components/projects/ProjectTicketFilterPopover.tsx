import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover";
import { Button } from "@/components/ui/button";
import { SlidersHorizontal, ChevronDown } from "lucide-react";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Label } from "@/components/ui/label";
import { PRIORITY_OPTIONS, PRIORITY_META } from "@/lib/ticket-priority";
import { cn } from "@/lib/utils";
import { Calendar } from "@/components/ui/calendar";
import { apiClient } from "@/lib/api/client";
import { useQuery } from "@tanstack/react-query";
import {
  getTicketStatusesOptions,
  getProjectSprintsOptions,
} from "@/lib/api/generated/@tanstack/react-query.gen";

function FilterDropdown({
  label,
  renderItem,
}: {
  label: string;
  renderItem: React.ReactNode;
}) {
  return (
    <div className="space-y-1.5 w-full">
      <Label>{label}</Label>
      <Select>
        <SelectTrigger className="w-full">
          <SelectValue placeholder={`Select ${label}`} />
        </SelectTrigger>
        <SelectContent>{renderItem}</SelectContent>
      </Select>
    </div>
  );
}

export default function ProjectTicketFilterPopover({
  codePrefix,
}: {
  codePrefix: string;
}) {
  const { data: workflowResponse } = useQuery({
    ...getTicketStatusesOptions({ path: { codePrefix }, client: apiClient }),
  });
  const { data: sprintResponse } = useQuery({
    ...getProjectSprintsOptions({ path: { codePrefix }, client: apiClient }),
  });

  const workflows = workflowResponse?.data ?? [];
  const sprints = sprintResponse?.data ?? [];

  return (
    <Popover>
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
      <PopoverContent
        align="end"
        className="grid grid-cols-2 gap-4  w-auto min-w-96 max-w-lg"
      >
        <FilterDropdown
          label="Sprint"
          renderItem={sprints.map((sp) => (
            <SelectItem key={sp.id} value={sp.id}>
              {sp.title}
            </SelectItem>
          ))}
        />

        <FilterDropdown
          label="Status"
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
                variant="outline"
                className="text-muted-foreground w-full hover:bg-transparent hover:text-muted-foreground flex justify-between"
              >
                <span>Select date</span>
                <ChevronDown className="h-4 w-4 text-muted-foreground" />
              </Button>
            </PopoverTrigger>
            <PopoverContent className="w-auto p-0" align="end">
              <Calendar mode="single" initialFocus />
            </PopoverContent>
          </Popover>
        </div>
      </PopoverContent>
    </Popover>
  );
}
