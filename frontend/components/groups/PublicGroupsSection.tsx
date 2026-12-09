import Link from "next/link";

import { GroupBadge } from "@/components/ui/GroupBadge";
import { ResearchFieldTags } from "@/components/ui/ResearchFieldTags";
import type { FanGroup } from "@/types";

interface PublicGroupsSectionProps { groups: FanGroup[]; }

export function PublicGroupsSection({ groups }: PublicGroupsSectionProps) {
  return (
    <div className="space-y-6">
      <div className="bg-white p-6 rounded border border-gray-300">
        <h2 className="text-xl font-bold text-[#333333] mb-2">Grupos de Torcedores</h2>
        <p className="text-sm text-gray-600">Veja os grupos cadastrados. Clique em um grupo para ver as publicações. Faça login ou cadastre-se para participar.</p>
      </div>
      {groups.length === 0 ? (
        <div className="bg-white p-8 rounded text-center border border-gray-300 text-gray-500">Nenhum grupo cadastrado até o momento.</div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {groups.map((group) => (
            <Link key={group.group_id} href={`/groups/${encodeURIComponent(group.group_id)}/posts`} className="group bg-white p-5 rounded border border-gray-300 flex flex-col justify-between transition-colors hover:border-[#3E885B] hover:bg-green-50/40">
              <div>
                <GroupBadge className="inline-block mb-3">{group.group_id}</GroupBadge>
                <h3 className="font-bold text-[#333333] text-lg mb-2 group-hover:text-[#2f6845]">{group.name}</h3>
                {group.topics && group.topics.length > 0 && <div className="mt-3"><span className="text-xs text-gray-500 block mb-1">Tópicos:</span><ResearchFieldTags fields={group.topics} variant="muted" /></div>}
              </div>
              <span className="mt-4 text-sm font-semibold text-[#3E885B]">Ver posts do grupo →</span>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
