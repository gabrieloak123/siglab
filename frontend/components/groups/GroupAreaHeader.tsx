import { GroupBadge } from "@/components/ui/GroupBadge";
import { ResearchFieldTags } from "@/components/ui/ResearchFieldTags";
import type { FanGroup } from "@/types";

interface GroupAreaHeaderProps { group: FanGroup; isLeader: boolean; }

export function GroupAreaHeader({ group, isLeader }: GroupAreaHeaderProps) {
  return (
    <div className="bg-white p-6 rounded border border-gray-300 mb-6">
      <div className="flex justify-between items-start gap-4 mb-2">
        <div className="flex flex-col gap-2">
          <GroupBadge tone={isLeader ? "green" : "dark"}>{group.group_id}{isLeader ? " (Líder)" : ""}</GroupBadge>
          <h2 className="text-xl font-bold text-[#333333]">{group.name}</h2>
        </div>
      </div>
      {group.topics && group.topics.length > 0 && <ResearchFieldTags fields={group.topics} className="mt-2" />}
    </div>
  );
}
