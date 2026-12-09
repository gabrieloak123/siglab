"use client";

import { useCallback, useEffect, useState } from "react";

import { groupsApi, messageOf } from "@/lib/api";
import { isSameEmail } from "@/lib/utils";
import type { FanGroup, GroupMember, User } from "@/types";
import type { Feedback } from "./useFeedback";

export interface UseResearchGroups {
  allGroups: FanGroup[];
  memberGroups: FanGroup[];
  leaderGroups: FanGroup[];
  generatedTokens: Record<string, string>;
  refresh: () => Promise<boolean>;
  createGroup: (payload: { group_id: string; name: string; topics: string[]; }) => Promise<boolean>;
  joinGroup: (inviteToken: string) => Promise<boolean>;
  generateInvite: (groupId: string) => Promise<boolean>;
}

export const useResearchGroups = (user: User | null, feedback: Feedback): UseResearchGroups => {
  const [allGroups, setAllGroups] = useState<FanGroup[]>([]);
  const [memberGroups, setMemberGroups] = useState<FanGroup[]>([]);
  const [leaderGroups, setLeaderGroups] = useState<FanGroup[]>([]);
  const [generatedTokens, setGeneratedTokens] = useState<Record<string, string>>({});

  const loadGroups = useCallback(async () => {
    const groups = await groupsApi.list();
    setAllGroups(groups);
    if (!user) { setMemberGroups([]); setLeaderGroups([]); return groups; }

    const groupsWithMembers = await Promise.all(
      groups.map(async (group) => ({ group, members: await groupsApi.members(group.group_id).catch(() => [] as GroupMember[]) }))
    );
    const mine = groupsWithMembers.filter(({ members }) => members.some((member) => isSameEmail(member.email, user.email)));
    setMemberGroups(mine.map(({ group }) => group));
    setLeaderGroups(mine.filter(({ members }) => members.some((m) => isSameEmail(m.email, user.email) && m.isLeader)).map(({ group }) => group));
    return groups;
  }, [user]);

  const refresh = useCallback(async () => {
    try { await loadGroups(); return true; }
    catch (error) { console.error(error); return false; }
  }, [loadGroups]);

  useEffect(() => { void refresh(); }, [refresh]);

  const createGroup = async (payload: { group_id: string; name: string; topics: string[] }) => {
    if (!user?.email) { feedback.fail("Você precisa estar logado para criar um grupo."); return false; }
    feedback.begin();
    try {
      await groupsApi.create(payload);
      feedback.succeed(`Grupo '${payload.name}' criado com sucesso!`);
      await refresh();
      return true;
    } catch (error) {
      feedback.fail(messageOf(error, { api: "Erro ao criar grupo. Verifique se o ID já existe.", network: "Falha na conexão com o servidor." }));
      return false;
    } finally { feedback.setLoading(false); }
  };

  const joinGroup = async (inviteToken: string) => {
    if (!user?.email) { feedback.fail("Você precisa estar logado para entrar em um grupo."); return false; }
    if (!inviteToken.trim()) { feedback.fail("Por favor, insira o token de convite."); return false; }
    feedback.begin();
    try {
      const member = await groupsApi.join(inviteToken.trim(), user.email);
      feedback.succeed(`Sucesso! Você entrou no grupo (Email: ${member.email}).`);
      await refresh();
      return true;
    } catch (error) {
      feedback.fail(messageOf(error, { api: "Convite inválido, expirado ou usuário não encontrado.", network: "Falha na conexão com o servidor." }));
      return false;
    } finally { feedback.setLoading(false); }
  };

  const generateInvite = async (groupId: string) => {
    if (!user?.email) { feedback.fail("Você precisa estar logado para gerar convite."); return false; }
    feedback.begin();
    try {
      const { inviteToken } = await groupsApi.createInvite(groupId, user.email);
      setGeneratedTokens((current) => ({ ...current, [groupId]: inviteToken }));
      feedback.succeed("Token de convite gerado com sucesso!");
      return true;
    } catch (error) {
      feedback.fail(messageOf(error, { api: "Apenas líderes podem gerar convites.", network: "Falha na conexão com o servidor." }));
      return false;
    } finally { feedback.setLoading(false); }
  };

  return { allGroups, memberGroups, leaderGroups, generatedTokens, refresh, createGroup, joinGroup, generateInvite };
};
