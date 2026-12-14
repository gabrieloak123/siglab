"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { groupsApi, messageOf, socialApi, usersApi } from "@/lib/api";
import { readStoredUser } from "@/lib/storage";
import type { FanGroup, User } from "@/types";

export function SocialPanel() {
  const unfollowClass = "w-full sm:w-auto shrink-0 cursor-pointer rounded border border-red-300 bg-red-50 px-3 py-2 text-xs font-semibold text-red-700 transition-colors duration-200 hover:border-red-400 hover:bg-red-100 disabled:cursor-not-allowed disabled:opacity-60";
  const followClass = "w-full sm:w-auto shrink-0 cursor-pointer rounded border border-green-300 bg-green-50 px-3 py-2 text-xs font-semibold text-green-800 transition-colors duration-200 hover:border-green-400 hover:bg-green-100 disabled:cursor-not-allowed disabled:opacity-60";
  const currentUser = typeof window === "undefined" ? null : readStoredUser();
  const [usersSuggested, setUsersSuggested] = useState<User[]>([]);
  const [groupsSuggested, setGroupsSuggested] = useState<FanGroup[]>([]);
  const [following, setFollowing] = useState<{ researchers: number[]; groups: string[] }>({ researchers: [], groups: [] });
  const [allUsers, setAllUsers] = useState<User[]>([]);
  const [allGroups, setAllGroups] = useState<FanGroup[]>([]);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const [refreshing, setRefreshing] = useState(false);
  const [pickerFor, setPickerFor] = useState<number | null>(null);
  const [pickerTopics, setPickerTopics] = useState<string[]>([]);
  const [selectedTopics, setSelectedTopics] = useState<string[]>([]);
  const [pickerLoading, setPickerLoading] = useState(false);

  const load = useCallback(async () => {
    setRefreshing(true);
    try {
      const [sUsers, sGroups, current, users, groupList] = await Promise.all([
        socialApi.researchers(), socialApi.groups(), socialApi.following(), usersApi.list(), groupsApi.list(),
      ]);
      setUsersSuggested(sUsers); setGroupsSuggested(sGroups); setFollowing(current); setAllUsers(users); setAllGroups(groupList); setError("");
    } catch (caught) { setError(messageOf(caught, { api: "Não foi possível carregar as sugestões.", network: "Falha de conexão." })); }
    finally { setRefreshing(false); }
  }, []);
  useEffect(() => { void load(); }, [load]);

  const openFollowPicker = async (id: number) => {
    setError(""); setPickerLoading(true); setPickerFor(id);
    try {
      const topics = await socialApi.userTopics(id);
      setPickerTopics(topics);
      setSelectedTopics(topics); // padrão: todos (seguir tudo) - usuário pode desmarcar para filtrar
      if (topics.length === 0) { // sem tópicos específicos, segue direto
        await socialApi.followResearcher(id);
        setPickerFor(null);
        await load();
      }
    } catch (caught) {
      setError(messageOf(caught, { api: "Não foi possível carregar os tópicos do usuário.", network: "Falha de conexão." }));
      setPickerFor(null);
    } finally { setPickerLoading(false); }
  };

  const confirmFollow = async (id: number, all: boolean) => {
    try {
      const topics = all || selectedTopics.length === 0 || selectedTopics.length === pickerTopics.length ? undefined : selectedTopics;
      await socialApi.followResearcher(id, topics);
      setPickerFor(null);
      await load();
    } catch (caught) { setError(messageOf(caught, { api: "Não foi possível seguir o usuário.", network: "Falha de conexão." })); }
  };

  const unfollowUser = async (id: number) => {
    try { await socialApi.unfollowResearcher(id); await load(); }
    catch (caught) { setError(messageOf(caught, { api: "Não foi possível alterar o seguimento.", network: "Falha de conexão." })); }
  };

  const toggleGroup = async (id: string) => {
    try { if (following.groups.includes(id)) await socialApi.unfollowGroup(id); else await socialApi.followGroup(id); await load(); }
    catch (caught) { setError(messageOf(caught, { api: "Não foi possível alterar o seguimento.", network: "Falha de conexão." })); }
  };

  const toggleTopic = (topic: string) =>
    setSelectedTopics(prev => prev.includes(topic) ? prev.filter(t => t !== topic) : [...prev, topic]);

  const matchingUsers = allUsers.filter(item => item.id !== currentUser?.id && item.name.toLowerCase().includes(query.toLowerCase()));
  const matchingGroups = allGroups.filter(item => item.name.toLowerCase().includes(query.toLowerCase()));
  const followedUsers = allUsers.filter(item => item.id !== undefined && following.researchers.includes(item.id));
  const followedGroups = allGroups.filter(item => following.groups.includes(item.group_id));
  const topicsLabel = (u: User) => [u.favoriteTeam, ...(u.followedTeams ?? []), ...(u.followedLeagues ?? [])].filter(Boolean).join(", ");

  const FollowPicker = ({ id }: { id: number }) => (
    <div className="mt-2 w-full rounded border border-gray-200 bg-gray-50 p-3 text-sm">
      <p className="font-medium mb-2">Seguir em quais assuntos?</p>
      <p className="text-xs text-gray-600 mb-2">Escolha times/ligas específicos ou siga tudo desse usuário.</p>
      <div className="flex flex-wrap gap-2 mb-3">
        {pickerTopics.map(topic => (
          <label key={topic} className="inline-flex items-center gap-1 rounded border border-gray-300 bg-white px-2 py-1 text-xs">
            <input type="checkbox" checked={selectedTopics.includes(topic)} onChange={() => toggleTopic(topic)} />
            <span>{topic}</span>
          </label>
        ))}
      </div>
      <div className="flex flex-wrap gap-2">
        <button type="button" onClick={() => void confirmFollow(id, true)} className="btn-dark text-xs">Seguir tudo</button>
        <button type="button" onClick={() => void confirmFollow(id, false)} disabled={selectedTopics.length === 0} className={followClass}>Seguir selecionados</button>
        <button type="button" onClick={() => setPickerFor(null)} className="text-xs px-2 py-1 underline text-gray-600">Cancelar</button>
      </div>
    </div>
  );

  const UserActions = ({ id, compact }: { id: number; compact?: boolean }) => {
    const isFollowing = following.researchers.includes(id);
    if (isFollowing) return <button type="button" onClick={() => void unfollowUser(id)} className={unfollowClass}>Deixar de seguir</button>;
    return <button type="button" onClick={() => void openFollowPicker(id)} disabled={pickerLoading && pickerFor === id} className={compact ? "btn-dark text-xs" : followClass}>{pickerLoading && pickerFor === id ? "Carregando..." : "Seguir"}</button>;
  };

  return <section className="space-y-4 mt-8">
    <div className="flex items-center justify-between gap-4">
      <div><h2 className="text-xl font-bold">Sua rede</h2><p className="text-sm text-gray-600">Sugestões a partir das conexões da sua rede.</p></div>
      <div className="flex flex-col sm:flex-row gap-2">
        <button type="button" onClick={() => void load()} disabled={refreshing} className="cursor-pointer rounded border border-gray-300 bg-white px-3 py-2 text-sm font-semibold text-gray-700 transition-colors hover:bg-gray-100 disabled:cursor-wait disabled:opacity-60"><span aria-hidden="true" className={`mr-1 inline-block ${refreshing ? "animate-spin" : ""}`}>↻</span> {refreshing ? "Recarregando..." : "Recarregar sugestões"}</button>
        <Link href="/posts?create=1" className="btn-dark text-sm">Criar post</Link>
        <Link href="/posts" className="btn-green text-sm">Posts da rede</Link>
      </div>
    </div>
    {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
    <div className="grid md:grid-cols-2 gap-4">
      <div className="bg-white p-5 rounded border border-gray-300"><h3 className="font-bold mb-3">Pessoas que eu sigo</h3>
        {followedUsers.length === 0 && <p className="text-sm text-gray-500">Você ainda não segue ninguém.</p>}
        {followedUsers.map(item => <div key={item.id} className="flex flex-col gap-2 py-3 border-t border-gray-100"><div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"><p className="font-medium break-words">{item.name}</p><UserActions id={item.id!} /></div></div>)}
      </div>
      <div className="bg-white p-5 rounded border border-gray-300"><h3 className="font-bold mb-3">Grupos que eu sigo</h3>
        {followedGroups.length === 0 && <p className="text-sm text-gray-500">Você ainda não segue grupos.</p>}
        {followedGroups.map(item => <div key={item.group_id} className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 py-3 border-t border-gray-100"><div className="min-w-0"><p className="font-medium break-words">{item.name}</p><p className="text-xs text-gray-500 break-words">{item.topics?.join(", ")}</p></div><button onClick={() => void toggleGroup(item.group_id)} className={unfollowClass}>Deixar de seguir</button></div>)}
      </div>
    </div>
    <div className="grid md:grid-cols-2 gap-4">
      <div className="bg-white p-5 rounded border border-gray-300"><h3 className="font-bold mb-3">Pessoas sugeridas</h3>
        {usersSuggested.length === 0 && <p className="text-sm text-gray-500">Nenhuma sugestão disponível.</p>}
        {usersSuggested.map(item => <div key={item.id} className="py-2 border-t border-gray-100">
          <div className="flex items-center justify-between gap-3"><div><p className="font-medium">{item.name}</p><p className="text-xs text-gray-500">{topicsLabel(item)}</p></div><UserActions id={item.id!} compact /></div>
          {pickerFor === item.id && pickerTopics.length > 0 && <FollowPicker id={item.id!} />}
        </div>)}
      </div>
      <div className="bg-white p-5 rounded border border-gray-300"><h3 className="font-bold mb-3">Grupos sugeridos</h3>
        {groupsSuggested.length === 0 && <p className="text-sm text-gray-500">Nenhuma sugestão disponível.</p>}
        {groupsSuggested.map(item => <div key={item.group_id} className="flex items-center justify-between gap-3 py-2 border-t border-gray-100"><div><p className="font-medium">{item.name}</p><p className="text-xs text-gray-500">{item.topics?.join(", ")}</p></div><button onClick={() => void toggleGroup(item.group_id)} className="btn-dark text-xs">Seguir</button></div>)}
      </div>
    </div>
    <div className="bg-white p-5 rounded border border-gray-300 space-y-3">
      <h3 className="font-bold">Encontrar e seguir</h3>
      <input aria-label="Buscar pessoa ou grupo" placeholder="Buscar pessoa ou grupo" value={query} onChange={event => setQuery(event.target.value)} className="w-full border rounded px-3 py-2 text-sm" />
      {query.trim() && <div className="grid md:grid-cols-2 gap-4 text-sm">
        <div>{matchingUsers.map(item => { const isFollowing = following.researchers.includes(item.id!); return <div key={item.id} className="py-2">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2"><span className="break-words">{item.name}</span>{isFollowing ? <button onClick={() => void unfollowUser(item.id!)} className={unfollowClass}>Deixar de seguir</button> : <button onClick={() => void openFollowPicker(item.id!)} disabled={pickerLoading && pickerFor === item.id} className={followClass}>{pickerLoading && pickerFor === item.id ? "..." : "Seguir"}</button>}</div>
          {pickerFor === item.id && pickerTopics.length > 0 && <FollowPicker id={item.id!} />}
        </div>; })}</div>
        <div>{matchingGroups.map(item => { const isFollowing = following.groups.includes(item.group_id); return <div key={item.group_id} className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 py-2"><span className="break-words">{item.name}</span><button onClick={() => void toggleGroup(item.group_id)} className={isFollowing ? unfollowClass : followClass}>{isFollowing ? "Deixar de seguir" : "Seguir"}</button></div>; })}</div>
      </div>}
    </div>
  </section>;
}
