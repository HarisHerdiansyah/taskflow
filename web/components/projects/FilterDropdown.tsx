import {
  Select,
  SelectContent,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Label } from "@/components/ui/label";

interface FilterDropdownProps {
  label: string;
  renderItem: React.ReactNode;
  value: string;
  onValueChange: (value: string) => void;
}

export default function FilterDropdown({
  label,
  renderItem,
  value,
  onValueChange,
}: FilterDropdownProps) {
  return (
    <div className="space-y-1.5 w-full">
      <Label>{label}</Label>
      <Select value={value} onValueChange={onValueChange}>
        <SelectTrigger className="w-full">
          <SelectValue placeholder={`Select ${label}`} />
        </SelectTrigger>
        <SelectContent>{renderItem}</SelectContent>
      </Select>
    </div>
  );
}
