export interface FanGroup { group_id: string; name: string; topics?: string[] }
export type ResearchGroup = FanGroup;
export interface GroupMember { id: number; email: string; name: string; favoriteTeam?: string; followedTeams?: string[]; followedLeagues?: string[]; isLeader: boolean }
export interface User { id?: number; email: string; name: string; password?: string; favoriteTeam?: string; followedTeams?: string[]; followedLeagues?: string[]; verificationLevel?: "NAO_VERIFICADO" | "INSTITUCIONAL" | "ORCID"; institutionalDomain?: string }
export interface GooglePreview { existingUser: boolean; name: string; email: string; institutionalDomain?: string }
export interface Post { id: number; groupId: string; publisherUserId?: number | null; title: string; description?: string | null; content: string; tags?: string[]; keywords?: string[]; postType?: "ARTIGO" | "OUTROS"; filePath?: string | null; createdAt?: string; updatedAt?: string }
export type GroupMetric =
  | { id: string; label: string; type: "total"; value: number }
  | { id: string; label: string; type: "breakdown"; items: { id: string; label: string; value: number }[] };
export type AuthTab = "login" | "register";
export interface GroupDashboard { groupId: string; metrics: GroupMetric[] }
