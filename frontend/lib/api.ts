import { isSameEmail } from "@/lib/utils";
import type { GooglePreview, GroupDashboard, GroupMember, Post, FanGroup, User } from "@/types";

const DEFAULT_API_URL = "/backend-api";
export const getApiUrl = () => DEFAULT_API_URL;
export class ApiError extends Error {
  readonly serverMessage?: string;
  constructor(readonly status: number, serverMessage?: string) {
    super(serverMessage ?? "Erro inesperado na comunicação com o servidor.");
    this.name = "ApiError";
    this.serverMessage = serverMessage;
  }
}
export const messageOf = (error: unknown, messages: { api: string; network: string }) =>
  error instanceof ApiError ? (error.serverMessage ?? messages.api) : messages.network;
const readServerMessage = async (res: Response) => {
  const data = await res.json().catch(() => null);
  return data?.message as string | undefined;
};
const jsonBody = (payload: unknown, extraHeaders: Record<string, string> = {}): RequestInit => ({
  headers: { "Content-Type": "application/json", ...extraHeaders }, body: JSON.stringify(payload),
});
async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${getApiUrl()}${path}`, { credentials: "include", ...init });
  if (!res.ok) throw new ApiError(res.status, await readServerMessage(res));
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}
type FanProfileFields = Pick<User, "favoriteTeam" | "followedTeams" | "followedLeagues">;

function withAccountProfile<T extends FanProfileFields>(payload: T) {
  const { favoriteTeam, followedTeams, followedLeagues, ...account } = payload;
  return {
    ...account,
    profile: {
      favorite_team: favoriteTeam,
      followed_teams: followedTeams,
      followed_leagues: followedLeagues,
    },
  };
}

export const usersApi = {
  list: () => request<User[]>("/api/users"),
  findByEmail: async (email: string) => (await usersApi.list()).find(user => isSameEmail(user.email, email)) ?? null,
  create: (payload: Omit<User, "id">) => request<User>("/api/users", { method: "POST", ...jsonBody(withAccountProfile(payload)) }),
  update: (id: number, payload: Partial<User>) => request<User>(`/api/users/${id}`, { method: "PUT", ...jsonBody(withAccountProfile(payload)) }),
  remove: (id: number, password: string) => request<void>(`/api/users/${id}?password=${encodeURIComponent(password)}`, { method: "DELETE" }),
};
export const authApi = {
  me: () => request<User>("/api/auth/me"),
  login: (email: string, password: string) => request<User>("/api/auth/login", { method: "POST", ...jsonBody({ email, password }) }),
  register: (payload: { name: string; email: string; password: string; favoriteTeam: string; followedTeams: string[]; followedLeagues: string[] }) => request<User>("/api/auth/register", { method: "POST", ...jsonBody(withAccountProfile(payload)) }),
  google: (credential: string, payload: { favoriteTeam: string; followedTeams: string[]; followedLeagues: string[] }) => request<User>("/api/auth/google", { method: "POST", ...jsonBody(withAccountProfile({ credential, ...payload })) }),
  googlePreview: (credential: string) => request<GooglePreview>("/api/auth/google/preview", { method: "POST", ...jsonBody({ credential }) }),
  linkGoogle: (credential: string) => request<User>("/api/auth/google/link", { method: "POST", ...jsonBody({ credential }) }),
  logout: () => request<void>("/api/auth/logout", { method: "POST" }),
};
export const socialApi = {
  recentPosts: () => request<Post[]>("/api/social/recent-posts"),
  discoverInterests: (postIds: number[]) => request<{ interestAreas: string[] }>("/api/social/discover-interests", { method: "POST", ...jsonBody({ postIds }) }),
  researchers: () => request<User[]>("/api/social/suggestions/researchers"),
  groups: () => request<FanGroup[]>("/api/social/suggestions/groups"),
  feed: (followedOnly = false, cursor?: string) => {
    const query = new URLSearchParams({ followedOnly: String(followedOnly) });
    if (cursor) query.set("cursor", cursor);
    return request<{ items: Post[]; nextCursor: string | null }>(`/api/social/feed?${query}`);
  },
  following: () => request<{ researchers: number[]; groups: string[] }>("/api/social/following"),
  userTopics: (id: number) => request<string[]>(`/api/social/researchers/${id}/topics`),
  followResearcher: (id: number, topics?: string[]) => request<void>(`/api/social/researchers/${id}/follow`, { method: "POST", ...(topics && topics.length > 0 ? jsonBody({ topics }) : {}) }),
  unfollowResearcher: (id: number) => request<void>(`/api/social/researchers/${id}/follow`, { method: "DELETE" }),
  followGroup: (id: string) => request<void>(`/api/social/groups/${encodeURIComponent(id)}/follow`, { method: "POST" }),
  unfollowGroup: (id: string) => request<void>(`/api/social/groups/${encodeURIComponent(id)}/follow`, { method: "DELETE" }),
  postLike: (id: number) => request<{ liked: boolean; count: number }>(`/api/social/posts/${id}/like`),
  likePost: (id: number) => request<{ liked: boolean; count: number }>(`/api/social/posts/${id}/like`, { method: "POST" }),
  unlikePost: (id: number) => request<{ liked: boolean; count: number }>(`/api/social/posts/${id}/like`, { method: "DELETE" }),
};
export type InviteTokenResponse = { inviteToken: string };
const groupPath = (id: string) => `/api/fan-groups/${encodeURIComponent(id)}`;
export const groupsApi = {
  dashboard: (id: string, signal: AbortSignal) => request<GroupDashboard>(`${groupPath(id)}/dashboard`, { signal }),
  list: () => request<FanGroup[]>("/api/fan-groups"),
  get: (id: string) => request<FanGroup>(groupPath(id)),
  create: (payload: FanGroup) => request<FanGroup>("/api/fan-groups", { method: "POST", ...jsonBody(payload) }),
  update: (id: string, payload: Omit<FanGroup, "group_id">) => request<FanGroup>(groupPath(id), { method: "PUT", ...jsonBody(payload) }),
  remove: (id: string, password: string, email: string) => request<void>(`${groupPath(id)}?leaderPassword=${encodeURIComponent(password)}`, { method: "DELETE", headers: { "X-Requester-Email": email } }),
  members: (id: string) => request<GroupMember[]>(`${groupPath(id)}/users`),
  createInvite: (id: string, email: string, days=7) => request<InviteTokenResponse>(`${groupPath(id)}/invites?expirationDays=${days}`, { method: "POST", headers: { "X-Requester-Email": email } }),
  join: (token: string, email: string) => request<GroupMember>("/api/fan-groups/join", { method: "POST", ...jsonBody({ inviteToken: token, userEmail: email }) }),
  setLeader: (id: string, email: string, leader: boolean) => request<GroupMember>(`${groupPath(id)}/members/${encodeURIComponent(email)}/leader?isLeader=${leader}`, { method: "PUT" }),
};
export interface PostPayload { title: string; description: string | null; content: string; tags: string[]; filePath: string | null; postType: "ARTIGO" | "OUTROS"; keywords: string[] }
const requesterHeaders = (email: string) => ({ "X-Requester-Email": email });
const optionalRequesterHeaders = (email?: string | null) =>
  email ? requesterHeaders(email) : undefined;
export const postsApi = {
  list: (id: string, email?: string | null) => request<Post[]>(`${groupPath(id)}/posts`, { headers: optionalRequesterHeaders(email) }),
  get: (id: string, post: number, email?: string | null) => request<Post>(`${groupPath(id)}/posts/${post}`, { headers: optionalRequesterHeaders(email) }),
  create: (id: string, email: string, payload: PostPayload) => request<Post>(`${groupPath(id)}/posts`, { method: "POST", ...jsonBody(payload, requesterHeaders(email)) }),
  update: (id: string, post: number, email: string, payload: PostPayload) => request<Post>(`${groupPath(id)}/posts/${post}`, { method: "PUT", ...jsonBody(payload, requesterHeaders(email)) }),
  remove: (id: string, post: number, email: string) => request<void>(`${groupPath(id)}/posts/${post}`, { method: "DELETE", headers: requesterHeaders(email) }),
};

export interface MatchSuggestion {
  id: number;
  leagueName: string;
  homeTeam: string;
  awayTeam: string;
  matchDate?: string | null;
  venue?: string | null;
  status?: string | null;
  round?: string | null;
  homeGoals?: number | null;
  awayGoals?: number | null;
}

export const matchesApi = {
  suggestions: () => request<MatchSuggestion[]>("/api/matches/suggestions"),
};
