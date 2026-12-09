import Link from "next/link";

import { GroupBadge } from "@/components/ui/GroupBadge";
import { ResearchFieldTags } from "@/components/ui/ResearchFieldTags";
import type { FanGroup } from "@/types";

interface MemberGroupsSectionProps { groups: FanGroup[]; }

export function MemberGroupsSection({ groups }: MemberGroupsSectionProps) {
  return (
    <section className="bg-white p-6 rounded border border-gray-300">
      <h2 className="text-lg font-bold text-[#333333] mb-4">Meus Grupos (Membro)</h2>
      {groups.length === 0 ? (
        <p className="text-sm text-gray-500 italic">Você ainda não é membro de nenhum grupo. Use a caixa de busca ou crie um novo grupo.</p>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {groups.map((group) => (
            <div key={group.group_id} className="p-4 border border-gray-200 rounded bg-[#F6F4F3]">
              <div className="flex justify-between items-start mb-2"><GroupBadge>{group.group_id}</GroupBadge></div>
              <h3 className="font-bold text-[#333333] text-base mb-1">
                <Link href={`/groups/${encodeURIComponent(group.group_id)}`} className="hover:text-[#3E885B] hover:underline underline-offset-4 transition-colors">{group.name}</Link>
              </h3>
              {group.topics && group.topics.length > 0 && <ResearchFieldTags fields={group.topics} className="mt-2" />}
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
